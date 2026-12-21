package com.zarc.vault.core

import org.json.JSONArray
import org.json.JSONObject

/**
 * The on-disk format of a folder's album document: one JSON document per
 * granted folder, kept in the app's private storage (`noBackupFilesDir`),
 * with the legacy `.zarc_albums.json` folder copy migrated into it once.
 *
 * Parsing is defensive by contract: a document that is missing keys, holds
 * the wrong type, or is outright malformed yields the albums it can still
 * read and **never throws**. That is what keeps a partially written, older
 * or hand-edited album file from hiding every album of the folder - the bug
 * this format was rewritten to eliminate, where an album without a `cover`
 * key made the whole read fail and the album list come back empty.
 */
internal object ZrcAlbumDocument {

    /**
     * Parse [json] into the albums it describes. Entries that carry no id or
     * no name are skipped; a malformed document yields an empty list.
     */
    fun parse(json: String): List<ZrcRepository.ZrcAlbum> {
        val array = runCatching { JSONObject(json).optJSONArray("albums") }.getOrNull()
            ?: return emptyList()
        val out = ArrayList<ZrcRepository.ZrcAlbum>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id", "")
            val name = obj.optString("name", "")
            if (id.isEmpty() || name.isEmpty()) continue
            out.add(
                ZrcRepository.ZrcAlbum(
                    id = id,
                    name = name,
                    // `optString` with a non-empty fallback never returns
                    // null, so this is safe where the old `optString(k, null)`
                    // was not. A blank cover means "no cover".
                    coverUri = obj.optString("cover", "").takeIf { it.isNotBlank() },
                    memberUris = stringList(obj.optJSONArray("members")),
                    favoriteUris = stringList(obj.optJSONArray("favorites")),
                )
            )
        }
        return out
    }

    /** Serialise [albums] to the document format [parse] reads. */
    fun serialize(albums: List<ZrcRepository.ZrcAlbum>): String {
        val arr = JSONArray()
        albums.forEach { album ->
            arr.put(
                JSONObject().apply {
                    put("id", album.id)
                    put("name", album.name)
                    album.coverUri?.let { put("cover", it) }
                    put("members", JSONArray(album.memberUris))
                    put("favorites", JSONArray(album.favoriteUris))
                }
            )
        }
        return JSONObject().apply { put("albums", arr) }.toString()
    }

    /** A JSON array of strings as a list, skipping absent or blank entries. */
    private fun stringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val out = ArrayList<String>(array.length())
        for (i in 0 until array.length()) {
            // The non-empty fallback means this never returns null.
            val value = array.optString(i, "")
            if (value.isNotBlank()) out.add(value)
        }
        return out
    }
}
