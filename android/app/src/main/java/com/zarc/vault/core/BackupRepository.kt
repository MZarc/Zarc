package com.zarc.vault.core

import android.content.Context
import android.net.Uri
import com.zarc.vault.keystore.KeystoreFailure
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.Charset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import com.zarc.vault.BuildConfig

/**
 * The encrypted local backup of the vault.
 *
 * Uninstalling the app - or clearing its data - deletes the whole sandbox, and
 * with it the wrapped vault master key, every encrypted object, the sealed
 * index and the thumbnails. Nothing of the vault can survive that on the
 * device itself, so the only real answer is a copy the user owns.
 *
 * A backup is written through the Storage Access Framework: the user picks the
 * destination (Downloads, an SD card, a folder they sync). The bytes written
 * are already encrypted:
 *
 * * `manifest.blob`    - the backup description, sealed with the vault master key
 * * `keys/vmk.zarc`    - the vault master key, wrapped by an Argon2id key
 *                        derived from the backup passphrase
 * * `keys/vmk.witness` - the proof that the unwrapped key really is the master key
 * * `keys/private.zarc`- the private subkey, wrapped with the same passphrase
 * * `vault/...`         - the encrypted objects, the sealed index and the sealed
 *                        thumbnails, byte for byte as they sit in the vault
 *
 * The device bound parts are deliberately left out: the Keystore wrapped
 * master key and the biometric gate cannot be opened on another device, so a
 * restore re-creates them instead.
 *
 * The passphrase is never stored anywhere. It is converted to bytes, handed to
 * the Rust core and zeroized.
 */
