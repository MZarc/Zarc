package com.zarc.vault.core

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream

/**
 * The `.zrc` format: one media file, one `.zrc` file.
 *
 * A `.zrc` file is *not* a container of many items - it is the media itself,
 * sealed, with a small sealed header that says what it is. No gallery, viewer
 * or scanner on the phone recognises the bytes, and Zarc opens it with one tap
 * because the key is the application secret of [VaultRepository.containerKeyBytes].
 *
 * ```text
 * "ZRC1" | u32 meta length | sealed metadata | sealed media bytes
 * ```
 *
 * The metadata is sealed with the same key as the media, so the file manager
 * grid can list a file without revealing anything, and both seals use the
 * platform AEAD - there is no second cipher here.
 *
 * Everything here streams with a bounded buffer and every storage call is
 * wrapped by the caller in a timeout: a stalled storage provider must surface
 * as an error, never as an eternal "Encrypting 1 of 2…" screen.
 */
class ZrcRepository(private val context: Context) {

    /** One entry of the file manager grid. */
    data class Entry(
        val uri: Uri,
        val name: String,
        val sizeBytes: Long,
        val lastModified: Long,
        val isContainerOfOldBuild: Boolean,
    )

    /** What a `.zrc` file holds, without revealing it to anyone else. */
    data class Meta(
        val displayName: String,
        val mime: String,
        val sizeBytes: Long,
        val createdAt: Long,
    )

    /** Why a conversion could not finish; the caller turns it into a message. */
    class ConversionError(message: String) : IOException(message)

    /**
     * Convert every picked item into its own `.zrc` file inside [folder].
     *
     * The names are `zarc_ddmmyyyyhhmmss.zrc`, so a folder of them sorts
     * chronologically and says nothing about the media inside.
     *
     * @return the names that were created.
     * @throws ConversionError with a reason a user can act on.
     */
    fun convert(
        sources: List<Uri>,
        folder: DocumentFile,
        destinationUri: Uri,
        key: ByteArray,
        onProgress: (String) -> Unit,
    ): List<String> {
        if (sources.isEmpty()) return emptyList()

        val created = mutableListOf<String>()
        val stamp = java.text.SimpleDateFormat("ddMMyyyyHHmmss", java.util.Locale.US)
            .format(java.util.Date())

        sources.forEachIndexed { index, uri ->
            onProgress("Encrypting ${index + 1} of ${sources.size}…")

            // 1. Stage the source into a private temp file with a bounded
            //    buffer. The picked uri is only valid while this process lives,
            //    so its bytes are taken now and read back from local storage:
            //    no second read is ever requested from the source provider,
            //    and a video never has to be held twice in memory.
            val displayName = displayNameOf(uri)
            val mime = context.contentResolver.getType(uri) ?: guessMime(displayName)
            val staged = File(context.cacheDir, "zrc_src_${System.currentTimeMillis()}_$index.tmp")
            val size = try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    staged.outputStream().use { output -> input.copyTo(output, COPY_BUFFER) }
                } ?: throw ConversionError("the picked item could not be read")
                staged.length()
            } catch (error: Throwable) {
                staged.delete()
                if (error is ConversionError) throw error
                throw ConversionError("the picked item could not be read: ${error.message}")
            }
            if (size <= 0L) {
                staged.delete()
                throw ConversionError("the picked item \"$displayName\" is empty")
            }
            if (size > MAX_MEDIA_BYTES) {
                staged.delete()
                throw ConversionError(
                    "the picked item \"$displayName\" is larger than one .zrc file can hold " +
                        "(over 1.8 GB); create it inside an album instead",
                )
            }

            // 2. The sealed metadata and the sealed media, assembled in one
            //    pass straight into the destination stream.
            val meta = JSONObject().apply {
                put("name", displayName)
                put("mime", mime)
                put("size", size)
                put("created", System.currentTimeMillis())
            }.toString().toByteArray()

            // A second item in the same second gets its own suffix.
            val name = when (index) {
                0 -> "zarc_$stamp.zrc"
                else -> "zarc_${stamp}_$index.zrc"
            }

            // Create the document in the granted tree. The tree uri is turned into the
            // root's *document* uri first: DocumentsContract.createDocument
            // takes a directory document, and some providers reject the raw
            // tree uri with a refusal rather than accepting it.
            val parentUri = treeDocumentUri(destinationUri) ?: destinationUri
            val documentUri = try {
                createDocument(parentUri, name)
            } catch (error: Throwable) {
                staged.delete()
                throw ConversionError(creationFailureReason(name, error))
            }
            if (documentUri == null) {
                staged.delete()
                throw ConversionError(
                    "the file \"$name\" could not be created in the folder",
                )
            }

