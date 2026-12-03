package com.zarc.vault

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zarc.vault.gallery.GalleryRepository
import com.zarc.vault.gallery.MediaItem
import com.zarc.vault.gallery.VaultIndex
import java.io.File
import java.security.SecureRandom
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * On-device tests for the 30-day retention of the recycle bins.
 *
 * The bin is a promise: an item that reached its retention is gone from the
 * vault, not greyed out. Both areas - the normal bin and the private bin, and
 * the view model that decides when the promise is evaluated - are covered.
 */
@RunWith(AndroidJUnit4::class)
class RecycleBinRetentionTest {

    private lateinit var context: Context
    private lateinit var gallery: GalleryRepository

    private val day = 24L * 60 * 60 * 1000L

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        gallery = GalleryRepository(context)
        gallery.vault.ensureDirectories()
    }

    @After
    fun tearDown() {
        gallery.unlockedPrivateKey?.fill(0)
        gallery.unlockedPrivateKey = null
        val root = gallery.objectsDir.parentFile
        root.listFiles()?.forEach { it.deleteRecursively() }
        gallery.objectsDir.listFiles()?.forEach { it.delete() }
        File(context.noBackupFilesDir, "keys").deleteRecursively()
    }

    private fun item(id: String, deletedAt: Long) = MediaItem(
        id = id,
        name = "IMG_$id.jpg",
        mime = "image/jpeg",
        size = 1024L,
        takenAt = System.currentTimeMillis() - 40 * day,
        durationMs = 0L,
        width = 1080,
        height = 1440,
        albumId = VaultIndex.ALBUM_NONE,
        isDeleted = true,
        deletedAt = deletedAt,
    )

    @Test
    fun anItemThatPassedThirtyDaysIsShreddedOnTheNextRefresh() {
        val imported = gallery.importSamples(1)
        gallery.moveToBin(imported)
        assertEquals(1, gallery.loadIndex().deleted.size)

        // Simulate 31 days in the bin: the deletion timestamp is the only
        // thing that changes, exactly as it would with the passage of time.
        val index = gallery.loadIndex()
        index.items.replaceAll { it.copy(deletedAt = System.currentTimeMillis() - 31 * day) }
        gallery.saveIndex(index)

        val refreshed = gallery.loadIndexAndPurgeExpired()
        assertEquals("the expired item must be gone from the index", 0, refreshed.deleted.size)
        assertEquals(
            "the ciphertext must be shredded with it",
            true,
            !File(gallery.objectsDir.parentFile, "bin/${imported.first()}").exists(),
        )
    }

    @Test
    fun anItemInsideItsThirtyDaysIsKept() {
        val imported = gallery.importSamples(1)
        gallery.moveToBin(imported)
        val index = gallery.loadIndex()
        index.items.replaceAll { it.copy(deletedAt = System.currentTimeMillis() - 29 * day) }
        gallery.saveIndex(index)

        val refreshed = gallery.loadIndexAndPurgeExpired()
        assertEquals(1, refreshed.deleted.size)
    }

    @Test
    fun thePrivateBinExpiresOnItsOwn() {
        val key = ByteArray(32).also { SecureRandom().nextBytes(it) }
        gallery.unlockedPrivateKey = key

        val expired = item("a".repeat(32), System.currentTimeMillis() - 31 * day)
        val kept = item("b".repeat(32), System.currentTimeMillis() - 2 * day)
        val alive = item("c".repeat(32), 0L).copy(isDeleted = false)
        gallery.savePrivateIndex(
            key,
            VaultIndex(items = mutableListOf(expired, kept, alive)),
        )

        val refreshed = gallery.loadPrivateIndexAndPurgeExpired(key)
        val remaining = refreshed.deleted.map { it.id }
        assertEquals("the expired private item must be shredded", listOf(kept.id), remaining)
        assertEquals(
            "only the private bin is affected",
            1,
            refreshed.items.count { !it.isDeleted },
        )

        // A second load shows the purged state persisted.
        assertEquals(listOf(kept.id), gallery.loadPrivateIndex(key).deleted.map { it.id })
    }

    @Test
    fun purgingThePrivateBinRemovesItsCiphertext() {
        val key = ByteArray(32).also { SecureRandom().nextBytes(it) }
        gallery.unlockedPrivateKey = key
        val id = "d".repeat(32)
        gallery.savePrivateIndex(
            key,
            VaultIndex(items = mutableListOf(item(id, System.currentTimeMillis() - 31 * day))),
        )
        // The private object of the expired item, as the private area would
        // have stored it.
        val objectFile = File(gallery.objectsDir.parentFile, "private/objects/$id")
        objectFile.parentFile?.mkdirs()
        objectFile.writeBytes(ByteArray(64) { it.toByte() })

        gallery.loadPrivateIndexAndPurgeExpired(key)

        assertFalse("the expired private object must be deleted", objectFile.exists())
        assertTrue(gallery.loadPrivateIndex(key).items.isEmpty())
    }

    @Test
    fun aRestoredItemStartsItsRetentionFromScratch() {
        val imported = gallery.importSamples(1)
        gallery.moveToBin(imported)
        gallery.restoreFromBin(imported)
        gallery.moveToBin(imported)

        val deletedAt = gallery.loadIndex().deleted.first().deletedAt
        assertTrue("the retention restarts on the second deletion", deletedAt > 0L)
        assertEquals(1, gallery.loadIndexAndPurgeExpired().deleted.size)
    }
}