class BackupRepository(
    private val appContext: Context,
    private val vault: VaultRepository,
) {

    /** What the user wants to include, and the passphrase that protects it. */
    data class Options(
        /** Unlocked private subkey, or null when only the normal vault is saved. */
        val privateSubkey: ByteArray?,
        /** Passphrase of the backup; the caller keeps ownership of the array. */
        val passphrase: CharArray,
        /** Item counts recorded in the manifest, for the restore confirmation. */
        val publicItemCount: Int,
        val privateItemCount: Int,
        val albumCount: Int,
    )

    /** What a restore will do, read out of the backup before anything changes. */
    data class Summary(
        val createdAt: Long,
        val hasPrivate: Boolean,
        val publicItems: Int,
        val privateItems: Int,
        val albums: Int,
        val appVersion: String,
        val totalBytes: Long,
    )

    /**
     * A staged restore: the backup was copied out of the SAF document, the
     * passphrase was proven correct and the vault master key was recovered,
     * but **nothing** of the live vault has been touched yet.
     */
    data class PreparedRestore(
        val summary: Summary,
        /** The vault master key of the backup, bound to this object's lifetime. */
        val vaultMasterKey: ByteArray,
        /** The private subkey of the backup, or null when it holds none. */
        val privateSubkey: ByteArray?,
    ) {
        /** True when the backup carries a private area that needs a new gate. */
        val hasPrivate: Boolean get() = privateSubkey != null

        /** Zeroize the key material held by this object. */
        fun zeroize() {
            vaultMasterKey.fill(0)
            privateSubkey?.fill(0)
        }
    }

    /**
     * Walk the frames of a written backup and check that they tile the file.
     *
     * One sequential pass over the members, without decrypting anything: it
     * proves the container can be read back entry by entry to its exact end.
     * A backup that fails this check is deleted, because a silently damaged
     * backup is worse than no backup.
     */
    private fun verifyFraming(written: () -> InputStream) {
        written().use { input ->
            val reader = BackupContainer.read(input)
            var entry = reader.next()
            var members = 0
            while (entry != null) {
                if (entry.name.isEmpty()) {
                    throw IOException("the backup holds an unnamed member")
                }
                val sink = java.io.ByteArrayOutputStream()
                reader.copyTo(entry, sink)
                if (sink.size().toLong() != entry.length) {
                    throw IOException("the backup member ${entry.name} is incomplete")
                }
                members += 1
                entry = reader.next()
            }
            if (members == 0) throw IOException("the backup holds no members")
        }
    }

    /** What a finished backup produced. */
    data class Result(
        val fileCount: Int,
        val bytesWritten: Long,
        val includedPrivate: Boolean,
        val suggestedName: String,
    )

    private val contentResolver get() = appContext.contentResolver

    /** The vault directory that is copied into the backup. */
    private val vaultRoot: File get() = vault.vaultDirectory()

    /** The directory a restore is staged in, inside the app sandbox. */
    private val stagingDir: File get() = File(appContext.noBackupFilesDir, "backup_stage")

    // ------------------------------------------------------------- create

    /**
     * Write the whole vault to [target].
     *
     * The private area is only part of the backup while it is unlocked: the
     * private subkey lives behind the biometric gate, and a locked private
     * area cannot be exported without it.
     */
    fun createBackup(target: Uri, options: Options, onProgress: (String) -> Unit): Result {
        val passphraseBytes = options.passphrase.toPassphraseBytes()
        val vmk = vault.vaultMasterKey()
        val privateKey = options.privateSubkey
        // The container key of the `.zrc` files the user already has:
        // without it a restore would orphan every container on disk.
        val containerKey = vault.containerKeyBytes()
        // The build file lives in the sandbox and is removed in every exit
        // path: the destination only ever receives a verified backup.
        val built = File(vault.workDir, "backup-build-${System.currentTimeMillis()}.zcbk")
        try {
            val manifest = JSONObject().apply {
                put("format", BackupContainer.VERSION)
                put("createdAt", System.currentTimeMillis())
                put("appVersion", BuildConfig.VERSION_NAME.substringBefore("-debug"))
                put("publicItems", options.publicItemCount)
                put("privateItems", options.privateItemCount)
                put("albums", options.albumCount)
                put("hasPrivate", privateKey != null)
            }
            val manifestSealed = ZarcNative.nativeSealBlob(vmk, manifest.toString().toByteArray())
            val vmkEnvelope = ZarcNative.nativeCreateRecoveryEnvelope(vmk, passphraseBytes)
            val witness = ZarcNative.nativeCreateRecoveryWitness(vmk)
            val containerEnvelope = containerKey?.let {
                ZarcNative.nativeCreateRecoveryEnvelope(it, passphraseBytes)
            }
            val privateEnvelope = privateKey?.let {
                ZarcNative.nativeCreateRecoveryEnvelope(it, passphraseBytes)
            }

            // Build in the sandbox first, then hand the destination a finished, verified
            // file. Writing the frames straight into a Storage Access Framework
            // stream leaves the container's integrity at the mercy of that
            // stream, and a backup is the one artifact that must never be
            // silently damaged.
            // Build in the sandbox first, then hand the destination a finished, verified
            // file. Writing the frames straight into a Storage Access Framework
            // stream leaves the container's integrity at the mercy of that
            // stream, and a backup is the one artifact that must never be
            // silently damaged.
            var written = 0L
            var files = 0
            built.outputStream().use { output ->
                val writer = BackupContainer.write(output)
                writer.write("manifest.blob", manifestSealed)
                writer.write("keys/vmk.zarc", vmkEnvelope)
                writer.write("keys/vmk.witness", witness)
                if (privateEnvelope != null) writer.write("keys/private.zarc", privateEnvelope)
                if (containerEnvelope != null) writer.write("keys/zrc.zarc", containerEnvelope)

                for (file in collectVaultFiles()) {
                    val name = "vault/${relativeName(file)}"
                    onProgress("Backing up ${file.name}…")
                    // Snapshot first, then frame the snapshot: reading the
                    // length and the bytes of the live vault in two steps is a
                    // race with anything that writes the vault, and a backup
                    // that is off by one byte is unusable at restore time.
                    val snapshot = File(vault.workDir, "backup-snapshot-$files.tmp")
                    file.copyTo(snapshot, overwrite = true)
                    try {
                        written += writer.write(name, snapshot.length(), snapshot.inputStream())
                    } finally {
                        snapshot.delete()
                    }
                    files += 1
                }
            }

            // A backup that cannot walk its own frames is not a backup. One
            // sequential pass over the members turns a silent corruption into
            // a failed backup, before the user's copy is ever touched.
            verifyFraming { built.inputStream() }

            val destination: OutputStream = when (target.scheme) {
                "file" -> FileOutputStream(File(target.path ?: error("a file uri has no path")))
                else -> contentResolver.openOutputStream(target)
                    ?: throw IOException("the chosen destination could not be opened for writing")
            }
            destination.use { output ->
                var delivered = 0L
                built.inputStream().use { input ->
                    val buffer = ByteArray(COPY_BUFFER_BYTES)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        delivered += read
                    }
                }
                output.flush()
                if (delivered != built.length()) {
                    throw IOException(
                        "the destination accepted $delivered of ${built.length()} bytes; " +
                            "the backup was not written completely",
                    )
                }
            }

            // Read the destination back: a backup is the one artifact that
            // must never be silently damaged, and the copy is the last place
            // anything could still go wrong.
            verifyFraming { contentResolver.openInputStream(target) ?: throw IOException("the finished backup could not be read back") }
            return Result(
                fileCount = files,
                bytesWritten = built.length(),
                includedPrivate = privateKey != null,
                suggestedName = defaultBackupName(),
            )
        } finally {
            passphraseBytes.fill(0)
            vmk.fill(0)
            containerKey?.fill(0)
            // The build file is scratch: a verified copy is at the
            // destination, and the sandbox copy is a second thing to lose.
            built.delete()
        }
    }

    /** The file name a new backup is offered with, e.g. `zarc-backup-2026-12-02-1042.zcbk`. */
    fun defaultBackupName(): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date())
        return "zarc-backup-$stamp.zcbk"
    }

    /** Every vault file that belongs in a backup, in a stable order. */
    private fun collectVaultFiles(): List<File> {
        val files = mutableListOf<File>()
        fun walk(directory: File) {
            directory.listFiles()?.forEach { entry ->
                if (entry.isDirectory) {
                    walk(entry)
                } else if (entry.isFile && !isExcluded(entry)) {
                    files.add(entry)
                }
            }
        }
        walk(vaultRoot)
        return files.sortedBy { relativeName(it) }
    }

    /**
     * The device bound parts of the vault: they cannot be opened anywhere
     * else, and a restore re-creates them instead of carrying them along.
     */
    private fun isExcluded(file: File): Boolean {
        val relative = file.relativeTo(vaultRoot).invariantSeparatorsPath
        return relative == "private/gate.bin" || relative.endsWith("/private/gate.bin")
    }

    private fun relativeName(file: File): String =
        file.relativeTo(vaultRoot).invariantSeparatorsPath

    // ------------------------------------------------------------- restore

    /**
     * Stage a backup and prove the passphrase, without touching the vault.
     *
     * The document is copied into the app sandbox first, so a wrong
     * passphrase or a damaged file can never leave the live vault half
     * replaced.
     */
    fun prepareRestore(source: Uri, passphrase: CharArray): PreparedRestore {
        val passphraseBytes = passphrase.toPassphraseBytes()
        // A copy outlives this function: the container envelope of a `.zrc`
        // backup uses the same passphrase, and it is adopted at commit time.
        stagedPassphrase?.fill(0)
        stagedPassphrase = passphraseBytes.copyOf()
        resetStaging()
        try {
            val stream: InputStream = contentResolver.openInputStream(source)
                ?: throw IOException("the backup could not be opened")
            stream.use { input ->
                val reader = BackupContainer.read(input)
                var entry = reader.next()
                while (entry != null) {
                    requireSafeEntryName(entry.name)
                    val target = File(stagingDir, entry.name)
                    target.parentFile?.mkdirs()
                    target.outputStream().use { output ->
                        reader.copyTo(entry, output)
                    }
                    entry = reader.next()
                }
            }

            val envelope = File(stagingDir, "keys/vmk.zarc")
            val witnessFile = File(stagingDir, "keys/vmk.witness")
            if (!envelope.isFile || !witnessFile.isFile) {
                throw IOException("the file carries no vault key; it is not a Zarc backup")
            }
            val vmk = ZarcNative.nativeOpenRecoveryEnvelope(envelope.readBytes(), passphraseBytes)
            try {
                val witness = witnessFile.readBytes()
                if (!ZarcNative.nativeVerifyRecoveryWitness(witness, vmk)) {
                    throw KeystoreFailure(
                        "the passphrase opened the backup, but the key it released " +
                            "is not the vault master key of this backup",
                    )
                }
                val summary = readSummary(vmk)
                val privateSubkey = readPrivateSubkey(passphraseBytes)
                return PreparedRestore(
                    summary = summary,
                    vaultMasterKey = vmk,
                    privateSubkey = privateSubkey,
                )
            } catch (t: Throwable) {
                vmk.fill(0)
                throw t
            }
        } catch (t: Throwable) {
            resetStaging()
            stagedPassphrase?.fill(0)
            stagedPassphrase = null
            throw t
        } finally {
            passphraseBytes.fill(0)
        }
    }

    /**
     * Replace the live vault with the staged backup.
     *
     * @param gateWrapped the private gate blob, re-wrapped with this device's
     *   authentication bound key, or null when the backup holds no private area.
     */
    fun commitRestore(prepared: PreparedRestore, gateWrapped: ByteArray?) {
        val stagedVault = File(stagingDir, "vault")
        if (!stagedVault.isDirectory) {
            throw IOException("the staged backup holds no vault to restore")
        }
        // 1. Erase everything the sandbox holds now: objects, sealed index,
        //    thumbnails, the recycle bins, the private area, the device bound
        //    keys and any half finished rotation.
        eraseVault()
        // 2. Put the encrypted material of the backup back in place.
        copyTree(stagedVault, vaultRoot)
        // 3. Bind the recovered master key to this device's Keystore key.
        vault.restoreKeystoreBinding(prepared.vaultMasterKey)
        if (gateWrapped != null) {
            writeGateBlob(gateWrapped)
        }
        // 4. Stale passphrase envelopes belong to the erased vault; the user
        //    creates new ones for the restored vault when they want them.
        for (name in listOf("vmk.recovery", "vmk.witness", "vmk.next")) {
            File(vault.keysDirectory(), name).delete()
        }
        // 5. The `.zrc` container key travels as its own envelope, so the
        //    containers already on the user's storage keep opening.
        adoptContainerKey()
        resetStaging()
        stagedPassphrase?.fill(0)
        stagedPassphrase = null
    }

    /** Re-wrap the container key of the backup with this device's Keystore key. */
    private fun adoptContainerKey() {
        val envelope = File(stagingDir, "keys/zrc.zarc")
        if (!envelope.isFile) return
        val passphrase = stagedPassphrase ?: return
        val key = ZarcNative.nativeOpenRecoveryEnvelope(envelope.readBytes(), passphrase)
        vault.restoreContainerKey(key)
    }

    /**
     * The backup passphrase, kept while a restore is staged.
     *
     * The container envelope uses the same passphrase as the master key
     * envelope, and the staged restore holds the unwrapped master key in
     * memory - so the passphrase has to survive until the commit completes.
     */
    private var stagedPassphrase: ByteArray? = null

    /** True when the live vault holds anything a backup could lose. */
    fun hasStoredData(): Boolean = vault.hasStoredObjects()

    private fun readSummary(vmk: ByteArray): Summary {
        val manifestFile = File(stagingDir, "manifest.blob")
        val json = if (manifestFile.isFile) {
            JSONObject(String(ZarcNative.nativeOpenBlob(vmk, manifestFile.readBytes())))
        } else {
            JSONObject()
        }
        val staged = stagingDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        return Summary(
            createdAt = json.optLong("createdAt", System.currentTimeMillis()),
            hasPrivate = json.optBoolean("hasPrivate", false),
            publicItems = json.optInt("publicItems", 0),
            privateItems = json.optInt("privateItems", 0),
            albums = json.optInt("albums", 0),
            appVersion = json.optString("appVersion", "unknown"),
            totalBytes = staged,
        )
    }

    /**
     * Unwrap the private subkey of the backup and prove it against the staged
     * private index, so a corrupt backup is reported before the vault is
     * replaced instead of after.
     */
    private fun readPrivateSubkey(passphraseBytes: ByteArray): ByteArray? {
        val envelope = File(stagingDir, "keys/private.zarc")
        if (!envelope.isFile) return null
        val subkey = ZarcNative.nativeOpenRecoveryEnvelope(envelope.readBytes(), passphraseBytes)
        try {
            val privateIndex = File(stagingDir, "vault/private/index.bin")
            if (privateIndex.isFile) {
                runCatching {
                    ZarcNative.nativeOpenBlob(subkey, privateIndex.readBytes())
                }.onFailure {
                    throw IOException(
                        "the private area of this backup is damaged; its media " +
                            "cannot be opened with the recovered key",
                    )
                }
            }
            return subkey
        } catch (t: Throwable) {
            subkey.fill(0)
            throw t
        }
    }

    /** Remove every file the vault owns, then its directories. */
    private fun eraseVault() {
        vaultRoot.deleteRecursively()
        vault.keysDirectory().deleteRecursively()
        vault.ensureDirectories()
    }

    private fun writeGateBlob(wrapped: ByteArray) {
        val gate = File(vaultRoot, "private/gate.bin")
        gate.parentFile?.mkdirs()
        gate.writeBytes(wrapped)
        restrictToOwner(gate)
    }

    private fun copyTree(source: File, target: File) {
        source.listFiles()?.forEach { entry ->
            val destination = File(target, entry.name)
            if (entry.isDirectory) {
                destination.mkdirs()
                copyTree(entry, destination)
            } else {
                entry.copyTo(destination, overwrite = true)
                restrictToOwner(destination)
            }
        }
    }

    private fun restrictToOwner(file: File) {
        file.setReadable(false, false)
        file.setWritable(false, false)
        file.setReadable(true, true)
        file.setWritable(true, true)
    }

    /**
     * Remove the staging directory, and leave no trace of it behind: a
     * restore that failed must not leave a directory that a later audit - or
     * the user - would find in the sandbox.
     */
    private fun resetStaging() {
        stagingDir.deleteRecursively()
    }

    /** A member name may only ever address a path inside the backup. */
    private fun requireSafeEntryName(name: String) {
        require(name.isNotEmpty()) { "the backup holds a member without a name" }
        require(!name.startsWith("/")) { "the backup holds an absolute member name" }
        require(!name.contains("..")) { "the backup holds a member outside itself" }
    }

    private fun CharArray.toPassphraseBytes(): ByteArray {
        val bytes = passphraseBytes(this)
        if (bytes.size < MIN_PASSPHRASE_BYTES) {
            bytes.fill(0)
            throw IOException("a backup passphrase must be at least $MIN_PASSPHRASE_BYTES bytes long")
        }
        return bytes
    }

    private companion object {
        const val MIN_PASSPHRASE_BYTES = 8
        const val COPY_BUFFER_BYTES = 64 * 1024

        /** The version of the app that writes the backup; never hardcoded. */
        val APP_VERSION_NAME: String get() = BuildConfig.VERSION_NAME.substringBefore("-debug")
    }
}

/** Convert a passphrase into UTF-8 bytes without keeping the string. */
internal fun passphraseBytes(passphrase: CharArray): ByteArray {
    val buffer = Charset.forName("UTF-8").encode(java.nio.CharBuffer.wrap(passphrase))
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    return bytes
}