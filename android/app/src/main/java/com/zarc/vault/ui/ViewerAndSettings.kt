package com.zarc.vault.ui

import android.app.Activity
import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.activity.compose.BackHandler
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import android.content.Intent
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.TextButton

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem as PlaybackItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.zarc.vault.BuildConfig
import com.zarc.vault.gallery.Album
import com.zarc.vault.gallery.BinRetention
import com.zarc.vault.gallery.GalleryRepository
import com.zarc.vault.gallery.MediaItem
import com.zarc.vault.ui.theme.ZarcPalette
import java.io.File
import org.json.JSONObject
import java.util.Locale
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Format a byte count for the details of the viewer. */
internal fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    bytes < 1024L * 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    else -> String.format(Locale.US, "%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0))
}

/**
 * The full screen viewer.
 *
 * The media is decrypted into memory for the duration of the view; the
 * decrypted copy is never written to the disk.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen(
    initialItem: MediaItem,
    items: List<MediaItem> = listOf(initialItem),
    isPrivate: Boolean,
    repository: GalleryRepository,
    onClose: () -> Unit,
    onSaved: () -> Unit = {},
    onOpenWith: (MediaItem) -> Unit,
    onOpenInSplit: () -> Unit,
    onDelete: (MediaItem) -> Unit,
    onReencrypt: (MediaItem) -> Unit,
    onRename: (MediaItem) -> Unit,
    onEditDate: (MediaItem) -> Unit,
    onToggleFavorite: (MediaItem) -> Unit,
    onRestore: ((MediaItem) -> Unit)? = null,
    onMoveToPrivate: ((MediaItem) -> Unit)? = null,
    onSetAsCover: ((MediaItem) -> Unit)? = null,
) {
    val initialPage = remember(initialItem.id, items) {
        val idx = items.indexOfFirst { it.id == initialItem.id }
        if (idx >= 0) idx else 0
    }
    val pagerState = rememberPagerState(initialPage = initialPage) { items.size }
    LaunchedEffect(initialItem.id) {
        val idx = items.indexOfFirst { it.id == initialItem.id }
        if (idx >= 0 && idx != pagerState.currentPage) {
            pagerState.scrollToPage(idx)
        }
    }
    val currentItem = items.getOrNull(pagerState.currentPage) ?: initialItem

    var menu by remember(currentItem.id) { mutableStateOf(false) }
    var chrome by remember(currentItem.id) { mutableStateOf(true) }
    var showInfo by remember(currentItem.id) { mutableStateOf(false) }
    // View transforms: rotate (0/90/180/270) and horizontal flip. Non-destructive
    // view state only - the original container is never modified until saved.
    var rotation by remember(currentItem.id) { mutableIntStateOf(0) }
    var flipX by remember(currentItem.id) { mutableStateOf(false) }
    var showSaveDialog by remember(currentItem.id) { mutableStateOf(false) }
    val hasEdits = rotation != 0 || flipX
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    BackHandler(enabled = !showSaveDialog) {
        when {
            menu -> menu = false
            showInfo -> showInfo = false
            hasEdits -> showSaveDialog = true
            else -> onClose()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        HorizontalPager(
            state = pagerState,
            key = { items.getOrNull(it)?.id ?: it },
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 84.dp), // MiniRoll height + padding: scrubber stays above miniroll
        ) { page ->
            val pageItem = items.getOrNull(page) ?: currentItem
            if (pageItem.isVideo) {
                val pageSettled = pagerState.currentPage == page &&
                    pagerState.settledPage == page &&
                    !pagerState.isScrollInProgress
                VideoSurface(
                    item = pageItem,
                    repository = repository,
                    controlsVisible = chrome,
                    onToggleChrome = { chrome = !chrome },
                    active = pageSettled,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                ZoomableMedia(
                    repository = repository,
                    item = pageItem,
                    isPrivate = isPrivate,
                    onSingleTap = { chrome = !chrome },
                    modifier = Modifier.fillMaxSize()
                        .graphicsLayer {
                            rotationZ = rotation.toFloat()
                            scaleX = if (flipX) -1f else 1f
                        },
                )
            }
        }

        AnimatedVisibility(
            visible = chrome,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
        ) {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = currentItem.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = repository.formatDate(currentItem.takenAt),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.7f),
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (hasEdits) {
                            showSaveDialog = true
                        } else {
                            onClose()
                        }
                    }) {
                        Icon(ZarcIcons.Back, contentDescription = "Close", tint = Color.White)
                    }
                },
                actions = {
                    if (!currentItem.isDeleted && !currentItem.isVideo) {
                        IconButton(onClick = { rotation = (rotation + 90) % 360 }) {
                            Icon(
                                imageVector = ZarcIcons.Rotate,
                                contentDescription = "Rotate 90\u00B0",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        IconButton(onClick = { flipX = !flipX }) {
                            Icon(
                                imageVector = ZarcIcons.Flip,
                                contentDescription = "Flip horizontal",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    if (!currentItem.isDeleted) {
                        IconButton(onClick = { menu = true }) {
                            Icon(
                                imageVector = ZarcIcons.MoreVert,
                                contentDescription = "More options",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                modifier = Modifier.background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent),
                    ),
                ),
            )
        }

        // Dedicated bottom action bar for Recycle Bin items (Samsung Gallery style)
        AnimatedVisibility(
            visible = chrome && currentItem.isDeleted,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
        ) {
            val now = System.currentTimeMillis()
            // Read the retention rule from the same place the shredder does, so
            // the label can never claim days that the vault still holds.
            val daysLeft = BinRetention.daysLeft(currentItem.deletedAt, now)
            val deletedAtFormatted = if (currentItem.deletedAt > 0L) repository.formatDate(currentItem.deletedAt) else "Recently"
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f)),
                        ),
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Deleted on $deletedAtFormatted · $daysLeft days left",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = Color.White.copy(alpha = 0.85f),
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onRestore != null) {
                        Surface(
                            onClick = {
                                ZarcHaptics.click(context)
                                onRestore(currentItem)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            tonalElevation = 6.dp,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = ZarcIcons.Restore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Restore",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = {
                            ZarcHaptics.click(context)
                            onDelete(currentItem)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.9f),
                        tonalElevation = 6.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = ZarcIcons.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Delete",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }
        }

        // Small Tile Filmstrip (Samsung Gallery Carousel) at the bottom
        AnimatedVisibility(
            visible = chrome && !currentItem.isDeleted && items.size > 1,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 12.dp),
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
        ) {
            val filmstripState = rememberLazyListState()

            LaunchedEffect(pagerState.currentPage) {
                filmstripState.animateScrollToItem(maxOf(0, pagerState.currentPage - 2))
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)),
                        ),
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                LazyRow(
                    state = filmstripState,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(items, key = { _, it -> it.id }) { index, tileItem ->
                        val isSelected = index == pagerState.currentPage
                        Box(
                            modifier = Modifier
                                .size(if (isSelected) 48.dp else 40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .then(
                                    if (isSelected) {
                                        Modifier.border(2.dp, Color.White, RoundedCornerShape(8.dp))
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable {
                                    ZarcHaptics.click(context)
                                    scope.launch {
                                        pagerState.animateScrollToPage(index)
                                    }
                                },
                        ) {
                            MediaThumbnail(
                                repository = repository,
                                item = tileItem,
                                isPrivate = isPrivate,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
    }

    ImmersiveChrome(hidden = !chrome)

    if (menu) {
        ZarcSheet(onDismiss = { menu = false }) {
            SheetHeader(
                title = currentItem.name,
                subtitle = "${repository.formatDate(currentItem.takenAt)} · ${formatBytes(currentItem.size)}",
            )
            Text(
                text = "${currentItem.width} × ${currentItem.height} · ${currentItem.mime}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
            )
            SheetAction(
                icon = ZarcIcons.Info,
                title = "Details",
                subtitle = "View full metadata, dimensions and encryption details",
                onClick = {
                    menu = false
                    showInfo = true
                },
            )
            SheetAction(
                icon = ZarcIcons.Edit,
                title = "Rename",
                subtitle = "Change the display name",
                onClick = {
                    menu = false
                    onRename(currentItem)
                },
            )
            SheetAction(
                icon = ZarcIcons.DateRange,
                title = "Date and time",
                subtitle = "Change when the media was captured",
                onClick = {
                    menu = false
                    onEditDate(currentItem)
                },
            )
            if (!currentItem.isPrivate) {
                SheetAction(
                    icon = if (currentItem.isFavorite) ZarcIcons.Star else ZarcIcons.StarBorder,
                    title = if (currentItem.isFavorite) "Remove from favourites" else "Add to favourites",
                    subtitle = if (currentItem.isFavorite) {
                        "Move it back to the roll"
                    } else {
                        "Move it into the favourite album"
                    },
                    tint = ZarcPalette.favourite,
                    onClick = {
                        menu = false
                        onToggleFavorite(currentItem)
                    },
                )
            }
            SheetAction(
                icon = ZarcIcons.Split,
                title = "Open in split window",
                subtitle = "See two media items at the same time",
                onClick = {
                    menu = false
                    onOpenInSplit()
                },
            )
            SheetAction(
                icon = ZarcIcons.OpenWith,
                title = "Open with another app",
                subtitle = "Hand a decrypted copy to another application",
                onClick = {
                    menu = false
                    onOpenWith(currentItem)
                },
            )
            if (!currentItem.isPrivate && onMoveToPrivate != null) {
                SheetAction(
                    icon = ZarcIcons.Lock,
                    title = "Move to Private Vault",
                    subtitle = "Double-encrypt and hide from gallery",
                    onClick = {
                        menu = false
                        onMoveToPrivate(currentItem)
                    },
                )
            }
            if (onSetAsCover != null) {
                SheetAction(
                    icon = ZarcIcons.Albums,
                    title = "Set as album cover",
                    subtitle = "Use this photo as the album thumbnail",
                    onClick = {
                        menu = false
                        onSetAsCover(currentItem)
                    },
                )
            }
            SheetAction(
                icon = ZarcIcons.Shield,
                title = "Encrypt again",
                subtitle = "Re-wrap the object under a fresh data key",
                onClick = {
                    menu = false
                    onReencrypt(currentItem)
                },
            )
            SheetAction(
                icon = ZarcIcons.Delete,
                title = "Delete",
                subtitle = "Move the item to the bin",
                destructive = true,
                onClick = {
                    menu = false
                    onDelete(currentItem)
                },
            )
        }
    }

    if (showInfo) {
        MediaInfoDialog(
            items = listOf(currentItem),
            repository = repository,
            onDismiss = { showInfo = false },
        )
    }

    VaultSaveDialog(
        showSaveDialog = showSaveDialog,
        onDismiss = { showSaveDialog = false },
        onSave = {
            showSaveDialog = false
            scope.launch {
                val saved = saveEditedVaultMedia(currentItem, repository, rotation, flipX)
                if (saved) {
                    rotation = 0
                    flipX = false
                    onSaved()
                    onClose()
                }
            }
        },
        onDiscard = {
            showSaveDialog = false
            rotation = 0
            flipX = false
            onClose()
        },
    )
}

/** The decoded full-size images of the viewer, kept in memory only. */
object ViewerImageCache {
    private val cache = object : LruCache<String, Bitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun get(key: String): Bitmap? = cache.get(key)

