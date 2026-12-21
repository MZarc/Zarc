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

    /** One album of .zrc containers, stored as a hidden JSON file in the folder. */
    data class ZrcAlbum(
        val id: String,
        val name: String,
        val coverUri: String? = null,
        val memberUris: List<String> = emptyList(),
        val favoriteUris: List<String> = emptyList(),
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

    // --------------------------------------------------------- albums
    // Album organisation lives in the app's private storage
    // (noBackupFilesDir), one document per granted folder, keyed by the
    // hash of its tree uri - the same home as the vault's sealed catalog,
    // and out of reach of junk cleaners, file managers and folder sync.
    // Older builds kept a hidden `.zarc_albums.json` inside the shared
    // folder, where a cleaner could delete it and take every album with
    // it; that document is migrated once into the sandbox and then removed
    // from the folder, so the shared folder holds `.zrc` containers only.

    /**
     * The sandbox document that holds every album of [folder].
     *
     * Keyed by [albumStoreKey] so re-granting the same folder keeps its
     * albums, a different folder gets its own document, and no uri-derived
     * character can break the file name.
     */
    private fun albumStoreFile(folder: DocumentFile): File {
        val dir = File(context.noBackupFilesDir, ALBUM_STORE_DIR).apply { mkdirs() }
        return File(dir, albumStoreKey(folder.uri.toString()))
    }

    /**
     * The legacy hidden document older builds wrote inside the shared
     * folder. A provider that appends the MIME extension on create leaves
     * it as `.zarc_albums.json`, and a retry can leave suffixed duplicates
     * behind; the prefix match takes the newest one however it is spelled.
     */
    private fun legacyAlbumDocument(folder: DocumentFile): DocumentFile? =
        folder.listFiles()
            ?.filter { it.isFile && isAlbumDocumentName(it.name) }
            ?.maxByOrNull { it.lastModified() }

    /**
     * One-time migration of the legacy folder document into the sandbox.
     *
     * The sandbox document wins as soon as it exists. The legacy copy is
     * deleted only after the written sandbox document has been read back
     * and parses to the same albums - a failed or partial write leaves the
     * legacy document in place as the source of truth.
     */
    private fun migrateLegacyAlbums(folder: DocumentFile) {
        val store = albumStoreFile(folder)
        if (store.exists()) return
        val legacy = legacyAlbumDocument(folder) ?: return
        val payload = readAll(legacy.uri) ?: return
        val albums = ZrcAlbumDocument.parse(String(payload))
        val verified = runCatching {
            store.writeText(ZrcAlbumDocument.serialize(albums))
            ZrcAlbumDocument.parse(store.readText()) == albums
        }.getOrDefault(false)
        if (!verified) {
            // Keep the legacy document; never strand the albums on a
            // half-written sandbox file.
            store.delete()
            return
        }
        runCatching { legacy.delete() }
    }

    /** Every album of [folder]. Parsing is defensive: a malformed document
     *  yields the albums it can still read instead of hiding all of them. */
    fun listAlbums(folder: DocumentFile): List<ZrcAlbum> {
        val store = albumStoreFile(folder)
        if (!store.exists()) migrateLegacyAlbums(folder)
        val payload = runCatching { store.readText() }.getOrNull() ?: return emptyList()
        return ZrcAlbumDocument.parse(payload)
    }

    /** Persist [albums] as the sandbox album document of [folder]. */
    fun saveAlbums(folder: DocumentFile, albums: List<ZrcAlbum>) {
        if (!albumStoreFile(folder).exists()) migrateLegacyAlbums(folder)
        runCatching {
            albumStoreFile(folder).writeText(ZrcAlbumDocument.serialize(albums))
        }
    }

    /** Create a new album in [folder]. */
    fun createAlbum(folder: DocumentFile, name: String): ZrcAlbum {
        val albums = listAlbums(folder)
        val album = ZrcAlbum(
            id = "zrc_album_" + System.currentTimeMillis(),
            name = name,
        )
        saveAlbums(folder, albums + album)
        return album
    }

    /** Rename an album of [folder]. */
    fun renameAlbum(folder: DocumentFile, id: String, name: String) {
        val albums = listAlbums(folder)
        saveAlbums(folder, albums.map { if (it.id == id) it.copy(name = name) else it })
    }

    /** Delete an album of [folder]. Its containers stay in the folder. */
    fun deleteAlbum(folder: DocumentFile, id: String) {
        val albums = listAlbums(folder)
        saveAlbums(folder, albums.filter { it.id != id })
    }

    /** Set the members of an album of [folder]. */
    fun setAlbumMembers(folder: DocumentFile, id: String, memberUris: List<String>) {
        val albums = listAlbums(folder)
        saveAlbums(folder, albums.map { if (it.id == id) it.copy(memberUris = memberUris) else it })
    }

    /** Set the cover container of an album of [folder]. */
    fun setAlbumCover(folder: DocumentFile, id: String, coverUri: String?) {
        val albums = listAlbums(folder)
        saveAlbums(folder, albums.map { if (it.id == id) it.copy(coverUri = coverUri) else it })
    }

    /** Add a container to an album of [folder]. */
    fun addToAlbum(folder: DocumentFile, id: String, memberUri: String) {
        val albums = listAlbums(folder)
        saveAlbums(folder, albums.map { album ->
            if (album.id == id && memberUri !in album.memberUris) {
                album.copy(memberUris = album.memberUris + memberUri)
            } else album
        })
    }

    /** Drop a deleted container from every album of [folder]. */
    fun dropFromAlbums(folder: DocumentFile, removedUri: String) {
        val albums = listAlbums(folder)
        val changed = albums.map { album ->
            val newMembers = album.memberUris.filter { it != removedUri }
            val newCover = if (album.coverUri == removedUri) null else album.coverUri
            if (newMembers.size != album.memberUris.size || newCover != album.coverUri) {
                album.copy(memberUris = newMembers, coverUri = newCover)
            } else album
        }
        val anyChanged = changed.withIndex().any { (i, c) -> c != albums[i] }
        if (anyChanged) {
            saveAlbums(folder, changed)
        }
    }

    /** Toggle one container's favorite state in [folder]. */
    fun toggleFavorite(folder: DocumentFile, uri: String) {
        val albums = listAlbums(folder)
        val favAlbum = albums.firstOrNull { it.id == ALBUM_FAVOURITES }
        val newFavorites = if (favAlbum != null && favAlbum.favoriteUris.contains(uri)) {
            favAlbum.favoriteUris.filter { it != uri }
        } else {
            (favAlbum?.favoriteUris ?: emptyList()) + uri
        }
        val updated = favAlbum?.copy(favoriteUris = newFavorites)
        val others = albums.filter { it.id != ALBUM_FAVOURITES }
        saveAlbums(folder, others + (if (updated != null) listOf(updated) else emptyList()))
    }

    /** The favorited containers of [folder], newest first. */
    fun favouriteMembers(folder: DocumentFile): List<Entry> {
        val favSet = listAlbums(folder).firstOrNull { it.id == ALBUM_FAVOURITES }
            ?.favoriteUris ?: emptyList()
        if (favSet.isEmpty()) return emptyList()
        val set = favSet.toSet()
        return list(folder).filter { it.uri.toString() in set }
            .sortedByDescending { it.lastModified }
    }

    /** The containers of one album of [folder], newest first. System albums are built live. */
    fun albumMembers(folder: DocumentFile, id: String): List<Entry> {
        return when (id) {
            ALBUM_RECENTS -> list(folder)
            ALBUM_FAVOURITES -> favouriteMembers(folder)
            else -> {
                val album = listAlbums(folder).firstOrNull { it.id == id } ?: return emptyList()
                val memberSet = album.memberUris.toSet()
                list(folder).filter { it.uri.toString() in memberSet }
                    .sortedByDescending { it.lastModified }
            }
        }
    }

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

/**
 * The hidden JSON document older builds kept inside the shared folder.
 * Only the migration still reads it; albums now live in the sandbox.
 */
private const val ALBUMS_FILE_NAME = ".zarc_albums"

/**
 * Whether [name] identifies the legacy folder album document, however the
 * storage provider spelled it: the bare name, the extension-appended
 * `.zarc_albums.json`, or a suffixed duplicate a retry left behind.
 */
internal fun isAlbumDocumentName(name: String?): Boolean =
    name != null && name.startsWith(ALBUMS_FILE_NAME)

/** The sandbox directory holding one album document per granted folder. */
internal const val ALBUM_STORE_DIR = "zrc_albums"

/**
 * The sandbox file name for the album document of the folder identified by
 * [folderUri]: a SHA-256 of the uri, so no uri-derived character can break
 * the file name, the same folder always maps to the same document, and two
 * folders can never collide onto one another's albums.
 */
internal fun albumStoreKey(folderUri: String): String {
    val digest = java.security.MessageDigest.getInstance("SHA-256")
        .digest(folderUri.toByteArray(Charsets.UTF_8))
    return "albums_" + digest.joinToString("") { "%02x".format(it) } + ".json"
}

/** System album id for every container, newest first. */
const val ALBUM_RECENTS = "zrc_album_recents"
/** System album id for favorited containers, newest first. */
const val ALBUM_FAVOURITES = "zrc_album_favourites"