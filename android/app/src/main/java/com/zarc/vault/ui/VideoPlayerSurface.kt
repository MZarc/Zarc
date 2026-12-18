package com.zarc.vault.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.View
import android.view.Window
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem as PlaybackItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/**
 * A decrypted video played by ExoPlayer, shared by the vault and `.zrc`
 * viewers.
 *
 * [active] is true only while this page is the settled, fully visible page of
 * its pager, so an adjacent or half-swiped page never starts playback.
 * Playback is muted by default, can be unmuted, and can be expanded into a
 * full-screen dialog locked to the video's own portrait or landscape aspect.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun DecryptedVideoSurface(
    id: String,
    prepare: suspend () -> File?,
    fallbackWidth: Int,
    fallbackHeight: Int,
    active: Boolean,
    controlsVisible: Boolean,
    onToggleChrome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val player = remember(id) {
        ExoPlayer.Builder(context).build().apply { volume = 0f }
    }
    var file by remember(id) { mutableStateOf<File?>(null) }
    var prepared by remember(id) { mutableStateOf(false) }
    var failed by remember(id) { mutableStateOf(false) }
    var playing by remember(id) { mutableStateOf(false) }
    var wantsPlaying by remember(id) { mutableStateOf(true) }
    var muted by remember(id) { mutableStateOf(true) }
    var position by remember(id) { mutableLongStateOf(0L) }
    var duration by remember(id) { mutableLongStateOf(0L) }
    var videoSize by remember(id) { mutableStateOf<VideoSize?>(null) }
    var fullscreen by remember(id) { mutableStateOf(false) }
    var fullscreenStartPosition by remember(id) { mutableLongStateOf(0L) }
    var fullscreenStartPlaying by remember(id) { mutableStateOf(false) }
    var fullscreenLandscape by remember(id) { mutableStateOf<Boolean?>(null) }
    val latestPrepare by rememberUpdatedState(prepare)

    LaunchedEffect(id) {
        val preparedFile = withContext(Dispatchers.IO) {
            runCatching { latestPrepare() }.getOrNull()
        }
        if (preparedFile == null || !preparedFile.exists()) {
            failed = true
        } else {
            file = preparedFile
            player.setMediaItem(PlaybackItem.fromUri(Uri.fromFile(preparedFile)))
            player.prepare()
            prepared = true
        }
    }

    DisposableEffect(id) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    duration = player.duration.coerceAtLeast(0L)
                }
                if (playbackState == Player.STATE_ENDED) {
                    playing = false
                    wantsPlaying = false
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                failed = true
                playing = false
            }

            override fun onVideoSizeChanged(size: VideoSize) {
                videoSize = size
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
            file?.delete()
            file = null
            prepared = false
        }
    }

    LaunchedEffect(player, file) {
        if (file == null) return@LaunchedEffect
        while (isActive) {
            position = player.currentPosition.coerceAtLeast(0L)
            duration = player.duration.coerceAtLeast(0L)
            delay(250)
        }
    }

    // Play only while this video is the settled page and not hidden behind the
    // full-screen dialog. Leaving the page pauses without clearing the user's
    // play/pause intent.
    LaunchedEffect(active, fullscreen, prepared, wantsPlaying, failed) {
        if (!prepared || !active || fullscreen || !wantsPlaying || failed) {
            if (prepared) player.pause()
        } else if (player.playbackState != Player.STATE_ENDED) {
            player.play()
        }
    }

    SideEffect {
        player.volume = if (muted) 0f else 1f
    }

    val inlineLandscape = remember(videoSize, fallbackWidth, fallbackHeight) {
        videoSize?.let(::landscapeOf) ?: landscapeFromDimensions(fallbackWidth, fallbackHeight)
    }
    val canToggleFullscreen = active && prepared && !failed

    Box(modifier.background(Color.Black)) {
        VideoPlayerContent(
            player = player,
            controlsVisible = controlsVisible,
            onToggleChrome = onToggleChrome,
            failed = failed,
            playing = playing,
            position = position,
            duration = duration,
            muted = muted,
            onToggleMute = { muted = !muted },
            fullscreen = false,
            fullscreenEnabled = canToggleFullscreen,
            onToggleFullscreen = {
                if (prepared && !failed) {
                    fullscreenStartPosition = runCatching { player.currentPosition }
                        .getOrDefault(position)
                        .coerceAtLeast(0L)
                    fullscreenStartPlaying = wantsPlaying &&
                        !failed &&
                        player.playbackState != Player.STATE_ENDED
                    fullscreenLandscape = inlineLandscape
                    player.pause()
                    fullscreen = true
                }
            },
            onPlayPause = {
                if (playing) {
                    wantsPlaying = false
                    player.pause()
                } else if (active && !fullscreen && prepared && !failed) {
                    wantsPlaying = true
                    if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
                    player.play()
                }
            },
            onSeek = { fraction ->
                if (prepared && duration > 0L) {
                    val target = (fraction.coerceIn(0f, 1f) * duration).toLong()
                    player.seekTo(target)
                    position = target
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        val currentFile = file
        if (fullscreen && currentFile != null) {
            FullscreenVideoDialog(
                file = currentFile,
                startPosition = fullscreenStartPosition,
                startPlaying = fullscreenStartPlaying,
                muted = muted,
                onToggleMute = { muted = !muted },
                initialLandscape = fullscreenLandscape,
                onExit = { exitPosition, exitPlaying ->
                    if (fullscreen) {
                        val target = exitPosition.coerceAtLeast(0L)
                        runCatching { player.seekTo(target) }
                        position = target
                        wantsPlaying = exitPlaying
                        fullscreen = false
                    }
                },
            )
        }
    }
}

@Composable
private fun VideoPlayerContent(
    player: ExoPlayer,
    controlsVisible: Boolean,
    onToggleChrome: () -> Unit,
    failed: Boolean,
    playing: Boolean,
    position: Long,
    duration: Long,
    muted: Boolean,
    onToggleMute: () -> Unit,
    fullscreen: Boolean,
    fullscreenEnabled: Boolean,
    onToggleFullscreen: () -> Unit,
    onPlayPause: () -> Unit,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.background(Color.Black)) {
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    this.player = player
                }
            },
            update = { view -> view.player = player },
            modifier = Modifier.fillMaxSize(),
        )

        // A tap anywhere on the video toggles the chrome and the controls.
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(player) {
                    detectTapGestures(onTap = { onToggleChrome() })
                },
        )

        if (failed) {
            Text(
                text = "The video could not be decoded",
                color = Color.White,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        if (controlsVisible && !failed) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable(onClick = onPlayPause),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (playing) ZarcIcons.Pause else ZarcIcons.Play,
                    contentDescription = if (playing) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp),
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f)),
                        ),
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onToggleMute) {
                        Icon(
                            imageVector = if (muted) ZarcIcons.VolumeOff else ZarcIcons.VolumeUp,
                            contentDescription = if (muted) "Unmute video" else "Mute video",
                            tint = Color.White,
                        )
                    }
                    IconButton(
                        onClick = onToggleFullscreen,
                        enabled = fullscreenEnabled,
                    ) {
                        Icon(
                            imageVector = if (fullscreen) ZarcIcons.FullscreenExit else ZarcIcons.Fullscreen,
                            contentDescription = if (fullscreen) "Exit fullscreen" else "Fullscreen",
                            tint = if (fullscreenEnabled) {
                                Color.White
                            } else {
                                Color.White.copy(alpha = 0.35f)
                            },
                        )
                    }
                }
                Slider(
                    value = if (duration > 0L) {
                        (position.toFloat() / duration).coerceIn(0f, 1f)
                    } else {
                        0f
                    },
                    onValueChange = onSeek,
                )
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        text = formatPlayback(position),
                        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                        color = Color.White,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = formatPlayback(duration),
                        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.75f),
                    )
                }
            }
        }
    }
}

/**
 * Full-screen playback in its own secure dialog. A separate player keeps the
 * inline PlayerView untouched while the dialog switches orientation to match
 * the video, then hands the position and play state back on exit.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun FullscreenVideoDialog(
    file: File,
    startPosition: Long,
    startPlaying: Boolean,
    muted: Boolean,
    onToggleMute: () -> Unit,
    initialLandscape: Boolean?,
    onExit: (Long, Boolean) -> Unit,
) {
    val context = LocalContext.current
    val path = file.absolutePath
    val player = remember(path) {
        ExoPlayer.Builder(context).build().apply { volume = 0f }
    }
    var failed by remember(path) { mutableStateOf(false) }
    var playing by remember(path) { mutableStateOf(false) }
    var wantsPlaying by remember(path) { mutableStateOf(startPlaying) }
    var position by remember(path) { mutableLongStateOf(startPosition.coerceAtLeast(0L)) }
    var duration by remember(path) { mutableLongStateOf(0L) }
    var controlsVisible by remember(path) { mutableStateOf(true) }
    var landscape by remember(path) { mutableStateOf(initialLandscape) }
    var exiting by remember(path) { mutableStateOf(false) }
    val latestOnExit by rememberUpdatedState(onExit)

    LaunchedEffect(path) {
        player.setMediaItem(PlaybackItem.fromUri(Uri.fromFile(file)))
        player.seekTo(startPosition.coerceAtLeast(0L))
        player.playWhenReady = startPlaying
        player.prepare()
    }

    DisposableEffect(path) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    duration = player.duration.coerceAtLeast(0L)
                }
                if (playbackState == Player.STATE_ENDED) {
                    playing = false
                    wantsPlaying = false
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                failed = true
                playing = false
            }

            override fun onVideoSizeChanged(size: VideoSize) {
                landscapeOf(size)?.let { landscape = it }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(path) {
        while (isActive) {
            position = player.currentPosition.coerceAtLeast(0L)
            duration = player.duration.coerceAtLeast(0L)
            delay(250)
        }
    }

    LaunchedEffect(wantsPlaying, failed) {
        if (!failed && wantsPlaying) player.play() else player.pause()
    }

    SideEffect {
        player.volume = if (muted) 0f else 1f
    }

    fun finish() {
        if (exiting) return
        exiting = true
        val currentPosition = runCatching { player.currentPosition }
            .getOrDefault(position)
            .coerceAtLeast(0L)
        val ended = runCatching { player.playbackState == Player.STATE_ENDED }
            .getOrDefault(false)
        latestOnExit(currentPosition, wantsPlaying && !failed && !ended)
    }

    Dialog(
        onDismissRequest = { finish() },
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            securePolicy = SecureFlagPolicy.SecureOn,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        FullscreenOrientation(landscape)
        FullscreenSystemBars()
        VideoPlayerContent(
            player = player,
            controlsVisible = controlsVisible,
            onToggleChrome = { controlsVisible = !controlsVisible },
            failed = failed,
            playing = playing,
            position = position,
            duration = duration,
            muted = muted,
            onToggleMute = onToggleMute,
            fullscreen = true,
            fullscreenEnabled = true,
            onToggleFullscreen = { finish() },
            onPlayPause = {
                if (playing) {
                    wantsPlaying = false
                    player.pause()
                } else if (!failed) {
                    wantsPlaying = true
                    if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
                    player.play()
                }
            },
            onSeek = { fraction ->
                if (duration > 0L) {
                    val target = (fraction.coerceIn(0f, 1f) * duration).toLong()
                    player.seekTo(target)
                    position = target
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** Lock the activity to the video's own orientation while fullscreen is open. */
@Composable
private fun FullscreenOrientation(landscape: Boolean?) {
    if (landscape == null) return
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() } ?: return
    DisposableEffect(activity, landscape) {
        val previous = runCatching { activity.requestedOrientation }
            .getOrDefault(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
        val requested = if (landscape) {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        runCatching {
            if (activity.requestedOrientation != requested) {
                activity.requestedOrientation = requested
            }
        }
        onDispose {
            runCatching {
                if (activity.requestedOrientation != previous) {
                    activity.requestedOrientation = previous
                }
            }
        }
    }
}

/** Hide the system bars inside the fullscreen dialog and restore them on exit. */
@Composable
private fun FullscreenSystemBars() {
    val view = LocalView.current
    val context = LocalContext.current
    if (view.isInEditMode) return
    DisposableEffect(view) {
        val dialogWindow = findDialogWindow(view)
        val activityWindow = context.findActivity()?.window
        val controllers = listOfNotNull(
            dialogWindow?.let { WindowCompat.getInsetsController(it, view) },
            activityWindow?.let { WindowCompat.getInsetsController(it, it.decorView) },
        )
        controllers.forEach { controller ->
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controllers.forEach { controller ->
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
}

private fun findDialogWindow(view: View): Window? {
    var current: View? = view
    while (current != null) {
        if (current is DialogWindowProvider) return current.window
        current = current.parent as? View
    }
    return null
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun landscapeFromDimensions(width: Int, height: Int): Boolean? = when {
    width <= 0 || height <= 0 -> null
    width > height -> true
    height > width -> false
    else -> null
}

private fun landscapeOf(size: VideoSize): Boolean? {
    if (size.width <= 0 || size.height <= 0) return null
    val rotated = size.unappliedRotationDegrees % 180 != 0
    val width = if (rotated) size.height else size.width
    val height = if (rotated) size.width else size.height
    return landscapeFromDimensions(width, height)
}

/** Format a playback position as `m:ss` or `h:mm:ss`. */
private fun formatPlayback(milliseconds: Long): String {
    val total = (milliseconds / 1000).coerceAtLeast(0)
    val seconds = total % 60
    val minutes = total / 60
    return if (minutes >= 60) {
        "%d:%02d:%02d".format(minutes / 60, minutes % 60, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