    fun put(key: String, bitmap: Bitmap) {
        cache.put(key, bitmap)
    }

    fun clear() = cache.evictAll()

    /** Reduce the cache under memory pressure. */
    fun trim(level: Int) {
        when {
            level >= android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE -> cache.evictAll()
            level >= android.content.ComponentCallbacks2.TRIM_MEMORY_MODERATE ->
                cache.trimToSize(48 * 1024 * 1024 / 4)
            else -> cache.trimToSize(48 * 1024 * 1024 / 2)
        }
    }
}

/**
 * A decoded image with smooth pinch to zoom, centroid aware panning, double
 * tap to zoom in and out, and a single tap callback that lets the viewer hide
 * its chrome.
 */
@Composable
private fun ZoomableMedia(
    repository: GalleryRepository,
    item: MediaItem,
    isPrivate: Boolean,
    modifier: Modifier = Modifier,
    maxDimension: Int = 2560,
    onSingleTap: () -> Unit = {},
) {
    val cacheKey = "${item.id}@$maxDimension"
    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offsetX by remember(item.id) { mutableFloatStateOf(0f) }
    var offsetY by remember(item.id) { mutableFloatStateOf(0f) }
    var bitmap by remember(item.id) {
        mutableStateOf(if (isPrivate) null else ViewerImageCache.get(cacheKey))
    }
    var failed by remember(item.id) { mutableStateOf(false) }
    var animationJob by remember(item.id) { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(item.id, isPrivate) {
        if (bitmap == null) {
            val decoded = withContext(Dispatchers.IO) {
                repository.decodeForViewer(item, maxDimension)
            }
            if (decoded == null) {
                failed = true
            } else {
                if (!isPrivate) ViewerImageCache.put(cacheKey, decoded)
                bitmap = decoded
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val viewportWidth = constraints.maxWidth.toFloat()
        val viewportHeight = constraints.maxHeight.toFloat()
        val aspect = when {
            bitmap != null -> bitmap!!.width.toFloat() / bitmap!!.height.coerceAtLeast(1)
            item.width > 0 && item.height > 0 -> item.width.toFloat() / item.height
            else -> 1f
        }
        val displayedWidth = min(viewportWidth, viewportHeight * aspect)
        val displayedHeight = min(viewportHeight, viewportWidth / aspect)

        fun maxOffsetX(candidate: Float): Float =
            ((displayedWidth * candidate - viewportWidth) / 2f).coerceAtLeast(0f)

        fun maxOffsetY(candidate: Float): Float =
            ((displayedHeight * candidate - viewportHeight) / 2f).coerceAtLeast(0f)

        fun clampOffsets(candidate: Float) {
            offsetX = offsetX.coerceIn(-maxOffsetX(candidate), maxOffsetX(candidate))
            offsetY = offsetY.coerceIn(-maxOffsetY(candidate), maxOffsetY(candidate))
        }

        // A split pane resizes as the divider moves: keep the zoomed view inside
        // the new pane so the media still reaches the divider, never a black
        // letterbox beside it.
        LaunchedEffect(constraints.maxWidth, constraints.maxHeight) {
            if (scale > 1f) {
                clampOffsets(scale)
            } else {
                offsetX = 0f
                offsetY = 0f
            }
        }

        fun animateTo(targetScale: Float, targetX: Float, targetY: Float) {
            animationJob?.cancel()
            val startScale = scale
            val startX = offsetX
            val startY = offsetY
            animationJob = scope.launch {
                animate(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = tween(220),
                ) { fraction, _ ->
                    scale = startScale + (targetScale - startScale) * fraction
                    offsetX = startX + (targetX - startX) * fraction
                    offsetY = startY + (targetY - startY) * fraction
                }
            }
        }

        val current = bitmap
        if (current != null) {
            Image(
                bitmap = current.asImageBitmap(),
                contentDescription = item.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offsetX
                        translationY = offsetY
                    }
                    .pointerInput(item.id, displayedWidth, displayedHeight) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var zoom = 1f
                            var pan = Offset.Zero
                            var pastTouchSlop = false
                            val touchSlop = viewConfiguration.touchSlop

                            do {
                                val event = awaitPointerEvent()
                                val pressedPointers = event.changes.filter { it.pressed }
                                val count = pressedPointers.size

                                if (count >= 2) {
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = false)

                                    if (!pastTouchSlop) {
                                        zoom *= zoomChange
                                        pan += panChange
                                        val centroidSize = event.calculateCentroidSize(useCurrent = false)
                                        val zoomMotion = kotlin.math.abs(1f - zoom) * centroidSize
                                        val panMotion = pan.getDistance()
                                        if (zoomMotion > touchSlop || panMotion > touchSlop) {
                                            pastTouchSlop = true
                                        }
                                    }

                                    if (pastTouchSlop) {
                                        animationJob?.cancel()
                                        val oldScale = scale
                                        val nextScale = (oldScale * zoomChange).coerceIn(1f, 6f)
                                        if (nextScale != oldScale) {
                                            val factor = nextScale / oldScale
                                            val centerX = centroid.x - size.width / 2f
                                            val centerY = centroid.y - size.height / 2f
                                            offsetX = offsetX * factor + centerX * (1f - factor)
                                            offsetY = offsetY * factor + centerY * (1f - factor)
                                        }
                                        offsetX += panChange.x
                                        offsetY += panChange.y
                                        scale = nextScale
                                        clampOffsets(nextScale)

                                        event.changes.forEach { it.consume() }
                                    }
                                } else if (count == 1 && scale > 1.05f) {
                                    val panChange = event.calculatePan()
                                    if (!pastTouchSlop) {
                                        pan += panChange
                                        if (pan.getDistance() > touchSlop) {
                                            pastTouchSlop = true
                                        }
                                    }
                                    if (pastTouchSlop) {
                                        animationJob?.cancel()
                                        // Multiply by scale so panning a zoomed image
                                        // moves content faster than the finger,
                                        // matching the magnified view.
                                        offsetX += panChange.x * scale
                                        offsetY += panChange.y * scale
                                        clampOffsets(scale)
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } while (event.changes.any { it.pressed })

                            if (scale < 1.05f && scale != 1f) {
                                animateTo(1f, 0f, 0f)
                            }
                        }
                    }
                    .pointerInput(item.id) {
                        detectTapGestures(
                            onTap = { onSingleTap() },
                            onDoubleTap = { position ->
                                val target = if (scale > 1.05f) 1f else 2.5f
                                if (target == 1f) {
                                    animateTo(1f, 0f, 0f)
                                } else {
                                    val factor = target / scale
                                    val centerX = position.x - size.width / 2f
                                    val centerY = position.y - size.height / 2f
                                    val targetX = (offsetX * factor + centerX * (1f - factor))
                                        .coerceIn(-maxOffsetX(target), maxOffsetX(target))
                                    val targetY = (offsetY * factor + centerY * (1f - factor))
                                        .coerceIn(-maxOffsetY(target), maxOffsetY(target))
                                    animateTo(target, targetX, targetY)
                                }
                            },
                        )
                    },
            )
        } else {
            if (failed) {
                Text(
                    text = "The media could not be decoded",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(36.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 3.dp,
                )
            }
        }
    }
}

/** Hide the system bars while the viewer is immersive, and restore them. */
@Composable
private fun ImmersiveChrome(hidden: Boolean) {
    val view = LocalView.current
    val context = LocalContext.current
    if (view.isInEditMode) return
    DisposableEffect(hidden) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (hidden) {
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }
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

/**
 * A decrypted video played by ExoPlayer.
 *
 * The player has no platform controller: the controls are Compose, so the
 * same tap that hides the viewer chrome also hides the video controls. The
 * decrypted file lives in the cache and is deleted when the surface leaves
 * the composition.
 */
@Composable
private fun VideoSurface(
    item: MediaItem,
    repository: GalleryRepository,
    controlsVisible: Boolean,
    onToggleChrome: () -> Unit,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    DecryptedVideoSurface(
        id = item.id,
        prepare = { repository.preparePlayback(item) },
        fallbackWidth = item.width,
        fallbackHeight = item.height,
        active = active,
        controlsVisible = controlsVisible,
        onToggleChrome = onToggleChrome,
        modifier = modifier,
    )
}

/**
 * Save changes dialog: appears when the vault viewer closes with pending
 * rotate/flip edits. Re-seals the object with the applied transforms and
 * writes it back to the vault.
 */
@Composable
private fun VaultSaveDialog(
    showSaveDialog: Boolean,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
) {
    if (!showSaveDialog) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save changes?") },
        text = {
            Text("Rotated or flipped changes will be saved to the vault.")
        },
        confirmButton = {
            TextButton(onClick = onDiscard) { Text("Discard") }
        },
        dismissButton = {
            TextButton(onClick = onSave) { Text("Save") }
        },
    )
}

/**
 * Save rotated/flipped edits back to the vault object via the repository,
 * which moves the index to the re-encrypted object and refreshes the
 * thumbnail. Returns true on success.
 */
private suspend fun saveEditedVaultMedia(
    item: com.zarc.vault.gallery.MediaItem,
    repository: com.zarc.vault.gallery.GalleryRepository,
    rotation: Int,
    flipX: Boolean,
): Boolean = withContext(Dispatchers.IO) {
    repository.saveTransformedImage(item, rotation, flipX) != null
}

/**
 * Two media items next to each other.
 *
 * Each pane can be replaced from the roll, so two pictures can be compared
 * without leaving the application. The panes stack vertically in portrait and
 * sit side by side in landscape; the divider is draggable so the split can be
 * adjusted, like the Samsung gallery.
 */
@Composable
fun SplitViewerScreen(
    primary: MediaItem,
    secondary: MediaItem?,
    repository: GalleryRepository,
    candidates: List<MediaItem>,
    /** The albums of the area being viewed; empty hides the picker's Albums tab. */
    albums: List<Album> = emptyList(),
    onPickPrimary: (MediaItem) -> Unit,
    onPickSecondary: (MediaItem) -> Unit,
    onSwap: () -> Unit,
    onClose: () -> Unit,
) {
    var picker by remember { mutableStateOf<Int?>(null) }
    // The picker's two tabs - the same Roll / Albums choice the file
    // explorer's split picker offers - and the album being browsed.
    var pickerTab by remember { mutableStateOf(0) }
    var pickerAlbumId by remember { mutableStateOf<String?>(null) }
    var chrome by remember { mutableStateOf(true) }
    var ratio by remember { mutableFloatStateOf(0.5f) }

    // Every open of the picker starts on the Roll tab.
    LaunchedEffect(picker) {
        if (picker != null) {
            pickerTab = 0
            pickerAlbumId = null
        }
    }

    val safeCandidates = remember(candidates, primary, secondary) {
        if (candidates.isNotEmpty()) candidates
        else listOfNotNull(primary, secondary)
    }

    val primaryInitIndex = remember(primary.id, safeCandidates) {
        val idx = safeCandidates.indexOfFirst { it.id == primary.id }
        if (idx >= 0) idx else 0
    }
    val secondaryInitIndex = remember(secondary?.id, safeCandidates) {
        val idx = if (secondary != null) safeCandidates.indexOfFirst { it.id == secondary.id } else 0
        if (idx >= 0) idx else 0
    }

    val primaryPagerState = rememberPagerState(
        initialPage = primaryInitIndex.coerceIn(0, maxOf(0, safeCandidates.size - 1)),
    ) { safeCandidates.size }

    val secondaryPagerState = rememberPagerState(
        initialPage = secondaryInitIndex.coerceIn(0, maxOf(0, safeCandidates.size - 1)),
    ) { safeCandidates.size }

    val scope = rememberCoroutineScope()

    LaunchedEffect(primaryPagerState) {
        snapshotFlow { primaryPagerState.currentPage }
            .collect { page ->
                safeCandidates.getOrNull(page)?.let { item ->
                    if (item.id != primary.id) onPickPrimary(item)
                }
            }
    }

    LaunchedEffect(secondaryPagerState) {
        snapshotFlow { secondaryPagerState.currentPage }
            .collect { page ->
                safeCandidates.getOrNull(page)?.let { item ->
                    if (secondary != null && item.id != secondary.id) onPickSecondary(item)
                }
            }
    }

    LaunchedEffect(primary.id) {
        val idx = safeCandidates.indexOfFirst { it.id == primary.id }
        if (idx >= 0 && idx != primaryPagerState.currentPage) {
            primaryPagerState.scrollToPage(idx)
        }
    }
    LaunchedEffect(secondary?.id) {
        if (secondary != null) {
            val idx = safeCandidates.indexOfFirst { it.id == secondary.id }
            if (idx >= 0 && idx != secondaryPagerState.currentPage) {
                secondaryPagerState.scrollToPage(idx)
            }
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        val wide = maxWidth > maxHeight
        val minRatio = 0.2f
        val totalWidth = constraints.maxWidth
        val totalHeight = constraints.maxHeight

        if (wide) {
            Row(Modifier.fillMaxSize()) {
                SplitPaneView(
                    item = primary,
                    candidates = safeCandidates,
                    pagerState = primaryPagerState,
                    repository = repository,
                    chrome = chrome,
                    isTopPane = true,
                    isBottomPane = true,
                    onSingleTap = { chrome = !chrome },
                    onChange = { picker = 0 },
                    onPickItem = { idx, item ->
                        scope.launch { primaryPagerState.animateScrollToPage(idx) }
                        onPickPrimary(item)
                    },
                    modifier = Modifier
                        .weight(ratio)
                        .fillMaxHeight(),
                )
                SplitPaneView(
                    item = secondary,
                    candidates = safeCandidates,
                    pagerState = if (secondary != null) secondaryPagerState else null,
                    repository = repository,
                    chrome = chrome,
                    isTopPane = true,
                    isBottomPane = true,
                    onSingleTap = { chrome = !chrome },
                    onChange = { picker = 1 },
                    onPickItem = { idx, item ->
                        scope.launch { secondaryPagerState.animateScrollToPage(idx) }
                        onPickSecondary(item)
                    },
                    modifier = Modifier
                        .weight(1f - ratio)
                        .fillMaxHeight(),
                )
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                SplitPaneView(
                    item = primary,
                    candidates = safeCandidates,
                    pagerState = primaryPagerState,
                    repository = repository,
                    chrome = chrome,
                    isTopPane = true,
                    isBottomPane = false,
                    onSingleTap = { chrome = !chrome },
                    onChange = { picker = 0 },
                    onPickItem = { idx, item ->
                        scope.launch { primaryPagerState.animateScrollToPage(idx) }
                        onPickPrimary(item)
                    },
                    modifier = Modifier
                        .weight(ratio)
                        .fillMaxWidth(),
                )
                SplitPaneView(
                    item = secondary,
                    candidates = safeCandidates,
                    pagerState = if (secondary != null) secondaryPagerState else null,
                    repository = repository,
                    chrome = chrome,
                    isTopPane = false,
                    isBottomPane = true,
                    onSingleTap = { chrome = !chrome },
                    onChange = { picker = 1 },
                    onPickItem = { idx, item ->
                        scope.launch { secondaryPagerState.animateScrollToPage(idx) }
                        onPickSecondary(item)
                    },
                    modifier = Modifier
                        .weight(1f - ratio)
                        .fillMaxWidth(),
                )
            }
        }

        // Floating Split Divider Overlay (Eliminates the thick black gap between panes)
        Box(
            modifier = if (wide) {
                Modifier
                    .fillMaxHeight()
                    .width(36.dp)
                    .offset { IntOffset((totalWidth * ratio - 18.dp.toPx()).roundToInt(), 0) }
            } else {
                Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .offset { IntOffset(0, (totalHeight * ratio - 18.dp.toPx()).roundToInt()) }
            },
            contentAlignment = Alignment.Center,
        ) {
            SplitDivider(
                vertical = !wide,
                onDrag = { delta ->
                    if (wide) {
                        ratio = (ratio + delta / totalWidth.toFloat()).coerceIn(minRatio, 1f - minRatio)
                    } else {
                        ratio = (ratio + delta / totalHeight.toFloat()).coerceIn(minRatio, 1f - minRatio)
                    }
                },
            )
        }

        // Top App Bar
        AnimatedVisibility(
            visible = chrome,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.88f), Color.Transparent),
                        ),
                    )
                    .statusBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onClose) {
                        Icon(
                            ZarcIcons.Close,
                            contentDescription = "Close the split view",
                            tint = Color.White,
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Split View",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                        )
                        Text(
                            text = "Swipe left/right or tap mini-roll to switch",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.7f),
                        )
                    }
                    IconButton(onClick = onSwap, enabled = secondary != null) {
                        Icon(
                            imageVector = ZarcIcons.Swap,
                            contentDescription = "Swap the panes",
                            tint = if (secondary != null) Color.White else Color.White.copy(alpha = 0.3f),
                        )
                    }
                }
            }
        }
    }

    ImmersiveChrome(hidden = !chrome)

    val target = picker
    if (target != null) {
        val other = if (target == 0) secondary else primary
        val pool = safeCandidates.filter { it.id != other?.id }
        // Albums that actually hold something in the current pool; an empty
        // albums list hides the tab row and keeps the picker as it was.
        val pickerAlbums = albums.filter { album -> pool.any { it.albumId == album.id } }
        val browsingAlbum = if (pickerTab == 1) {
            pickerAlbumId?.let { id -> albums.firstOrNull { it.id == id } }
        } else null
        val choices = browsingAlbum?.let { album -> pool.filter { it.albumId == album.id } } ?: pool
        ZarcSheet(onDismiss = { picker = null }) {
            SheetHeader(
                title = if (target == 0) "Replace the first photo" else "Choose the second photo",
                subtitle = when {
                    browsingAlbum != null ->
                        "${browsingAlbum.name} - " + plural(choices.size, "item")
                    pickerTab == 1 -> plural(pickerAlbums.size, "album")
                    else -> plural(choices.size, "item")
                },
            )
            if (albums.isNotEmpty()) {
                // The same two tabs the file explorer's split picker offers.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = pickerTab == 0,
                        onClick = { pickerTab = 0; pickerAlbumId = null },
                        label = { Text("Roll") },
                    )
                    FilterChip(
                        selected = pickerTab == 1,
                        onClick = { pickerTab = 1 },
                        label = { Text("Albums") },
                    )
                }
            }
            when {
                pickerTab == 1 && albums.isNotEmpty() && browsingAlbum == null -> {
                    if (pickerAlbums.isEmpty()) {
                        Text(
                            text = "No album holds another item yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp),
                        )
                    } else {
                        // Lazy and height-bounded so only the visible album
                        // rows are composed inside the scrolling sheet.
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp),
                        ) {
                            items(pickerAlbums, key = { it.id }) { album ->
                                SheetAction(
                                    icon = ZarcIcons.Albums,
                                    title = album.name,
                                    subtitle = plural(pool.count { it.albumId == album.id }, "item"),
                                    onClick = { pickerAlbumId = album.id },
                                )
                            }
                        }
                    }
                }
                choices.isEmpty() -> Text(
                    text = if (browsingAlbum != null) {
                        "This album holds no other item."
                    } else {
                        "The roll holds no other item yet."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp),
                )
                else -> {
                    if (browsingAlbum != null) {
                        SheetAction(
                            icon = ZarcIcons.Back,
                            title = "Back to albums",
                            subtitle = "Choose a different album",
                            onClick = { pickerAlbumId = null },
                        )
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        items(choices, key = { it.id }) { candidate ->
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (target == 0) onPickPrimary(candidate) else onPickSecondary(candidate)
                                        picker = null
                                    },
                            ) {
                                MediaThumbnail(
                                    repository = repository,
                                    item = candidate,
                                    isPrivate = candidate.isPrivate,
                                    contentDescription = candidate.name,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SplitDivider(
    vertical: Boolean,
    onDrag: (Float) -> Unit,
) {
    val dragModifier = Modifier.pointerInput(vertical) {
        detectDragGestures { change, amount ->
            change.consume()
            onDrag(if (vertical) amount.y else amount.x)
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(dragModifier),
        contentAlignment = Alignment.Center,
    ) {
        // Continuous ultra-thin hairline divider line
        Box(
            modifier = (if (vertical) {
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
            } else {
                Modifier
                    .fillMaxHeight()
                    .width(1.dp)
            }).background(
                if (vertical) {
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color(0xFFB389F9).copy(alpha = 0.4f),
                            Color.White.copy(alpha = 0.85f),
                            Color(0xFFB389F9).copy(alpha = 0.4f),
                            Color.Transparent,
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color(0xFFB389F9).copy(alpha = 0.4f),
                            Color.White.copy(alpha = 0.85f),
                            Color(0xFFB389F9).copy(alpha = 0.4f),
                            Color.Transparent,
                        )
                    )
                }
            ),
        )

        // Sleek centered grab pill with fixed dimensions
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF14131A),
            border = BorderStroke(1.dp, Color(0xFFB389F9).copy(alpha = 0.75f)),
            shadowElevation = 6.dp,
            modifier = if (vertical) {
                Modifier
                    .width(36.dp)
                    .height(5.dp)
            } else {
                Modifier
                    .width(5.dp)
                    .height(36.dp)
            },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = (if (vertical) {
                        Modifier.width(16.dp).height(2.dp)
                    } else {
                        Modifier.width(2.dp).height(16.dp)
                    })
                        .clip(RoundedCornerShape(1.dp))
                        .background(Color(0xFFB389F9)),
                )
            }
        }
    }
}

