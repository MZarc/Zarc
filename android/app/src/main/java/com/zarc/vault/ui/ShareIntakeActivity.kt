package com.zarc.vault.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.content.IntentCompat
import com.zarc.vault.gallery.GalleryRepository
import com.zarc.vault.gallery.VaultIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The Zarc entry point of the Android share sheet.
 *
 * Zarc appears in the system share sheet for images and videos, and anything
 * shared into it is encrypted straight into the vault and the *gallery*: no
 * picker, no confirmation, no opening the app. The media shows up in the roll
 * the next time the gallery is on screen - and immediately, if it already is,
 * because the intake is announced to the running view model.
 *
 * The activity has no window of its own (`Theme.NoDisplay`), and the platform
 * requires an activity with no window to finish before its first resume - so it
 * launches the import and finishes immediately. The import continues in a
 * process scoped coroutine: the process stays alive for the seconds it takes,
 * and if the system reclaims it mid-import the items already written are
 * complete (each import commits atomically) while the rest is simply lost with
 * a toast that was never shown - the gallery refreshes on its next start.
 */
class ShareIntakeActivity : ComponentActivity() {

    /** Deliberately outside the activity's lifecycle: the work outlives it. */
    private val intakeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val uris: List<Uri> = when (intent?.action) {
            Intent.ACTION_SEND ->
                listOfNotNull(
                    IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java),
                )
            Intent.ACTION_SEND_MULTIPLE ->
                IntentCompat.getParcelableArrayListExtra(
                    intent,
                    Intent.EXTRA_STREAM,
                    Uri::class.java,
                ).orEmpty()
            else -> emptyList()
        }

        if (uris.isEmpty()) {
            finish()
            return
        }

        // The granting app revokes the uri permission as soon as this activity
        // goes away, so the bytes are copied before that happens.
        val repository = GalleryRepository(applicationContext)
        intakeScope.launch {
            runCatching {
                val imported = uris.mapNotNull { uri ->
                    withContext(Dispatchers.IO) {
                        runCatching { repository.import(uri, VaultIndex.ALBUM_NONE) }.getOrNull()
                    }
                }
                if (imported.isNotEmpty()) {
                    IntakeBus.announce(imported.size)
                    Toast.makeText(
                        applicationContext,
                        if (imported.size == 1) {
                            "1 item is now in your Zarc gallery"
                        } else {
                            "${imported.size} items are now in your Zarc gallery"
                        },
                        Toast.LENGTH_LONG,
                    ).show()
                } else {
                    Toast.makeText(
                        applicationContext,
                        "the shared media could not be imported",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
            // The intake owns no lifecycle; keep nothing alive once it is done.
            intakeScope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
        }
        finish()
    }
}