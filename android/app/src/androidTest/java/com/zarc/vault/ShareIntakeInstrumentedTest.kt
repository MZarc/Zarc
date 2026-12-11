package com.zarc.vault

import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zarc.vault.gallery.GalleryRepository
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * On-device test for the share sheet intake.
 *
 * The promise of the share sheet is narrow: media shared into Zarc from
 * another app ends up in the encrypted gallery *without* the app being
 * opened, and the gallery that is already on screen learns about it. This
 * test drives the exact path - an `ACTION_SEND` intent with a document uri -
 * and checks the vault afterwards.
 */
@RunWith(AndroidJUnit4::class)
class ShareIntakeInstrumentedTest {

    private lateinit var context: android.content.Context
    private lateinit var gallery: GalleryRepository

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        gallery = GalleryRepository(context)
        gallery.vault.ensureDirectories()
    }

    @After
    fun tearDown() {
        gallery.loadIndex().items.forEach { item ->
            File(gallery.objectsDir.parentFile, "bin/${item.id}").delete()
            File(gallery.objectsDir, item.id).delete()
        }
        File(gallery.objectsDir.parentFile, "index.bin").delete()
        File(gallery.objectsDir.parentFile, "thumbs").deleteRecursively()
        File(context.noBackupFilesDir, "keys").deleteRecursively()
    }

    @Test
    fun aSingleSharedItemLandsInTheGallery(): Unit = runBlocking {
        val before = gallery.loadIndex().visible.size
        val shared = File(context.cacheDir, "exports/shared-intake.jpg")
        shared.parentFile?.mkdirs()
        shared.writeBytes(ByteArray(2048) { (it % 251).toByte() })

        val uri: Uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            shared,
        )
        val intent = Intent(context, com.zarc.vault.ui.ShareIntakeActivity::class.java).apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_STREAM, uri)
            type = "image/jpeg"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            // Started from a non-activity context, the way the system share
            // sheet does it.
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)

        // The intake runs off the main thread and then finishes; give it a
        // bounded moment to land in the sealed index.
        val imported = withTimeoutOrNull(20_000) {
            while (gallery.loadIndex().visible.size <= before) {
                kotlinx.coroutines.delay(100)
            }
            true
        }
        assertTrue("the shared item must appear in the gallery index", imported == true)
        val index = gallery.loadIndex()
        assertEquals(
            "exactly one item must be added",
            before + 1,
            index.visible.size,
        )
        val item = index.visible.maxBy { it.takenAt }
        assertTrue("the item must be an object that verifies", gallery.vault.verify(item.id).isNotEmpty())
        shared.delete()
    }
}