/** One pane of the split viewer, with media swiping and embedded mini-roll. */
@Composable
private fun SplitPaneView(
    item: MediaItem?,
    candidates: List<MediaItem>,
    pagerState: androidx.compose.foundation.pager.PagerState?,
    repository: GalleryRepository,
    chrome: Boolean,
    isTopPane: Boolean,
    isBottomPane: Boolean,
    modifier: Modifier = Modifier,
    onSingleTap: () -> Unit,
    onChange: () -> Unit,
    onPickItem: (Int, MediaItem) -> Unit,
) {
    val context = LocalContext.current
    val filmstripState = rememberLazyListState()

    if (pagerState != null) {
        LaunchedEffect(pagerState.currentPage) {
            filmstripState.animateScrollToItem(maxOf(0, pagerState.currentPage - 2))
        }
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        if (item == null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onChange)
                    .padding(24.dp),
            ) {
                Icon(
                    imageVector = ZarcIcons.Roll,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.5f),
                    modifier = Modifier.size(44.dp),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Tap to choose a second photo",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.7f),
                )
            }
        } else if (pagerState != null) {
            HorizontalPager(
                state = pagerState,
                key = { candidates.getOrNull(it)?.id ?: it },
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val pageItem = candidates.getOrNull(page) ?: item
                if (pageItem.isVideo) {
                    val pageSettled = pagerState.currentPage == page &&
                        pagerState.settledPage == page &&
                        !pagerState.isScrollInProgress
                    VideoSurface(
                        item = pageItem,
                        repository = repository,
                        controlsVisible = chrome,
                        onToggleChrome = onSingleTap,
                        active = pageSettled,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    ZoomableMedia(
                        repository = repository,
                        item = pageItem,
                        isPrivate = pageItem.isPrivate,
                        maxDimension = 1600,
                        onSingleTap = onSingleTap,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // Chrome: Item name badge (TopStart) with proper clearance so it never hides behind top header
            AnimatedVisibility(
                visible = chrome,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .then(if (isTopPane) Modifier.statusBarsPadding().padding(top = 56.dp) else Modifier)
                    .padding(start = 12.dp, top = 8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.2f)),
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .widthIn(max = 180.dp),
                    )
                }
            }

            // Chrome: Change photo button (TopEnd) with proper clearance
            AnimatedVisibility(
                visible = chrome,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .then(if (isTopPane) Modifier.statusBarsPadding().padding(top = 56.dp) else Modifier)
                    .padding(end = 12.dp, top = 8.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.65f),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.2f)),
                    modifier = Modifier
                        .size(36.dp)
                        .clickable(onClick = onChange),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = ZarcIcons.Roll,
                            contentDescription = "Choose photo",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Chrome: Mini-Roll (BottomCenter) anchored firmly inside this pane!
            AnimatedVisibility(
                visible = chrome && candidates.size > 1,
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .then(if (isBottomPane) Modifier.navigationBarsPadding() else Modifier)
                    .padding(bottom = 8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.2f)),
                    modifier = Modifier.padding(horizontal = 10.dp),
                ) {
                    LazyRow(
                        state = filmstripState,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.height(48.dp),
                    ) {
                        itemsIndexed(candidates, key = { _, c -> c.id }) { index, tileItem ->
                            val isSelected = index == pagerState.currentPage
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 38.dp else 32.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .then(
                                        if (isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp))
                                        else Modifier.border(0.5.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                                    )
                                    .clickable {
                                        ZarcHaptics.click(context)
                                        onPickItem(index, tileItem)
                                    },
                            ) {
                                MediaThumbnail(
                                    repository = repository,
                                    item = tileItem,
                                    isPrivate = tileItem.isPrivate,
                                    contentDescription = tileItem.name,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Safe app icon loader that seamlessly handles AdaptiveIconDrawable, VectorDrawable, and Bitmap on any Android version. */
@Composable
private fun AppIconImage(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val appIcon = remember(context) {
        runCatching {
            val drawable = context.packageManager.getApplicationIcon(context.packageName)
            val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: 144
            val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: 144
            val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bmp)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bmp.asImageBitmap()
        }.getOrNull()
    }

    if (appIcon != null) {
        Image(
            bitmap = appIcon,
            contentDescription = "Zarc Vault",
            modifier = modifier,
        )
    } else {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = ZarcIcons.Shield,
                contentDescription = "Zarc Vault",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp),
            )
        }
    }
}

