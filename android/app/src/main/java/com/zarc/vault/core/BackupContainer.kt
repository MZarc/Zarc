package com.zarc.vault.core

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * The on-disk framing of a Zarc encrypted backup.
 *
 * A backup is one flat file the user can store anywhere they trust: the app
 * sandbox is the one place a backup may *not* live, because uninstalling the
 * app takes the sandbox - and with it the whole vault - with it.
 *
 * The format is deliberately boring:
 *
 * ```text
 * "ZCBK1" | u8 version | u8 reserved
 * entry   : u16 name length | utf-8 name | u64 payload length | payload bytes
 * entry   : ...            (repeated until the end of the file)
 * ```
 *
 * The payloads are the *already encrypted* vault objects, the sealed index,
 * the sealed thumbnails and the passphrase envelopes that carry the keys.
 * Nothing in a backup is ever plaintext, so the container adds no cipher of
 * its own: it only frames the bytes and detects truncation.
 *
 * The object is pure Kotlin on purpose - no Android, no JNI - so the framing
 * can be exercised by a plain JVM unit test.
 */
object BackupContainer {

    /** The magic every Zarc backup starts with. */
    const val MAGIC = "ZCBK1"

    /** The format version of the framing itself. */
    const val VERSION = 1

    private val MAGIC_BYTES = MAGIC.toByteArray(Charsets.US_ASCII)
    private const val ENTRY_NAME_MAX = 512
    private const val COPY_BUFFER = 64 * 1024

    /** One framed member of a backup. */
    class Entry internal constructor(
        /** The member name, e.g. `vault/objects/<id>` or `keys/vmk.zarc`. */
        val name: String,
        /** The exact payload length in bytes. */
        val length: Long,
    )

    /** Reads a backup from the beginning to the end, entry by entry. */
    class Reader(input: InputStream) {

        private val stream = input.buffered()
        private var consumed = 0

        init {
            val header = ByteArray(MAGIC_BYTES.size + 1 + 1)
            readFully(header, "the backup header is truncated")
            if (!header.copyOfRange(0, MAGIC_BYTES.size).contentEquals(MAGIC_BYTES)) {
                throw IOException("this file is not a Zarc encrypted backup")
            }
            val version = header[MAGIC_BYTES.size].toInt() and 0xFF
            if (version != VERSION) {
                throw IOException("this backup uses an unsupported format version ($version)")
            }
        }

        /** The number of entries read so far. */
        val count: Int get() = consumed

        /**
         * The next entry, or null once the backup ends.
         *
         * A file that stops in the middle of an entry is reported as truncated
         * instead of silently yielding a partial member.
         */
        fun next(): Entry? {
            val prefix = ByteArray(2)
            val read = readChunk(prefix, prefix.size)
            if (read == 0) return null
            if (read < prefix.size) {
                throw IOException("the backup is truncated while reading the next entry name")
            }
            val nameLength = ((prefix[0].toInt() and 0xFF) shl 8) or (prefix[1].toInt() and 0xFF)
            if (nameLength <= 0 || nameLength > ENTRY_NAME_MAX) {
                throw IOException("the backup holds an entry with an invalid name length")
            }
            val nameBytes = ByteArray(nameLength)
            readFully(nameBytes, "the backup is truncated while reading an entry name")
            val name = String(nameBytes, Charsets.UTF_8)
            val lengthBytes = ByteArray(8)
            readFully(lengthBytes, "the backup is truncated while reading an entry length")
            var length = 0L
            for (byte in lengthBytes) {
                length = (length shl 8) or (byte.toLong() and 0xFF)
            }
            if (length < 0) {
                throw IOException("the backup holds an entry with a negative length")
            }
            consumed += 1
            return Entry(name, length)
        }

        /** Copy the payload of [entry] into [target] and return the byte count. */
        fun copyTo(entry: Entry, target: OutputStream): Long {
            readPayload(entry.length) { buffer, size -> target.write(buffer, 0, size) }
            return entry.length
        }

        /** Read the payload of [entry] into memory. Intended for small members. */
        fun readBytes(entry: Entry): ByteArray {
            val bytes = ByteArray(entry.length.toIntOrThrow())
            var filled = 0
            readPayload(entry.length) { buffer, size ->
                buffer.copyInto(bytes, filled, 0, size)
                filled += size
            }
            return bytes
        }

