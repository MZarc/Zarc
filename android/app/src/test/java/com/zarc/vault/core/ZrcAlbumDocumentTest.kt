package com.zarc.vault.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the `.zrc` album document format.
 *
 * The regression these guard: an album written without a `cover` key made the
 * whole read throw and come back empty, so newly created albums never showed
 * up in the file explorer. Parsing must be defensive and never lose albums.
 */
class ZrcAlbumDocumentTest {

    private fun album(
        id: String,
        name: String,
        cover: String? = null,
        members: List<String> = emptyList(),
        favorites: List<String> = emptyList(),
    ) = ZrcRepository.ZrcAlbum(id, name, cover, members, favorites)

    @Test
    fun `serialize then parse round-trips every field`() {
        val albums = listOf(
            album("a1", "Trips", cover = "content://cover", members = listOf("m1", "m2"), favorites = listOf("f1")),
            album("a2", "Empty"),
        )

        val parsed = ZrcAlbumDocument.parse(ZrcAlbumDocument.serialize(albums))

        assertEquals(albums, parsed)
    }

    @Test
    fun `an album without a cover key parses with a null cover`() {
        // Exactly what saveAlbums writes for a fresh album: no "cover" key.
        val json = """{"albums":[{"id":"zrc_album_1","name":"Fresh","members":[],"favorites":[]}]}"""

        val parsed = ZrcAlbumDocument.parse(json)

        assertEquals(1, parsed.size)
        assertEquals("zrc_album_1", parsed[0].id)
        assertEquals("Fresh", parsed[0].name)
        assertNull(parsed[0].coverUri)
        assertTrue(parsed[0].memberUris.isEmpty())
    }

    @Test
    fun `missing members and favorites keys yield empty lists`() {
        val json = """{"albums":[{"id":"x","name":"X"}]}"""

        val parsed = ZrcAlbumDocument.parse(json)

        assertEquals(1, parsed.size)
        assertTrue(parsed[0].memberUris.isEmpty())
        assertTrue(parsed[0].favoriteUris.isEmpty())
        assertNull(parsed[0].coverUri)
    }

    @Test
    fun `an entry without an id or a name is skipped`() {
        val json =
            """{"albums":[{"id":"","name":"NoId","members":[],"favorites":[]},""" +
                """{"id":"ok","name":"","members":[],"favorites":[]},""" +
                """{"id":"good","name":"Good","members":["u"],"favorites":[]}]}"""

        val parsed = ZrcAlbumDocument.parse(json)

        assertEquals(1, parsed.size)
        assertEquals("good", parsed[0].id)
        assertEquals(listOf("u"), parsed[0].memberUris)
    }

    @Test
    fun `a malformed document yields an empty list instead of throwing`() {
        assertTrue(ZrcAlbumDocument.parse("not json at all").isEmpty())
        assertTrue(ZrcAlbumDocument.parse("").isEmpty())
        assertTrue(ZrcAlbumDocument.parse("""{"albums":"not an array"}""").isEmpty())
        assertTrue(ZrcAlbumDocument.parse("""{}""").isEmpty())
    }

    @Test
    fun `blank member uris are dropped but real ones are kept`() {
        val json =
            """{"albums":[{"id":"x","name":"X","members":["","keep","  ","also-keep"],"favorites":[]}]}"""

        val parsed = ZrcAlbumDocument.parse(json)

        assertEquals(listOf("keep", "also-keep"), parsed[0].memberUris)
    }

    @Test
    fun `a non-object entry inside the array is skipped`() {
        val json = """{"albums":["junk",{"id":"x","name":"X","members":[],"favorites":[]}]}"""

        val parsed = ZrcAlbumDocument.parse(json)

        assertEquals(1, parsed.size)
        assertEquals("x", parsed[0].id)
    }

    @Test
    fun `the album document is recognised however the provider spelled it`() {
        // A provider that appends the mime extension on create leaves the
        // document as `.zarc_albums.json`; the exact-name lookup missed it
        // and hid every album of the folder.
        assertTrue(isAlbumDocumentName(".zarc_albums"))
        assertTrue(isAlbumDocumentName(".zarc_albums.json"))
        assertTrue(isAlbumDocumentName(".zarc_albums (1).json"))
    }

    @Test
    fun `an unrelated file is never taken for the album document`() {
        assertFalse(isAlbumDocumentName(null))
        assertFalse(isAlbumDocumentName(""))
        assertFalse(isAlbumDocumentName("photo.zrc"))
        assertFalse(isAlbumDocumentName("notes.json"))
        assertFalse(isAlbumDocumentName("zarc_albums"))
    }

    @Test
    fun `the sandbox album store key is stable per folder uri`() {
        val uri = "content://com.android.externalstorage.documents/tree/primary%3ADownloads"

        // The same folder always maps to the same sandbox document.
        assertEquals(albumStoreKey(uri), albumStoreKey(uri))
    }

    @Test
    fun `two different folders never share a sandbox album document`() {
        val a = albumStoreKey("content://.../tree/primary%3ADownloads")
        val b = albumStoreKey("content://.../tree/primary%3ADocuments")

        assertFalse(a == b)
    }

    @Test
    fun `the sandbox album store key is a safe file name`() {
        // Uri-derived characters (: / %) must never reach the file name.
        val key = albumStoreKey("content://com.android.externalstorage.documents/tree/primary%3ADownloads%2FJournal")

        assertTrue(key.startsWith("albums_"))
        assertTrue(key.endsWith(".json"))
        assertTrue(key.none { it in ":/\\%*?\"" })
        assertEquals(7 + 64 + ".json".length, key.length)
    }
}