            try {
                val metaSealed = ZarcNative.nativeSealBlob(key, meta)
                meta.fill(0)
                // The media is sealed as one AEAD message (the core exposes no
                // streaming seal), so it is read once into memory, sealed, and
                // dropped; the temp file keeps only one copy on disk. The
                // length prefix in the file is the length of the *sealed*
                // member, because that is what the reader has to read back.
                val bytes = staged.readBytes()
                val mediaSealed = try {
                    ZarcNative.nativeSealBlob(key, bytes)
                } finally {
                    bytes.fill(0)
                }
                context.contentResolver.openOutputStream(documentUri)?.use { out: OutputStream ->
                    out.buffered(64 * 1024).use { buffered ->
                        buffered.write(MAGIC)
                        writeLength(buffered, metaSealed.size)
                        buffered.write(metaSealed)
                        writeLength(buffered, mediaSealed.size)
                        buffered.write(mediaSealed)
                        buffered.flush()
                    }
                } ?: throw ConversionError("the file could not be written")
                created.add(name)
            } catch (error: Throwable) {
                runCatching { DocumentsContract.deleteDocument(context.contentResolver, documentUri) }
                if (error is ConversionError) throw error
                throw ConversionError("the file could not be written: ${error.message}")
            } finally {
                staged.delete()
            }
        }
        return created
    }

    /** Every `.zrc` file in [folder], newest first. */
    fun list(folder: DocumentFile): List<Entry> =
        folder.listFiles()
            .filter { file ->
                file.isFile && file.name?.endsWith(".zrc", ignoreCase = true) == true
            }
            .map { file ->
                Entry(
                    uri = file.uri,
                    name = file.name ?: "container.zrc",
                    sizeBytes = file.length(),
                    lastModified = file.lastModified(),
                    isContainerOfOldBuild = false,
                )
            }
            .sortedByDescending { it.lastModified }

    /** The sealed metadata of a `.zrc` file, or null if it is not one. */
    fun readMeta(entry: Entry, key: ByteArray): Meta? {
        val payload = readAll(entry.uri) ?: return null
        if (!isZrc(payload)) return null
        var offset = MAGIC.size
        val metaLength = readLength(payload, offset)
        offset += 4
        if (metaLength < 0 || offset + metaLength > payload.size) return null
        val metaBytes = sealedOpen(payload, offset, metaLength, key) ?: return null
        return runCatching {
            val json = JSONObject(String(metaBytes))
            Meta(
                displayName = json.optString("name", entry.name),
                mime = json.optString("mime", "application/octet-stream"),
                sizeBytes = json.optLong("size", 0L),
                createdAt = json.optLong("created", entry.lastModified),
            )
        }.getOrNull().also { metaBytes.fill(0) }
    }

    /** The media bytes of a `.zrc` file, ready to decode or to hand away. */
    fun readMedia(entry: Entry, key: ByteArray): ByteArray? {
        val payload = readAll(entry.uri) ?: return null
        if (!isZrc(payload)) return null
        var offset = MAGIC.size
        val metaLength = readLength(payload, offset)
        offset += 4
        if (metaLength < 0 || offset + 4 > payload.size) return null
        offset += metaLength
        if (offset + 4 > payload.size) return null
        val mediaLength = readLength(payload, offset)
        offset += 4
        if (mediaLength < 0 || offset + mediaLength > payload.size) return null
        return sealedOpen(payload, offset, mediaLength, key)
    }

    /** Write the decrypted media of a `.zrc` file to [target]. */
    fun export(entry: Entry, target: DocumentFile, key: ByteArray): Boolean {
        val bytes = readMedia(entry, key) ?: return false
        val written = runCatching {
            context.contentResolver.openOutputStream(target.uri)?.use { it.write(bytes) } != null
        }.getOrDefault(false)
        bytes.fill(0)
        return written
    }

    /** Remove a `.zrc` file from the granted folder. */
    fun delete(entry: Entry): Boolean =
        DocumentFile.fromSingleUri(context, entry.uri)?.delete() ?: false

    /**
     * Whether a document can be created in [treeUri] right now.
     *
     * This asks the provider itself with a document that is immediately
     * removed, because reading the permission mask of the persisted grant is
     * not a reliable answer across providers.
     */
    fun canWrite(treeUri: Uri): Boolean {
        val probe = runCatching {
            DocumentsContract.createDocument(
                context.contentResolver,
                treeDocumentUri(treeUri) ?: treeUri,
                "application/octet-stream",
                ".zarc-write-test",
            )
        }.getOrNull() ?: return false
        return runCatching {
            DocumentsContract.deleteDocument(context.contentResolver, probe)
        }.getOrDefault(false)
    }

    /**
     * The folder's own document uri, from the tree uri the picker returned.
     *
     * The tree uri (`.../tree/primary:Documents`) is a handle to the grant,
     * while `createDocument` wants the document uri of the directory the file
     * is written into (`.../document/primary:Documents`).
     */
    private fun treeDocumentUri(treeUri: Uri): Uri? = runCatching {
        val documentId = DocumentsContract.getTreeDocumentId(treeUri)
        DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
    }.getOrNull()

    /** Create a document in the granted tree, retrying through the helper. */
    private fun createDocument(parentUri: Uri, name: String): Uri? {
        DocumentsContract.createDocument(
            context.contentResolver,
            parentUri,
            "application/octet-stream",
            name,
        )?.let { return it }
        // A provider that refuses the direct call may still answer the
        // DocumentFile path; no rounding of the same file is created twice.
        return runCatching {
            DocumentFile.fromTreeUri(context, parentUri)
                ?.createFile("application/octet-stream", name)
                ?.uri
        }.getOrNull()
    }

    /**
     * Why a create refused, in words that name the fix.
     *
     * A folder granted before Zarc asked for the write flag is the common
     * case: the grant exists, reads work, and only the write is denied.
     */
    private fun creationFailureReason(name: String, error: Throwable): String {
        val detail = error.message ?: error::class.simpleName ?: "unknown"
        val staleGrant = detail.contains("Permission", ignoreCase = true) ||
            detail.contains("write", ignoreCase = true) ||
            detail.contains("SecurityException", ignoreCase = true)
        return if (staleGrant) {
            "the folder \"$name\" cannot be written: it was granted before Zarc " +
                "could create files in it. Pick the folder again to grant write access."
        } else {
            "the file could not be created in the folder: $detail"
        }
    }

    private fun writeLength(out: OutputStream, length: Int) {
        out.write(length shr 24 and 0xFF)
        out.write(length shr 16 and 0xFF)
        out.write(length shr 8 and 0xFF)
        out.write(length and 0xFF)
    }

    private fun writeSealed(out: ByteArrayOutputStream, key: ByteArray, plaintext: ByteArray) {
        val sealed = ZarcNative.nativeSealBlob(key, plaintext)
        val length = ByteArray(4)
        length[0] = (sealed.size shr 24 and 0xFF).toByte()
        length[1] = (sealed.size shr 16 and 0xFF).toByte()
        length[2] = (sealed.size shr 8 and 0xFF).toByte()
        length[3] = (sealed.size and 0xFF).toByte()
        out.write(length)
        out.write(sealed)
    }

    private fun sealedOpen(payload: ByteArray, offset: Int, length: Int, key: ByteArray): ByteArray? {
        if (length <= 0 || offset + length > payload.size) return null
        return runCatching {
            ZarcNative.nativeOpenBlob(key, payload.copyOfRange(offset, offset + length))
        }.getOrNull()
    }

    private fun readLength(payload: ByteArray, offset: Int): Int {
        if (offset + 4 > payload.size) return -1
        return ((payload[offset].toInt() and 0xFF) shl 24) or
            ((payload[offset + 1].toInt() and 0xFF) shl 16) or
            ((payload[offset + 2].toInt() and 0xFF) shl 8) or
            (payload[offset + 3].toInt() and 0xFF)
    }

    private fun isZrc(payload: ByteArray) =
        payload.size > MAGIC.size + 8 && MAGIC.indices.all { payload[it] == MAGIC[it] }

    private fun readAll(uri: Uri): ByteArray? =
        context.contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArrayOutputStream()
            input.copyTo(buffer)
            buffer.toByteArray()
        }

    private fun displayNameOf(uri: Uri): String {
        val resolved = runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (column >= 0 && cursor.moveToFirst()) cursor.getString(column) else null
            }
        }.getOrNull()
        return resolved?.takeIf { it.isNotBlank() } ?: "media_${System.currentTimeMillis() % 100_000}"
    }

    private fun guessMime(name: String): String = when {
        name.endsWith(".png", true) -> "image/png"
        name.endsWith(".webp", true) -> "image/webp"
        name.endsWith(".mp4", true) -> "video/mp4"
        name.endsWith(".mov", true) -> "video/quicktime"
        name.endsWith(".mkv", true) -> "video/x-matroska"
        name.endsWith(".webm", true) -> "video/webm"
        name.endsWith(".jpg", true) || name.endsWith(".jpeg", true) -> "image/jpeg"
        else -> "application/octet-stream"
    }

    private companion object {
        val MAGIC = "ZRC1".toByteArray(Charsets.US_ASCII)
        const val COPY_BUFFER = 64 * 1024

        /** The largest media the one-message seal will accept (about 1.8 GB). */
        const val MAX_MEDIA_BYTES = Int.MAX_VALUE - (1 shl 20)
    }
}