        /**
         * Consume the payload of an entry, handing every chunk to [sink].
         *
         * A stream may return fewer bytes than requested without being at its
         * end, so the chunk is only handed over once it is complete and a
         * stream that ends early is a truncated backup.
         */
        private inline fun readPayload(length: Long, sink: (ByteArray, Int) -> Unit) {
            var remaining = length
            val buffer = ByteArray(COPY_BUFFER)
            while (remaining > 0) {
                val wanted = minOf(remaining, buffer.size.toLong()).toInt()
                var read = 0
                while (read < wanted) {
                    val count = readChunk(buffer, wanted - read, offset = read)
                    if (count <= 0) {
                        throw IOException("the backup is truncated inside an entry")
                    }
                    read += count
                }
                sink(buffer, read)
                remaining -= read
            }
        }

        private fun readFully(into: ByteArray, message: String) {
            var filled = 0
            while (filled < into.size) {
                val read = readChunk(into, into.size - filled, offset = filled)
                if (read <= 0) throw IOException(message)
                filled += read
            }
        }

        /** Read up to [requested] bytes; returns 0 only at the end of the stream. */
        private fun readChunk(into: ByteArray, requested: Int, offset: Int = 0): Int {
            if (requested <= 0) return 0
            val read = stream.read(into, offset, requested)
            return if (read < 0) 0 else read
        }
    }

    /** Writes a backup entry by entry. */
    class Writer(private val stream: OutputStream) {

        private var entries = 0

        init {
            stream.write(MAGIC_BYTES)
            stream.write(byteArrayOf(VERSION.toByte(), 0))
            stream.flush()
        }

        /** The number of entries written so far. */
        val count: Int get() = entries

        /** Write a small member from memory. */
        fun write(name: String, bytes: ByteArray) {
            require(name.isNotEmpty() && name.length <= ENTRY_NAME_MAX) {
                "the backup entry name \"$name\" is not usable"
            }
            stream.write(nameFrame(name, bytes.size.toLong()))
            stream.write(bytes)
            stream.flush()
            entries += 1
        }

        /**
         * Stream a large member from [source] without buffering it in memory.
         *
         * The length is written before the payload, so it has to be known
         * beforehand - the caller always hands over a file on disk.
         *
         * @return the number of payload bytes written.
         */
        fun write(name: String, length: Long, source: InputStream): Long {
            require(name.isNotEmpty() && name.length <= ENTRY_NAME_MAX) {
                "the backup entry name \"$name\" is not usable"
            }
            require(length >= 0) { "the member $name has no usable size" }
            var written = 0L
            source.use { input ->
                stream.write(nameFrame(name, length))
                val buffer = ByteArray(COPY_BUFFER)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    stream.write(buffer, 0, read)
                    written += read
                }
                if (written != length) {
                    throw IOException(
                        "the member $name changed size while it was written " +
                            "($written of $length bytes)",
                    )
                }
                stream.flush()
            }
            entries += 1
            return written
        }

        /** Frame the name and the length of one member, big endian. */
        private fun nameFrame(name: String, length: Long): ByteArray {
            val nameBytes = name.toByteArray(Charsets.UTF_8)
            val frame = ByteArray(2 + nameBytes.size + 8)
            frame[0] = ((nameBytes.size shr 8) and 0xFF).toByte()
            frame[1] = (nameBytes.size and 0xFF).toByte()
            nameBytes.copyInto(frame, 2)
            var value = length
            var index = frame.size - 1
            while (index >= 2 + nameBytes.size) {
                frame[index] = (value and 0xFF).toByte()
                value = value shr 8
                index -= 1
            }
            require(value == 0L) { "the member $name is too large for the backup format" }
            return frame
        }
    }

    /** Open [bytes] for writing. */
    fun write(target: OutputStream): Writer = Writer(target)

    /** Open [source] for reading. */
    fun read(source: InputStream): Reader = Reader(source)
}

private fun Long.toIntOrThrow(): Int {
    if (this > Int.MAX_VALUE) throw IOException("the backup entry is too large to read into memory")
    return toInt()
}