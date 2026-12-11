package com.zarc.vault

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zarc.vault.archive.ArchiveRepository
import com.zarc.vault.core.BackupRepository
import com.zarc.vault.gallery.GalleryRepository
import com.zarc.vault.keystore.KeystoreKeyManager
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * On-device tests for the `.zrc` containers.
 *
 * The promise: media in a `.zrc` file carries no media magic, so no gallery,
 * viewer or scanner on the phone can open it - and Zarc opens it with one tap,
 * because the container key lives on this device and never crosses the screen.
 */
@RunWith(AndroidJUnit4::class)
class ZrcContainerTest {

    private lateinit var context: Context
    private lateinit var gallery: GalleryRepository
    private lateinit var archive: ArchiveRepository

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        gallery = GalleryRepository(context)
        gallery.vault.ensureDirectories()
        archive = ArchiveRepository(context)
    }

    @After
    fun tearDown() {
        gallery.unlockedPrivateKey?.fill(0)
        gallery.unlockedPrivateKey = null
        File(context.noBackupFilesDir, "vault").deleteRecursively()
        File(context.noBackupFilesDir, "keys").deleteRecursively()
        File(context.noBackupFilesDir, "backup_stage").deleteRecursively()
        File(context.cacheDir, "zrc_test").deleteRecursively()
    }

    private fun container(name: String): File {
        val directory = File(context.cacheDir, "zrc_test")
        directory.mkdirs()
        return File(directory, name)
    }

    private val passphrase get() = gallery.vault.containerPassphrase()

    @Test
    fun aContainerIsMediaToZarcAndOpaqueToEveryoneElse(): Unit = runBlocking {
        val ids = gallery.importSamples(3)
        val index = gallery.loadIndex()
        val sources = ids.mapNotNull { id ->
            val item = index.find(id) ?: return@mapNotNull null
            com.zarc.vault.archive.ArchivePhotoSource(
                displayName = item.name,
                sizeBytes = item.size,
                localFile = gallery.decrypt(item, false),
            )
        }

        val file = container("media.zrc")
        archive.createArchive(
            outputFile = file,
            inputUris = emptyList(),
            displayNames = emptyList(),
            coverIndex = 0,
            passphrase = passphrase,
            createAsPolyglotJpeg = false,
        )
        // The URI-driven entry point is what the app uses; the sources above
        // were only to have media on device.
        val direct = archive.createArchiveFromSources(
            outputFile = file,
            sources = sources,
            coverIndex = 0,
            passphrase = passphrase,
            createAsPolyglotJpeg = false,
        ).getOrThrow()

        val bytes = direct.readBytes()
        assertTrue("the container must exist and hold data", bytes.size > 4)
        // No JPEG and no MP4: no other app recognises the payload.
        assertFalse("no JPEG magic", bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte())
        assertFalse("no ISO base media magic", bytes.copyOfRange(4, 8).contentEquals(byteArrayOf(0x66, 0x74, 0x79, 0x70)))

        // Zarc reads it with one tap: the same passphrase, no prompt.
        val manifest = archive.readManifest(direct, passphrase).getOrThrow()
        assertEquals(3, manifest.objects.size)
        val wrong = archive.readManifest(direct, "not the device key")
        assertTrue("a wrong passphrase must fail", wrong.isFailure)
    }

    @Test
    fun theContainerKeyIsStableAndDeviceBound(): Unit = runBlocking {
        val before = passphrase
        assertEquals("the key must not change between calls", before, passphrase)

        // Losing the Keystore key loses the key: the containers on the phone
        // become unreadable, exactly like the vault itself, and the next
        // device gets a fresh one.
        KeystoreKeyManager(context).deleteKey()
        File(context.noBackupFilesDir, "keys").deleteRecursively()
        val afterWipe = passphrase
        assertTrue("a wiped device must not keep the old key", afterWipe != before)
    }

    @Test
    fun aRestoredBackupKeepsTheContainersOpenable(): Unit = runBlocking {
        val ids = gallery.importSamples(2)
        val index = gallery.loadIndex()
        val sources = ids.mapNotNull { id ->
            val item = index.find(id) ?: return@mapNotNull null
            com.zarc.vault.archive.ArchivePhotoSource(
                displayName = item.name,
                sizeBytes = item.size,
                localFile = gallery.decrypt(item, false),
            )
        }
        val file = container("kept.zrc")
        archive.createArchiveFromSources(
            outputFile = file,
            sources = sources,
            coverIndex = 0,
            passphrase = passphrase,
            createAsPolyglotJpeg = false,
        ).getOrThrow()
        val before = passphrase

        val backupTarget = container("backup.zcbk")
        BackupRepository(context, gallery.vault).createBackup(
            target = android.net.Uri.fromFile(backupTarget),
            options = BackupRepository.Options(
                privateSubkey = null,
                passphrase = "container backup passphrase".toCharArray(),
                publicItemCount = index.visible.size,
                privateItemCount = 0,
                albumCount = index.albums.size,
            ),
            onProgress = {},
        )

        // Uninstall equivalent, restore, and the container still opens.
        File(context.noBackupFilesDir, "vault").deleteRecursively()
        File(context.noBackupFilesDir, "keys").deleteRecursively()
        KeystoreKeyManager(context).deleteKey()
        val restored = gallery.vault
        val restorer = BackupRepository(context, restored)
        val prepared = restorer.prepareRestore(
            android.net.Uri.fromFile(backupTarget),
            "container backup passphrase".toCharArray(),
        )
        restorer.commitRestore(prepared, gateWrapped = null)

        assertEquals(
            "the restored device must open the same containers",
            before,
            restored.containerPassphrase(),
        )
        val manifest = archive.readManifest(file, restored.containerPassphrase()).getOrThrow()
        assertEquals(2, manifest.objects.size)
    }
}