/** Understated luxury developer credit card with clean typography and minimalist styling. */
@Composable
private fun LuxuryCreditPill(
    onEmailClick: () -> Unit,
    onWebsiteClick: () -> Unit,
    onGithubClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF14131A),
        border = BorderStroke(
            1.dp,
            Brush.horizontalGradient(
                listOf(
                    Color.White.copy(alpha = 0.08f),
                    Color(0xFFB389F9).copy(alpha = 0.35f),
                    Color.White.copy(alpha = 0.08f),
                )
            ),
        ),
        shadowElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
        ) {
            // Tracked uppercase category label
            Text(
                text = "DEVELOPED BY",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    fontSize = 11.sp,
                ),
                color = Color(0xFFB389F9),
            )

            Spacer(Modifier.height(6.dp))

            // Author Name
            Text(
                text = "Meet Mistry",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                ),
                color = Color.White,
            )

            Spacer(Modifier.height(4.dp))

            // Subtle philosophy tagline
            Text(
                text = "Crafted with zero-knowledge cryptography, privacy, and performance.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.65f),
            )

            Spacer(Modifier.height(18.dp))

            // Action chips: Email, Portfolio, GitHub
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Email
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onEmailClick),
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1F1D27),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.1f)),
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(ZarcIcons.Mail, contentDescription = "Email", tint = Color(0xFFB389F9), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Email", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
                    }
                }

                // Portfolio
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onWebsiteClick),
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1F1D27),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.1f)),
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(ZarcIcons.Globe, contentDescription = "Portfolio", tint = Color(0xFFB389F9), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Portfolio", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
                    }
                }

                // GitHub
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onGithubClick),
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1F1D27),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.1f)),
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(ZarcIcons.Code, contentDescription = "GitHub", tint = Color(0xFFB389F9), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("GitHub", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
                    }
                }
            }
        }
    }
}

