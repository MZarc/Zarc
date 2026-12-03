package com.zarc.vault

import android.content.Context
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zarc.vault.core.BackupRepository
import com.zarc.vault.gallery.GalleryRepository
import com.zarc.vault.keystore.KeystoreKeyManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * On-device tests for the encrypted backup.
 *
 * The flaw these tests guard against is the most expensive one the app could
 * have: uninstalling the app - or clearing its data - deletes the whole vault.
 * The backup is the only material that survives that, so the test does exactly
 * that: it writes a backup, wipes the sandbox *and* the Keystore key the way
 * the system would, and then rebuilds the vault from the backup.
 */
@RunWith(AndroidJUnit4::class)
class BackupInstrumentedTest {

    private lateinit var context: Context
    private lateinit var gallery: GalleryRepository
    private lateinit var backup: BackupRepository
    private val passphrase = "correct horse battery staple"

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        gallery = GalleryRepository(context)
        backup = BackupRepository(context, gallery.vault)
        gallery.vault.ensureDirectories()
    }

    @After
    fun tearDown() {
        wipeEverything()
    }

    private fun wipeEverything() {
        // Uninstall equivalent: the sandbox *and* the key binding go away,
        // nothing of the app survives.
        File(context.noBackupFilesDir, "vault").deleteRecursively()
        File(context.noBackupFilesDir, "keys").deleteRecursively()
        File(context.noBackupFilesDir, "backup_stage").deleteRecursively()
        KeystoreKeyManager(context).deleteKey()
    }

    private fun backupFile(name: String): File {
        val directory = File(context.cacheDir, "backup_test")
        directory.mkdirs()
        return File(directory, name)
    }

    @Test
    fun theBackupSurvivesAWipedVaultAndRestoresEveryItem(): Unit = runBlocking {
        val imported = gallery.importSamples(3)

        val target = backupFile("round-trip.zcbk")
        val result = backup.createBackup(
            target = Uri.fromFile(target),
            options = BackupRepository.Options(
                privateSubkey = null,
                passphrase = passphrase.toCharArray(),
                publicItemCount = 3,
                privateItemCount = 0,
                albumCount = gallery.loadIndex().albums.size,
            ),
            onProgress = {},
        )
        assertTrue("the backup holds no member", result.fileCount > 0)

        // Everything the device holds is gone: the sandbox and the key binding.
        wipeEverything()
        val reloaded = GalleryRepository(context)
        assertEquals(0, reloaded.loadIndex().visible.size)

        val prepared = BackupRepository(context, reloaded.vault)
            .prepareRestore(Uri.fromFile(target), passphrase.toCharArray())
        assertFalse("the backup claims a private area without one", prepared.hasPrivate)
        assertEquals(3, prepared.summary.publicItems)

        BackupRepository(context, reloaded.vault).commitRestore(prepared, gateWrapped = null)

        // The vault is back: the index lists the items and the media decrypts.
        val index = reloaded.loadIndex()
        assertEquals(imported.size, index.visible.size)
        assertEquals(
            "the restored ids are not the imported ids",
            imported.toSet(),
            index.visible.map { it.id }.toSet(),
        )
        index.visible.forEach { item ->
            val report = reloaded.vault.verify(item.id)
            assertTrue("the restored object ${item.id} does not verify: $report", report.isNotEmpty())
        }
        // A backup of a wiped vault must be re-readable with the same passphrase.
        val second = BackupRepository(context, reloaded.vault)
        second.createBackup(
            target = Uri.fromFile(backupFile("second.zcbk")),
            options = BackupRepository.Options(
                privateSubkey = null,
                passphrase = passphrase.toCharArray(),
                publicItemCount = index.visible.size,
                privateItemCount = 0,
                albumCount = index.albums.size,
            ),
            onProgress = {},
        )
    }

    @Test
    fun aWrongPassphraseReplacesNothing(): Unit = runBlocking {
        val imported = gallery.importSamples(2)
        val target = backupFile("wrong-passphrase.zcbk")
        backup.createBackup(
            target = Uri.fromFile(target),
            options = BackupRepository.Options(
                privateSubkey = null,
                passphrase = passphrase.toCharArray(),
                publicItemCount = imported.size,
                privateItemCount = 0,
                albumCount = gallery.loadIndex().albums.size,
            ),
            onProgress = {},
        )

        val before = gallery.loadIndex().visible.map { it.id }.toSet()
        val error = runCatching {
            BackupRepository(context, gallery.vault)
                .prepareRestore(Uri.fromFile(target), "a different passphrase".toCharArray())
        }.exceptionOrNull()

        assertNotNull("a wrong passphrase must be rejected", error)
        assertEquals(
            "the live vault was touched by a failed restore",
            before,
            gallery.loadIndex().visible.map { it.id }.toSet(),
        )
        // A failed restore leaves no staging behind that could confuse a
        // later backup.
        assertFalse(File(context.noBackupFilesDir, "backup_stage").exists())
    }

    @Test
    fun aDamagedBackupIsRejectedAndKeepsTheVault(): Unit = runBlocking {
        gallery.importSamples(2)
        val target = backupFile("damaged.zcbk")
        backup.createBackup(
            target = Uri.fromFile(target),
            options = BackupRepository.Options(
                privateSubkey = null,
                passphrase = passphrase.toCharArray(),
                publicItemCount = 2,
                privateItemCount = 0,
                albumCount = gallery.loadIndex().albums.size,
            ),
            onProgress = {},
        )

        // Cut the tail: the same thing an interrupted copy to an SD card does.
        val bytes = target.readBytes()
        target.writeBytes(bytes.copyOf(bytes.size / 2))

        val error = runCatching {
            BackupRepository(context, gallery.vault)
                .prepareRestore(Uri.fromFile(target), passphrase.toCharArray())
        }.exceptionOrNull()
        assertNotNull("a truncated backup must be rejected", error)
        assertEquals(2, gallery.loadIndex().visible.size)
        assertEquals("objects were lost by the failed restore", 2, gallery.objectsDir.listFiles()?.size)
    }

    @Test
    fun aForeignFileIsNotMistakenForABackup(): Unit = runBlocking {
        gallery.importSamples(1)
        val foreign = backupFile("family-photo.zcbk")
        foreign.writeBytes(ByteArray(512) { it.toByte() })
        val error = runCatching {
            BackupRepository(context, gallery.vault)
                .prepareRestore(Uri.fromFile(foreign), passphrase.toCharArray())
        }.exceptionOrNull()
        assertNotNull("a foreign file must be rejected", error)
        assertEquals(1, gallery.loadIndex().visible.size)
    }

    @Test
    fun theBackupExcludesTheDeviceBoundKeyMaterial(): Unit = runBlocking {
        gallery.importSamples(1)
        val target = backupFile("keys.zcbk")
        backup.createBackup(
            target = Uri.fromFile(target),
            options = BackupRepository.Options(
                privateSubkey = null,
                passphrase = passphrase.toCharArray(),
                publicItemCount = 1,
                privateItemCount = 0,
                albumCount = 0,
            ),
            onProgress = {},
        )

        val header = target.readBytes()
        val text = String(header, Charsets.ISO_8859_1)
        assertFalse("the private gate travelled inside the backup", text.contains("gate.bin"))
        assertFalse("the wrapped master key travelled inside the backup", text.contains("vmk.wrapped"))
        assertTrue("the vault material is missing from the backup", text.contains("vault/"))
    }
}