/** Comprehensive guide explaining how to stealthily access and unlock Private Vault. */
@Composable
fun PrivateVaultGuideDialog(onDismiss: () -> Unit) {
    val now = java.util.Calendar.getInstance()
    val min = now.get(java.util.Calendar.MINUTE)
    val h24 = now.get(java.util.Calendar.HOUR_OF_DAY)
    val mm = "%02d".format(min)
    val h24Rev = "%02d".format(h24).reversed()
    val currentPin = "$mm$h24Rev"

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = ZarcIcons.Shield,
                contentDescription = null,
                tint = Color(0xFFB389F9),
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = "Private Vault Access Guide",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        text = {
            val scrollState = rememberScrollState()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "Private Vault is completely concealed to ensure Plausible Deniability. It leaves no trace on your screen until deliberately activated.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    // Step 1: The Secret Entrance Gesture
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("1", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Secret Header Long-Press",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "On the main gallery screen, long-press directly on the title header text — whether it currently says \"Photos\", \"Videos\", or \"All\". The app will give a subtle haptic vibration and trigger the biometric prompt.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Step 2: Biometric Master Key
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("2", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Biometric Vault Authentication",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Authenticate using your fingerprint or device screen lock. Hardware-backed Android KeyStore unwraps the independent 256-bit Private Master Key to unlock your private media.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Step 3: Stealth Lock (Main App Only)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("3", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Main App Stealth Lock",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Notice: Stealth Lock is designed for the MAIN app upon launch, not for the Private Vault. When enabled, the main app asks for the dynamic time PIN formula: Minute (MM) + Reversed 24-Hour (HH).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            ) {
                                Text(
                                    text = "Right now (%02d:%02d) -> App PIN: %s".format(h24, min, currentPin),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    // Step 4: Plausible Deniability
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("4", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Instant Relock & Key Purge",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Whenever you leave or minimize Zarc, Private Vault keys are immediately wiped from memory. The private tab automatically hides and locks instantly.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Matching right edge scrollbar. The scroll position changes
                // on every frame, so the fraction is derived instead of read
                // directly in composition.
                val scrollbarFraction by remember {
                    derivedStateOf {
                        if (scrollState.maxValue <= 0) null
                        else (scrollState.value.toFloat() / scrollState.maxValue.toFloat())
                            .coerceIn(0f, 1f)
                    }
                }
                if (scrollbarFraction != null) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .padding(vertical = 4.dp),
                    ) {
                        val trackHeight = maxHeight
                        val thumbHeight = 36.dp
                        val usableHeight = (trackHeight - thumbHeight).coerceAtLeast(0.dp)
                        val thumbOffset = usableHeight * (scrollbarFraction ?: 0f)

                        Box(
                            modifier = Modifier
                                .offset(y = thumbOffset)
                                .width(4.dp)
                                .height(thumbHeight)
                                .clip(CircleShape)
                                .background(Color(0xFFB389F9).copy(alpha = 0.75f)),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("Got it")
            }
        },
    )
}

/**
 * The settings: the security status, the recovery, the rotation and the
 * developer tools.
 */
@Composable
fun SettingsScreen(
    state: GalleryUiState,
    viewModel: GalleryViewModel,
    onCreateBackup: (CharArray) -> Unit = {},
    onPickBackupToRestore: () -> Unit = {},
) {
    var showStealthGuide by remember { mutableStateOf(false) }
    var showPrivateVaultGuide by remember { mutableStateOf(false) }
    var showKeyRotationDialog by remember { mutableStateOf(false) }
    var showEmptyBinDialog by remember { mutableStateOf(false) }
    var showBackupPassphrase by remember { mutableStateOf(false) }
    val context = LocalContext.current
    // The version comes from the build, so it can never drift from the APK
    // again; the debug suffix is not interesting for the user.
    val displayedVersion = remember {
        BuildConfig.VERSION_NAME.substringBefore("-debug")
    }

    if (showPrivateVaultGuide) {
        PrivateVaultGuideDialog(onDismiss = { showPrivateVaultGuide = false })
    }

    if (showStealthGuide) {
        StealthGuideDialog(onDismiss = { showStealthGuide = false })
    }

    // The backup passphrase, typed before the destination is chosen.
    if (showBackupPassphrase) {
        PassphraseDialog(
            title = "Encrypt this backup",
            message = "Choose a passphrase you can remember: it is the only thing that " +
                "can open this backup again. Zarc stores no copy of it.",
            confirmLabel = "Choose where to save",
            confirmPassphrase = true,
            onDismiss = { showBackupPassphrase = false },
            onConfirm = { passphrase ->
                showBackupPassphrase = false
                onCreateBackup(passphrase)
            },
        )
    }

    // The passphrase of the backup document the user picked.
    state.restoreSourceUri?.let { source ->
        PassphraseDialog(
            title = "Open this backup",
            message = "Enter the passphrase this backup was created with. " +
                "Nothing changes until you confirm the restore.",
            confirmLabel = "Open the backup",
            onDismiss = viewModel::clearRestoreSource,
            onConfirm = { passphrase ->
                viewModel.inspectRestore(source, passphrase)
            },
        )
    }

    // The confirmation of the replacement, once the backup has proven itself.
    state.pendingRestoreSummary?.let { summary ->
        val scope = if (summary.hasPrivate) {
            "${summary.publicItems} items and ${summary.privateItems} private items"
        } else {
            "${summary.publicItems} items"
        }
        AlertDialog(
            onDismissRequest = viewModel::cancelRestore,
            icon = {
                Icon(
                    imageVector = ZarcIcons.Restore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = { Text("Replace the vault with this backup?") },
            text = {
                Column {
                    Text(
                        text = "The backup holds $scope, created " +
                            "${viewModel.repository.formatDate(summary.createdAt)}.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (state.hasVaultData) {
                            "Everything in the vault right now is erased and replaced by the " +
                                "backup. This cannot be undone."
                        } else {
                            "The empty vault on this device is filled with the backup. " +
                                "This cannot be undone."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (summary.hasPrivate) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "The private area asks for your fingerprint once more, " +
                                "to be re-wrapped for this device.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = viewModel::confirmRestore,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text("Erase and restore")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelRestore) { Text("Keep my vault") }
            },
        )
    }

    if (showKeyRotationDialog) {
        AlertDialog(
            onDismissRequest = { showKeyRotationDialog = false },
            icon = { Icon(ZarcIcons.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Rotate Master Key") },
            text = {
                Text("Generate a new cryptographic master key and re-encrypt the vault envelope. Your media will remain intact.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.rotateVaultMasterKey()
                        showKeyRotationDialog = false
                    },
                ) {
                    Text("Rotate Key")
                }
            },
            dismissButton = {
                TextButton(onClick = { showKeyRotationDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showEmptyBinDialog) {
        AlertDialog(
            onDismissRequest = { showEmptyBinDialog = false },
            icon = { Icon(ZarcIcons.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Empty Recycle Bin?") },
            text = {
                Text("All ${state.binnedItems.size} items in the Recycle Bin will be permanently deleted. This action cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.emptyBin()
                        showEmptyBinDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text("Empty Bin")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyBinDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Hero Header Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AppIconImage(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(18.dp)),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Zarc Vault",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Zero-Knowledge Hardware-Backed Encrypted Gallery",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ) {
                            Text(
                                text = "100% Offline",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ) {
                            Text(
                                text = "XChaCha20-Poly1305",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }

        // App Security & Lock
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = ZarcIcons.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Security & App Lock",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.height(12.dp))

                    SettingsToggle(
                        title = "Biometric app lock",
                        subtitle = "Require fingerprint, face, or screen lock credentials to open Zarc",
                        checked = state.appLockEnabled,
                        onCheckedChange = viewModel::setAppLockEnabled,
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )

                    SettingsToggle(
                        title = "Stealth Dynamic PIN lock",
                        subtitle = "Require 4-digit PIN based on current time (Minute + Reversed Hour)",
                        checked = state.stealthLockEnabled,
                        onCheckedChange = viewModel::setStealthLockEnabled,
                    )

                    Spacer(Modifier.height(4.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showStealthGuide = true }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = ZarcIcons.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "How Stealth Dynamic PIN works",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        // Private Vault Access Guide Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(ZarcPalette.privateArea.copy(alpha = 0.16f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = ZarcIcons.Shield,
                                contentDescription = null,
                                tint = ZarcPalette.privateArea,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Private Vault Access Guide",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Secret gesture & dynamic security key",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = "Private Vault is completely concealed for Plausible Deniability. Learn how to trigger the hidden entrance gesture and decrypt the hardware partition.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Spacer(Modifier.height(14.dp))

                    Button(
                        onClick = {
                            ZarcHaptics.click(context)
                            showPrivateVaultGuide = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.primary,
                        ),
                    ) {
                        Icon(imageVector = ZarcIcons.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "View Secret Access Guide",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }

        // Vault Storage & Management
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = ZarcIcons.Roll,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Storage & Vault",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Total Encrypted Media", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "${state.roll.size} items (${state.index.albums.size} albums)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Recycle Bin", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "${state.binnedItems.size} items pending 30-day deletion",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (state.binnedItems.isNotEmpty()) {
                            TextButton(onClick = { showEmptyBinDialog = true }) {
                                Text("Empty", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showKeyRotationDialog = true }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Rotate Master Key", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Re-encrypt vault key envelope with a new master key",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Zarc .zrc containers — media only Zarc can read, anywhere on the phone
        // Encrypted Backup & Restore — the answer to an uninstall
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = ZarcIcons.Backup,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Encrypted Backup & Restore",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "A copy of the vault that survives outside this app",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // The flaw this feature closes: the sandbox, and with it
                    // the whole vault, is deleted with the app.
                    if (state.hasVaultData && state.lastBackupAt == null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = ZarcIcons.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "No backup yet",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Uninstalling Zarc - or clearing its app data - " +
                                        "permanently deletes every item in this vault. " +
                                        "Create an encrypted backup now and keep it somewhere " +
                                        "you trust.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Backup status", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = state.lastBackupAt?.let {
                                    "Last backup: ${viewModel.repository.formatDate(it)}"
                                } ?: "No encrypted backup has been created",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (state.lastBackupAt == null) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )

                    Button(
                        onClick = { showBackupPassphrase = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(imageVector = ZarcIcons.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Create encrypted backup",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = {
                            ZarcHaptics.click(context)
                            onPickBackupToRestore()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(imageVector = ZarcIcons.RestoreBackup, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Restore from a backup",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = "The backup file is fully encrypted with your passphrase " +
                            "(Argon2id + XChaCha20-Poly1305) and is written wherever you " +
                            "choose through the system file picker. The private area is " +
                            "included only while it is unlocked.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )

                    // The boundary of what any app can promise about its own
                    // removal. Uninstall blocking needs Device Owner
                    // provisioning; blocking a data wipe is not possible at all.
                    Text(
                        text = "If the app itself is removed",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Spacer(Modifier.height(8.dp))

                    if (state.uninstallProtectionAvailable) {
                        SettingsToggle(
                            title = "Block uninstall of Zarc",
                            subtitle = "This device is provisioned for Zarc (device owner), " +
                                "so Android allows the uninstall to be blocked",
                            checked = state.uninstallProtectionEnabled,
                            onCheckedChange = viewModel::setUninstallProtectionEnabled,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "This blocks the uninstall only. No app - including a " +
                                "device owner - can block \"clear app data\" or a factory " +
                                "reset, which is exactly why the encrypted backup above " +
                                "is the real protection.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(
                                    text = "Uninstall protection is not available on this device",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Android only lets an enterprise-provisioned " +
                                        "device owner block an app's uninstallation, and no " +
                                        "app at all can block \"clear app data\" or a " +
                                        "factory reset. Your media survives those through " +
                                        "one thing only: an encrypted backup kept outside " +
                                        "the app. Create one and keep it somewhere safe.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Ultra-premium Luxury Developer Credit Pill
        item {
            LuxuryCreditPill(
                onEmailClick = {
                    ZarcHaptics.click(context)
                    runCatching {
                        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:meetzarc@gmail.com"))
                        context.startActivity(intent)
                    }
                },
                onWebsiteClick = {
                    ZarcHaptics.click(context)
                    runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://meetmistry.vercel.app"))
                        context.startActivity(intent)
                    }
                },
                onGithubClick = {
                    ZarcHaptics.click(context)
                    runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/MZarc"))
                        context.startActivity(intent)
                    }
                },
            )
        }

        // Privacy Guarantee Footer
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Zarc keeps all media encrypted on this device with zero network traffic. Your privacy is absolute.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Zarc v$displayedVersion",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                )
            }
        }
    }
}

/** One toggle switch settings row. */
@Composable
private fun SettingsToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        androidx.compose.material3.Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
