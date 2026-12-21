package com.zarc.vault.ui


import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick as semanticsOnClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zarc.vault.core.VaultRepository
import org.json.JSONObject
import com.zarc.vault.core.ZarcNative
import com.zarc.vault.core.ALBUM_FAVOURITES
import com.zarc.vault.core.ALBUM_RECENTS
import com.zarc.vault.core.ZrcRepository
import com.zarc.vault.ui.theme.ZarcPalette
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import kotlin.math.roundToInt
import kotlin.math.min
import kotlinx.coroutines.withTimeoutOrNull

/** How the container list is ordered. */
internal enum class ZrcSort(val title: String) {
    NEWEST("Newest first"),
    OLDEST("Oldest first"),
    NAME("Name"),
    SIZE("Largest first"),
}

/** How the container list is filtered. */
private enum class ZrcFilter(val title: String) {
    ALL("All"),
    IMAGES("Images"),
    VIDEOS("Videos"),
}

/** Which surface the explorer is showing: all containers, or one album's. */
private enum class ZrcExplorerTab {
    ROLL, ALBUMS,
}

/** How many containers the grid materialises at once; loadMore grows it. */
private const val PAGE_SIZE = 200

/** The distance the floating nav bar keeps from the bottom edge. */
private val FloatingBarGap = 12.dp

/**
 * The `.zrc` file manager.
 *
 * Every picture or video is its own `.zrc` file, created directly inside the
 * granted folder, and the folder is only read on entry and when the user asks
 * for it: the scan lives in the top bar and the overflow menu, not in a
 * background loop. The surface is the vault gallery's own - the title bar with
 * its back button and overflow menu, the date-header grid, the fast scrollbar,
 * the swipe-to-select, the viewer and the split view.
 */
@Composable
fun ZrcExplorerScreen(
    viewModel: GalleryViewModel,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val zrc = remember { ZrcRepository(context) }
    val vault = remember { VaultRepository(context) }

    var busy by remember { mutableStateOf<String?>(null) }
    var entries by remember { mutableStateOf<List<ZrcRepository.Entry>>(emptyList()) }
    var metas by remember { mutableStateOf<Map<String, ZrcRepository.Meta>>(emptyMap()) }
    var thumbs by remember { mutableStateOf<Map<String, ImageBitmap>>(emptyMap()) }
    var sortBy by remember { mutableStateOf(ZrcSort.NEWEST) }
    var filterBy by remember { mutableStateOf(ZrcFilter.ALL) }
    var columns by remember { mutableIntStateOf(4) }
    var selection by remember { mutableStateOf<Set<String>>(emptySet()) }
    var viewerIndex by remember { mutableStateOf<Int?>(null) }
    var splitView by remember { mutableStateOf(false) }
    var changedTick by remember { mutableIntStateOf(0) }
    var pageLimit by remember { mutableIntStateOf(PAGE_SIZE) }
    var overflowOpen by remember { mutableStateOf(false) }
    var sortFilterOpen by remember { mutableStateOf(false) }
    var deleteConfirmCount by remember { mutableIntStateOf(0) }
    var newAlbumDialog by remember { mutableStateOf(false) }
    var selectionMoreOpen by remember { mutableStateOf(false) }
    var moveSelectionDialog by remember { mutableStateOf(false) }

    // ------------------------------------------------------------------ albums
    val folderUri: Uri? = state.zrcFolderUri?.let(Uri::parse)
    val folder = remember(folderUri) { folderUri?.let { DocumentFile.fromTreeUri(context, it) } }

    var tab by remember { mutableStateOf(ZrcExplorerTab.ROLL) }
    var albums by remember { mutableStateOf<List<ZrcRepository.ZrcAlbum>>(emptyList()) }
    var selectedAlbumId by remember { mutableStateOf<String?>(null) }
    var favouriteUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var albumActionAlbum by remember { mutableStateOf<ZrcRepository.ZrcAlbum?>(null) }
    var albumEditOpen by remember { mutableStateOf(false) }
    var albumRenameTarget by remember { mutableStateOf<ZrcRepository.ZrcAlbum?>(null) }
    var albumChooseCover by remember { mutableStateOf<ZrcRepository.ZrcAlbum?>(null) }
    var albumDeleteConfirm by remember { mutableStateOf<ZrcRepository.ZrcAlbum?>(null) }

    /** Captures the delegated state into a plain val so smart-cast works. */
    val currentAlbumId = selectedAlbumId
    val albumOpen = currentAlbumId != null
    val openAlbum = when (currentAlbumId) {
        ALBUM_RECENTS ->
            ZrcRepository.ZrcAlbum(id = ALBUM_RECENTS, name = "Recents")
        ALBUM_FAVOURITES ->
            ZrcRepository.ZrcAlbum(id = ALBUM_FAVOURITES, name = "Favourites")
        else -> albums.firstOrNull { it.id == currentAlbumId }
    }

    /** Containers shown in the grid: all of them, or one album's members. */
    val displayEntries = remember(entries, pageLimit, currentAlbumId) {
        val list = if (currentAlbumId != null) {
            folder?.let { zrc.albumMembers(it, currentAlbumId) } ?: entries
        } else {
            entries
        }
        list.take(pageLimit)
    }

    // The container key is 32 bytes exactly: the blob seal takes a key of that
    // size, and the secret is hashed to it once per run.
    val key = remember { vault.sharedContainerKey() }
    val pickRequest = remember {
        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
    }

    val hubErrorHandler = remember {
        kotlinx.coroutines.CoroutineExceptionHandler { _, error ->
            scope.launch {
                busy = null
                Toast.makeText(
                    context,
                    error.message ?: "the action failed",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    // ------------------------------------------------------------------ actions

    /** Read the grant, the metadata and the thumbnails of every `.zrc`. */
    fun rescan(initial: Boolean = false) {
        val granted = folder ?: return
        scope.launch(hubErrorHandler) {
            if (initial) busy = "Scanning for .zrc files..."
            val listed = withContext(Dispatchers.IO) { zrc.list(granted) }
            val known = metas
            val unchanged = ZrcExplorerLogic.unchanged(
                listed.map {
                    ZrcExplorerLogic.Item(it.uri.toString(), it.name, it.sizeBytes, it.lastModified)
                },
                known.mapValues { (_, meta) -> meta.sizeBytes },
            )
            if (unchanged && !initial) {
                busy = null
                return@launch
            }
            val read = withContext(Dispatchers.IO) {
                listed.associate { entry ->
                    val id = entry.uri.toString()
                    id to (
                        known[id] ?: zrc.readMeta(entry, key)
                            ?: ZrcRepository.Meta(entry.name, "", entry.sizeBytes, entry.lastModified)
                        )
                }
            }
            entries = listed
            metas = read
            selection = selection.filterTo(mutableSetOf()) { id ->
                listed.any { it.uri.toString() == id }
            }
            busy = null
        }
    }

    /** Materialise the next page of containers in the grid. */
    fun loadMore() {
        pageLimit = (pageLimit + PAGE_SIZE).coerceAtMost(entries.size)
    }

    /** Whether there are containers beyond the current page. */
    val hasMore: Boolean = entries.size > pageLimit

    /** One `.zrc` file per picked item, written straight into the folder. */
    fun createItems(uris: List<Uri>) {
        val granted = folder
        val treeUri = folderUri
        if (granted == null || treeUri == null) {
            Toast.makeText(context, "Grant a folder first", Toast.LENGTH_LONG).show()
            return
        }
        scope.launch(hubErrorHandler) {
            try {
                busy = "Encrypting ${uris.size} item(s)..."
                // A total deadline on the batch: a storage provider that stops
                // answering must produce an error, never an endless spinner.
                val names = withTimeoutOrNull(CONVERSION_TIMEOUT_MS) {
                    withContext(Dispatchers.IO) {
                        zrc.convert(uris, granted, treeUri, key) { busy = it }
                    }
                }
                busy = null
                if (names == null) {
                    Toast.makeText(
                        context,
                        "the encryption did not finish; the storage or the picker stopped " +
                            "responding",
                        Toast.LENGTH_LONG,
                    ).show()
                    return@launch
                }
                Toast.makeText(
                    context,
                    if (names.size == 1) "Encrypted into ${names.first()}"
                    else "${names.size} files encrypted into the folder",
                    Toast.LENGTH_LONG,
                ).show()
                changedTick++
            } catch (error: Throwable) {
                busy = null
                Toast.makeText(
                    context,
                    error.message ?: "the encryption failed",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    /** Write the decrypted media of the selection next to the containers. */
    fun exportSelection(ids: Set<String>) {
        val granted = folder ?: return
        val chosen = entries.filter { it.uri.toString() in ids }
        scope.launch(hubErrorHandler) {
            busy = "Exporting ${chosen.size} file(s)..."
            var written = 0
            chosen.forEach { entry ->
                val meta = metas[entry.uri.toString()]
                val out = withContext(Dispatchers.IO) {
                    granted.createFile(
                        meta?.mime?.takeIf { it.isNotBlank() } ?: "application/octet-stream",
                        meta?.displayName ?: entry.name,
                    )
                }
                if (out != null && zrc.export(entry, out, key)) written++
            }
            selection = emptySet()
            busy = null
            Toast.makeText(context, "$written file(s) exported", Toast.LENGTH_LONG).show()
        }
    }

    /** Remove the selection from the folder. */
    fun deleteSelection(ids: Set<String>) {
        val granted = folder ?: return
        scope.launch(hubErrorHandler) {
            var removed = 0
            entries.filter { it.uri.toString() in ids }.forEach { entry ->
                if (withContext(Dispatchers.IO) { zrc.delete(entry) }) {
                    removed++
                    withContext(Dispatchers.IO) { zrc.dropFromAlbums(granted, entry.uri.toString()) }
                }
            }
            selection = emptySet()
            Toast.makeText(context, "$removed file(s) deleted", Toast.LENGTH_LONG).show()
            changedTick++
        }
    }

    /** Toggle favorite state of one or more containers. */
    fun toggleFavorite(ids: Set<String>) {
        val granted = folder ?: return
        scope.launch(hubErrorHandler) {
            ids.forEach { id ->
                withContext(Dispatchers.IO) { zrc.toggleFavorite(granted, id) }
            }
            favouriteUris = ids.fold(favouriteUris) { acc, id ->
                if (id in acc) acc - id else acc + id
            }
            changedTick++
        }
    }

    /** The containers belonging to an album (system or user). */
    fun membersOf(album: ZrcRepository.ZrcAlbum): List<ZrcRepository.Entry> {
        return when (album.id) {
            ALBUM_RECENTS -> entries
            ALBUM_FAVOURITES ->
                entries.filter { it.uri.toString() in album.favoriteUris.toSet() }
            else ->
                entries.filter { it.uri.toString() in album.memberUris.toSet() }
        }
    }

    /** Open one container from anywhere on the phone, straight into the viewer. */
    fun openSingle(source: Uri) {
        scope.launch(hubErrorHandler) {
            busy = "Opening the container..."
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val cached = File(context.cacheDir, "zrc_single_${System.currentTimeMillis()}.zrc")
                    context.contentResolver.openInputStream(source)?.use { input ->
                        cached.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("the container could not be read")
                    val document = DocumentFile.fromSingleUri(context, source)
                    val entry = ZrcRepository.Entry(
                        uri = document?.uri ?: source,
                        name = document?.name ?: "container.zrc",
                        sizeBytes = cached.length(),
                        lastModified = System.currentTimeMillis(),
                        isContainerOfOldBuild = false,
                    )
                    val meta = zrc.readMeta(entry, key)
                    if (meta == null) {
                        cached.delete()
                        error("this is not a readable Zarc .zrc file")
                    }
                    entry to meta
                }
            }
            busy = null
            outcome.onSuccess { (entry, meta) ->
                entries = listOf(entry)
                metas = mapOf(entry.uri.toString() to meta)
                selection = emptySet()
                viewerIndex = 0
            }.onFailure { error ->
                Toast.makeText(context, error.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    // ----------------------------------------------------------------- launchers

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(8),
    ) { uris -> if (uris.isNotEmpty()) createItems(uris) }

    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri != null) {
            val grantedRead = runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }.isSuccess
            val grantedWrite = runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }.isSuccess
            if (!grantedRead) {
                viewModel.message("The folder could not be granted for reading")
                return@rememberLauncherForActivityResult
            }
            if (!grantedWrite) {
                viewModel.message("That folder is read-only; Zarc needs to create files in it")
                return@rememberLauncherForActivityResult
            }
            viewModel.setZrcFolder(treeUri)
            metas = emptyMap()
            thumbs = emptyMap()
            entries = emptyList()
        }
    }

    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(::openSingle) }

    // ------------------------------------------------------------------- effects

    // A folder granted by an earlier build may have read but not write
    // persisted, so the entry check asks the provider once instead of failing
    // on create.
    LaunchedEffect(folderUri) {
        val uri = folderUri ?: return@LaunchedEffect
        val writable = withContext(Dispatchers.IO) {
            runCatching { zrc.canWrite(uri) }.getOrDefault(true)
        }
        if (!writable) {
            Toast.makeText(
                context,
                "That folder was granted for reading only. Pick it again to allow Zarc " +
                    "to create files in it.",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    // The scan happens on entry and whenever the folder changes or the user
    // asks for it. There is deliberately no background polling.
    LaunchedEffect(folder, changedTick) { rescan(initial = true) }

    // Load the folder's albums whenever the grant changes or after a rescan.
    LaunchedEffect(folder, changedTick) {
        val loaded = withContext(Dispatchers.IO) { folder?.let { zrc.listAlbums(it) } ?: emptyList() }
        albums = loaded.filter { it.id != ALBUM_RECENTS && it.id != ALBUM_FAVOURITES }
        favouriteUris = loaded
            .firstOrNull { it.id == ALBUM_FAVOURITES }
            ?.favoriteUris?.toSet() ?: emptySet()
    }

    // A new folder or a fresh scan replaces the entry list: start paging over
    // it from the first page again.
    LaunchedEffect(entries) {
        pageLimit = PAGE_SIZE
    }

    val gridState = rememberLazyGridState()

    // ---------------------------------------------------------- derived + back
    // Only the current page of containers is materialised into grid rows; the
    // rest stay as plain entries until loadMore grows the page. This keeps the
    // grid composition, thumbnail decoding and selection state proportional to
    // what is on screen, not to the total folder size.
    val visibleEntries = remember(displayEntries) {
        displayEntries
    }
    val byId = remember(visibleEntries) { visibleEntries.associateBy { it.uri.toString() } }
    val items = remember(visibleEntries, filterBy) {
        visibleEntries
            .filter {
                when (filterBy) {
                    ZrcFilter.ALL -> true
                    ZrcFilter.IMAGES -> (metas[it.uri.toString()]?.mime ?: "").startsWith("image/")
                    ZrcFilter.VIDEOS -> (metas[it.uri.toString()]?.mime ?: "").startsWith("video/")
                }
            }
            .map {
                ZrcExplorerLogic.Item(it.uri.toString(), it.name, it.sizeBytes, it.lastModified)
            }
    }
    val sorted = remember(items, sortBy) {
        ZrcExplorerLogic.sort(items, sortBy)
            .map { byId.getValue(it.id) }
    }

    val rows = remember(items, sortBy, metas) {
        ZrcExplorerLogic.sections(items, sortBy)
            .flatMap { section ->
                listOf<ZrcRow>(ZrcRow.Header(section.label, section.items.map { it.id })) +
                    section.items.map { ZrcRow.File(byId.getValue(it.id), metas[it.id]) }
            }
    }

    // Thumbnails for the visible grid rows only; the media itself is decoded in
    // memory and never written to disk for a thumbnail. Row indices resolve
    // through `rows`, which includes date headers, so only File rows are read.
    LaunchedEffect(gridState, rows, columns, metas) {
        snapshotFlow {
            gridState.layoutInfo.visibleItemsInfo
                .mapNotNull { visible ->
                    (rows.getOrNull(visible.index) as? ZrcRow.File)?.entry?.uri?.toString()
                }
                .distinct()
        }
            .distinctUntilChanged()
            .collect { visibleIds ->
                visibleIds.forEach { id ->
                    if (thumbs.containsKey(id)) return@forEach
                    val entry = visibleEntries.firstOrNull { it.uri.toString() == id } ?: return@forEach
                    val meta = metas[id]
                    val bitmap = withContext(Dispatchers.IO) {
                        val bytes = zrc.readMedia(entry, key) ?: return@withContext null
                        val image = if (meta?.mime?.startsWith("video/") == true) {
                            videoFrameFromBytes(bytes, context.cacheDir)?.asImageBitmap()
                        } else {
                            decodeSampled(bytes)?.asImageBitmap()
                        }
                        bytes.fill(0)
                        image
                    }
                    if (bitmap != null) thumbs = thumbs + (id to bitmap)
                }
            }
    }

    // Auto-load the next page when the user scrolls near the bottom of the grid.
    LaunchedEffect(gridState, rows, hasMore) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .distinctUntilChanged()
            .collect { last ->
                if (hasMore && last >= rows.size - 8) {
                    loadMore()
                }
            }
    }

// ------------------------------------------------------------ swipe select
    // The vault gallery's own swipe-to-select, ported verbatim: a long press
    // arms the drag and selects the pressed cell, the finger then sweeps over
    // the grid and SETS every cell it crosses to the same state - a sweep that
    // starts on an unselected cell adds, one that starts on a selected cell
    // removes, so a sweep can never un-select what it merely crosses. The swept
    // cells are resolved through the grid's layout info rather than hit
    // testing, so a fast swipe that outruns the event stream still covers the
    // whole rectangle it covered, and the row/column range keeps a diagonal
    // sweep exact. A plain drag keeps scrolling the grid: the drag only
    // becomes a selector after the long press, exactly like the long press of
    // the tap.
    val currentEntries by rememberUpdatedState(rows)
    val currentSorted by rememberUpdatedState(sorted)
    val currentSelection by rememberUpdatedState(selection)
    val swipeHandled = remember { mutableSetOf<String>() }
    var swipeAnchorRow by remember { mutableIntStateOf(-1) }
    var swipeAnchorColumn by remember { mutableIntStateOf(-1) }
    var swipeAdditive by remember { mutableStateOf(true) }
    var lastSwipePosition by remember { mutableStateOf(Offset.Zero) }
    var swipeScrollDirection by remember { mutableIntStateOf(0) }
    // The fast scrollbar owns its own gesture. When it fires, any sweep in
    // flight is abandoned: two gestures acting on one grid is how an item used
    // to be dragged out of the selection while the user was only scrolling.
    var swipeCancelled by remember { mutableStateOf(false) }

    /** The grid cell under a pointer position, resolved through the layout. */
    fun sweptCellAt(position: Offset) = gridState.layoutInfo.visibleItemsInfo
        .firstOrNull { info ->
            position.x >= info.offset.x &&
                position.x <= info.offset.x + info.size.width &&
                position.y >= info.offset.y &&
                position.y <= info.offset.y + info.size.height
        }

    /** Set one cell to the sweep's state, each cell at most once per sweep. */
    fun applySweptCell(entry: ZrcRepository.Entry) {
        val id = entry.uri.toString()
        if (!swipeHandled.add(id)) return
        val selected = id in currentSelection
        if (swipeAdditive) {
            if (!selected) selection = selection + id
        } else if (selected) {
            selection = selection - id
        }
    }

    fun sweepFrom(position: Offset) {
        if (swipeCancelled) return
        val info = sweptCellAt(position) ?: return
        val rowsSwept = ZrcExplorerLogic.sweptRows(swipeAnchorRow, info.row)
        val columnsSwept = ZrcExplorerLogic.sweptColumns(swipeAnchorColumn, info.column)
        gridState.layoutInfo.visibleItemsInfo
            .filter { visible -> visible.row in rowsSwept && visible.column in columnsSwept }
            .forEach { visible ->
                (currentEntries.getOrNull(visible.index) as? ZrcRow.File)?.let {
                    applySweptCell(it.entry)
                }
            }
    }

    // Keep sweeping while the finger rests against an edge, so one long drag
    // can cross the whole roll without lifting.
    LaunchedEffect(swipeScrollDirection) {
        if (swipeScrollDirection == 0 || swipeCancelled) return@LaunchedEffect
        val edgeZone = EDGE_SCROLL_PX * 4f
        while (true) {
            val moved = when (swipeScrollDirection) {
                -1 -> gridState.scrollBy(-EDGE_SCROLL_PX)
                else -> gridState.scrollBy(EDGE_SCROLL_PX)
            }
            sweepFrom(lastSwipePosition)
            if (moved == 0f) break
            delay(16)
        }
    }
    BackHandler(enabled = selection.isNotEmpty() || viewerIndex != null || albumOpen) {
        when {
            viewerIndex != null -> viewerIndex = null
            selection.isNotEmpty() -> selection = emptySet()
            albumOpen -> selectedAlbumId = null
            else -> onClose()
        }
    }
    BackHandler(enabled = selection.isEmpty() && viewerIndex == null) {
        if (albumOpen) selectedAlbumId = null else onClose()
    }

    // The overflow sheet is a top-level sibling, never a child of the title
    // row: inside a Row its ColumnScope receiver is the wrong one and the
    // sheet's actions stop answering reliably.
    if (overflowOpen) {
        ZrcOverflowMenu(
            onDismiss = { overflowOpen = false },
            onOpenFile = {
                overflowOpen = false
                fileLauncher.launch(arrayOf("*/*"))
            },
            onPickFolder = {
                overflowOpen = false
                folderLauncher.launch(null)
            },
            onScan = {
                overflowOpen = false
                changedTick++
            },
            folderLabel = ZrcExplorerLogic.folderLabel(folderUri?.lastPathSegment),
            showNewAlbum = tab == ZrcExplorerTab.ALBUMS,
            onCreateAlbum = {
                overflowOpen = false
                newAlbumDialog = true
            },
        )
    }

    // Sort & filter sheet, ported from the vault gallery.
    if (sortFilterOpen) {
        ZrcSortFilterSheet(
            onDismiss = { sortFilterOpen = false },
            itemCount = sorted.size,
            sortBy = sortBy,
            filterBy = filterBy,
            onSort = { sortBy = it; sortFilterOpen = false },
            onFilter = { filterBy = it; sortFilterOpen = false },
        )
    }

    // Album actions sheet: rename, change cover, delete. Ported from the vault gallery.
    if (albumEditOpen) {
        albumActionAlbum?.let { album ->
            ZarcSheet(onDismiss = { albumEditOpen = false }) {
                SheetHeader(album.name, plural(membersOf(album).size, "item"))
                SheetAction(
                    icon = ZarcIcons.Edit,
                    title = "Rename album",
                    subtitle = "Change the name of this album",
                    onClick = {
                        albumEditOpen = false
                        albumRenameTarget = album
                    },
                )
                SheetAction(
                    icon = ZarcIcons.Albums,
                    title = "Change cover image",
                    subtitle = "Choose a container as album cover",
                    onClick = {
                        albumEditOpen = false
                        albumChooseCover = album
                    },
                )
                SheetAction(
                    icon = ZarcIcons.Delete,
                    title = "Delete album",
                    subtitle = "Containers inside stay in the folder",
                    destructive = true,
                    onClick = {
                        albumEditOpen = false
                        albumDeleteConfirm = album
                    },
                )
            }
        }
    }

    // ------------------------------------------------------------------ viewer
    viewerIndex?.let { index ->
        sorted.getOrNull(index)?.let { currentEntry ->
            ZrcMediaViewer(
                entries = sorted,
                startIndex = index,
                split = splitView,
                repository = zrc,
                key = key,
                metas = metas,
                albums = albums,
                onToggleSplit = { splitView = !splitView },
                // Split is a per-viewing mode: it never survives closing the viewer, so the
                // next container opens whole again.
                onClose = {
                    splitView = false
                    viewerIndex = null
                },
                onRescan = { changedTick++ },
                // Delete is confirmed inside the viewer (over the image), so the
                // confirmation never lands on the explorer screen after the
                // viewer closes. Deleting removes the viewed container and
                // closes the viewer since the item is gone.
                onDeleteConfirm = {
                    val granted = folder
                    val entryUri = currentEntry.uri.toString()
                    scope.launch(hubErrorHandler) {
                        val deleted = withContext(Dispatchers.IO) { zrc.delete(currentEntry) }
                        if (deleted) {
                            granted?.let { withContext(Dispatchers.IO) { zrc.dropFromAlbums(it, entryUri) } }
                            changedTick++
                            Toast.makeText(
                                context,
                                "file deleted",
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                        viewerIndex = null
                    }
                },
            )
            return@ZrcExplorerScreen
        }
    }

    // ------------------------------------------------------------- the manager
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            val selecting = selection.isNotEmpty()
            val allSelected = sorted.isNotEmpty() && selection.size >= sorted.size
            if (selecting) {
                // The vault gallery's selection bar, so the two surfaces read
                // the same way in both modes.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 8.dp, top = 4.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(
                                if (allSelected) MaterialTheme.colorScheme.primary
                                else Color.White.copy(alpha = 0.12f),
                            )
                            .border(
                                width = if (allSelected) 0.dp else 1.5.dp,
                                color = if (allSelected) Color.Transparent else Color.White.copy(alpha = 0.5f),
                                shape = CircleShape,
                            )
                            .clickable {
                                ZarcHaptics.click(context)
                                selection = if (allSelected) {
                                    emptySet()
                                } else {
                                    sorted.map { it.uri.toString() }.toSet()
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (allSelected) {
                            Icon(
                                imageVector = ZarcIcons.Check,
                                contentDescription = "Deselect all",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .background(
                                MaterialTheme.colorScheme.primary
                            )
                            .clip(RoundedCornerShape(20.dp))
                        ) {
                        Text(
                            text = "${selection.size} selected",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onPrimary,
                            maxLines = 1,
                        )
                    }
                    IconButton(onClick = { selection = emptySet() }) {
                        Icon(ZarcIcons.Close, contentDescription = "Clear selection")
                    }
                }
            } else {
                // The title bar: back, title, refresh scan and overflow menu.
                // When an album is open the back button leaves the album,
                // otherwise it closes the explorer.
                val backAction: () -> Unit = if (albumOpen) { { selectedAlbumId = null } } else { onClose }
                val titleText = if (albumOpen) openAlbum?.name ?: "Album" else "Zarc File Explorer"
                val countText = if (albumOpen) {
                    "${sorted.size} item(s)"
                } else {
                    "${sorted.size} file(s) - " + formatBytes(sorted.sumOf { it.sizeBytes })
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = backAction) {
                        Icon(
                            imageVector = ZarcIcons.Back,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                        Text(
                            text = countText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    // The refresh button sits in the top bar, next to the menu,
                    // so a scan is one tap instead of a menu detour.
                    IconButton(onClick = { changedTick++ }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Scan for new files",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(onClick = { overflowOpen = true }) {
                        Icon(
                            imageVector = ZarcIcons.MoreVert,
                            contentDescription = "More options",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                // The granted folder is always visible, right under the title.
                if (folderUri != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { folderLauncher.launch(null) }
                            .padding(start = 20.dp, end = 16.dp, top = 2.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = folderUri.lastPathSegment
                                ?.substringAfterLast('/')
                                ?.takeIf { it.isNotBlank() }
                                ?: "Granted folder",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "tap to change",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Text(
                        text = "No folder granted yet - open the menu to pick one",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 20.dp, end = 16.dp, bottom = 8.dp),
                    )
                }
            }

            AnimatedContent(
                targetState = if (tab == ZrcExplorerTab.ALBUMS && selectedAlbumId == null) "albums" else "roll",
                transitionSpec = {
                    (fadeIn(tween(200)) + slideInVertically(tween(200)) { it / 4 })
                        .togetherWith(fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 4 })
                },
                label = "content_transition",
            ) { contentType: String ->
                if (contentType == "albums") {
                    // The album list: system albums (Recents, Favourites) first,
                    // then the user's albums.
                    val systemAlbums = listOf(
                        ZrcRepository.ZrcAlbum(
                            id = ALBUM_RECENTS,
                            name = "Recents",
                            coverUri = null,
                            memberUris = entries.map { it.uri.toString() },
                            favoriteUris = emptyList(),
                        ),
                        ZrcRepository.ZrcAlbum(
                            id = ALBUM_FAVOURITES,
                            name = "Favourites",
                            coverUri = null,
                            memberUris = emptyList(),
                            favoriteUris = entries
                                .filter { it.uri.toString() in favouriteUris }
                                .map { it.uri.toString() },
                        ),
                    )
                    val allAlbums = systemAlbums + albums
                    if (allAlbums.isEmpty() && busy == null) {
                        EmptyState(
                            title = "No albums yet",
                            subtitle = "Group your .zrc containers into albums.",
                            icon = ZarcIcons.Albums,
                        )
                    } else {
                        val context = LocalContext.current
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, FileExplorerBarRoom),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(allAlbums, key = { it.id }) { album ->
                                val members = if (album.id == ALBUM_RECENTS) {
                                    entries
                                } else if (album.id == ALBUM_FAVOURITES) {
                                    entries.filter { it.uri.toString() in album.favoriteUris.toSet() }
                                } else {
                                    entries.filter {
                                        it.uri.toString() in album.memberUris.toSet()
                                    }
                                }
                                val coverUri = album.coverUri ?: members.firstOrNull()?.uri?.toString()
                                val coverThumb = coverUri?.let { thumbs[it] }
                                ZrcAlbumCard(
                                    album = album,
                                    count = members.size,
                                    coverThumb = coverThumb,
                                    onClick = { selectedAlbumId = album.id },
                                    onLongClick = if (album.id == ALBUM_RECENTS ||
                                        album.id == ALBUM_FAVOURITES) null else ({ albumActionAlbum = album }),
                                )
                            }
                        }
                    }
                } else {
                    if (sorted.isEmpty() && busy == null) {
                if (folderUri == null) {
                    EmptyState(
                        title = "No folder granted yet",
                        subtitle = "Pick one folder and Zarc watches it for .zrc files. " +
                            "Everything you create here goes straight into it.",
                        icon = ZarcIcons.Backup,
                    )
                } else {
                    EmptyState(
                        title = "No .zrc files yet",
                        subtitle = "Create some with the button below - one file per " +
                            "picture or video, named zarc_ddmmyyyyhhmmss.zrc.",
                        icon = ZarcIcons.Backup,
                    )
                }
            } else {
                var pinch by remember { mutableFloatStateOf(1f) }
                val transform = rememberTransformableState { zoom, _, _ ->
                    val next = pinch * zoom
                    when {
                        next >= 1.3f -> {
                            columns = (columns + 1).coerceAtMost(6)
                            pinch = 1f
                        }
                        next <= 0.77f -> {
                            columns = (columns - 1).coerceAtLeast(2)
                            pinch = 1f
                        }
                        else -> pinch = next
                    }
                }
                var isDraggingBar by remember { mutableStateOf(false) }
                var dragProgress by remember { mutableFloatStateOf(0f) }
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .transformable(transform),
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        state = gridState,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                val scrollBarStripPx = ScrollBarStrip.toPx()
                                val touchSlop = viewConfiguration.touchSlop
                                val longPressTimeout = viewConfiguration.longPressTimeoutMillis
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val start = down.position
                                    // The scrollbar strip belongs to the
                                    // scrollbar: taps and long presses there
                                    // must not arm the selector.
                                    if (start.x >= size.width - scrollBarStripPx) {
                                        return@awaitEachGesture
                                    }
                                    var upPosition = start
                                    var upConsumed = false
                                    // Wait for either a long press or an
                                    // ordinary tap. Movement, consumption, a
                                    // second pointer or lift cancels the wait,
                                    // leaving scrolling and pinch untouched.
                                    val outcome = withTimeoutOrNull(longPressTimeout) {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change =
                                                event.changes.firstOrNull { it.id == down.id }
                                            if (change == null || !change.pressed) {
                                                upPosition = change?.position ?: start
                                                upConsumed = change?.isConsumed == true
                                                return@withTimeoutOrNull 1
                                            }
                                            if (event.changes.count { it.pressed } > 1) {
                                                return@withTimeoutOrNull 2
                                            }
                                            if (change.isConsumed) return@withTimeoutOrNull 2
                                            if ((change.position - start).getDistance() > touchSlop) {
                                                return@withTimeoutOrNull 2
                                            }
                                        }
                                        @Suppress("UNREACHABLE_CODE")
                                        0
                                    }
                                    if (outcome == null) {
                                        if (swipeCancelled) return@awaitEachGesture
                                        val info = sweptCellAt(start)
                                            ?: return@awaitEachGesture
                                        val entry = currentEntries.getOrNull(info.index)
                                            as? ZrcRow.File
                                            ?: return@awaitEachGesture
                                        swipeHandled.clear()
                                        swipeAnchorRow = info.row
                                        swipeAnchorColumn = info.column
                                        // The pressed cell decides the direction
                                        // of the whole sweep: pressing an
                                        // unselected cell adds, a selected one
                                        // removes.
                                        swipeAdditive =
                                            entry.entry.uri.toString() !in currentSelection
                                        lastSwipePosition = start
                                        ZarcHaptics.longPress(context)
                                        applySweptCell(entry.entry)
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change =
                                                event.changes.firstOrNull { it.id == down.id }
                                            if (change == null || !change.pressed) {
                                                if (change != null) change.consume()
                                                break
                                            }
                                            if (event.changes.count { it.pressed } > 1) break
                                            lastSwipePosition = change.position
                                            sweepFrom(change.position)
                                            val edgeZone = EDGE_SCROLL_PX * 4f
                                            swipeScrollDirection = when {
                                                change.position.y < edgeZone &&
                                                    gridState.canScrollBackward -> -1
                                                change.position.y > size.height - edgeZone &&
                                                    gridState.canScrollForward -> 1
                                                else -> 0
                                            }
                                            change.consume()
                                        }
                                        swipeHandled.clear()
                                        swipeScrollDirection = 0
                                        // The strip is cleared only when the
                                        // whole gesture ends, so the scrollbar
                                        // can take over mid-swipe.
                                        swipeCancelled = false
                                    } else if (outcome == 1 && !upConsumed) {
                                        val downInfo = sweptCellAt(start)
                                        val upInfo = sweptCellAt(upPosition)
                                        if (downInfo != null && upInfo?.index == downInfo.index) {
                                            val entry = (currentEntries.getOrNull(downInfo.index)
                                                as? ZrcRow.File)?.entry
                                            if (entry != null) {
                                                val id = entry.uri.toString()
                                                if (currentSelection.isEmpty()) {
                                                    val at = currentSorted.indexOfFirst {
                                                        it.uri.toString() == id
                                                    }
                                                    viewerIndex = if (at >= 0) at else null
                                                } else {
                                                    ZarcHaptics.click(context)
                                                    selection = ZrcExplorerLogic.toggle(
                                                        currentSelection,
                                                        id,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                        contentPadding = PaddingValues(
                            start = 2.dp,
                            end = 2.dp,
                            top = 2.dp,
                            // The action bar and the navigation bar both breathe
                            // above the last row.
                            bottom = FileExplorerBarRoom,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        items(
                            items = rows,
                            key = { row ->
                                when (row) {
                                    is ZrcRow.Header -> "h_${row.label}"
                                    is ZrcRow.File -> row.entry.uri.toString()
                                }
                            },
                            span = { row ->
                                when (row) {
                                    is ZrcRow.Header -> GridItemSpan(maxLineSpan)
                                    is ZrcRow.File -> GridItemSpan(1)
                                }
                            },
                        ) { row ->
                            when (row) {
                                is ZrcRow.Header -> {
                                    val allDateSelected = row.itemIds.isNotEmpty() && row.itemIds.all { it in selection }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, top = 16.dp, bottom = 6.dp, end = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = row.label,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (selection.isNotEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (allDateSelected) MaterialTheme.colorScheme.primary
                                                        else Color.White.copy(alpha = 0.12f),
                                                    )
                                                    .border(
                                                        width = if (allDateSelected) 0.dp else 1.5.dp,
                                                        color = if (allDateSelected) Color.Transparent else Color.White.copy(alpha = 0.5f),
                                                        shape = CircleShape,
                                                    )
                                                    .clickable {
                                                        ZarcHaptics.click(context)
                                                        if (allDateSelected) {
                                                            selection = selection - row.itemIds.toSet()
                                                        } else {
                                                            selection = selection + row.itemIds.toSet()
                                                        }
                                                    },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (allDateSelected) {
                                                    Icon(
                                                        imageVector = ZarcIcons.Check,
                                                        contentDescription = "Deselect date group",
                                                        tint = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.size(15.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                is ZrcRow.File -> {
                                    val entry = row.entry
                                    val id = entry.uri.toString()
                                    val selected = id in selection
                                    Box(
                                        modifier = Modifier
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .semantics {
                                                semanticsOnClick(
                                                    label = if (selection.isEmpty()) {
                                                        "Open"
                                                    } else {
                                                        "Toggle selection"
                                                    },
                                                ) {
                                                    val id = entry.uri.toString()
                                                    if (selection.isEmpty()) {
                                                        val at = sorted.indexOfFirst {
                                                            it.uri.toString() == id
                                                        }
                                                        viewerIndex = if (at >= 0) at else null
                                                    } else {
                                                        ZarcHaptics.click(context)
                                                        selection = ZrcExplorerLogic.toggle(
                                                            selection,
                                                            id,
                                                        )
                                                    }
                                                    true
                                                }
                                            },
                                    ) {
                                        val thumb = thumbs[id]
                                        if (thumb != null) {
                                            Image(
                                                bitmap = thumb,
                                                contentDescription = row.meta?.displayName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(MaterialTheme.colorScheme.surfaceContainer),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = "ZRC",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .fillMaxWidth()
                                                .background(Color(0x99000000))
                                                .padding(horizontal = 6.dp, vertical = 3.dp),
                                        ) {
                                            Text(
                                                text = row.meta?.displayName ?: entry.name,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                maxLines = 1,
                                            )
                                        }
                                        if (row.meta?.mime?.startsWith("video/") == true) {
                                            Row(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(5.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color.Black.copy(alpha = 0.55f))
                                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(
                                                    imageVector = ZarcIcons.Play,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(11.dp),
                                                )
                                            }
                                        }
                                        if (selected) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        MaterialTheme.colorScheme.primary.copy(
                                                            alpha = 0.35f,
                                                        ),
                                                    ),
                                                contentAlignment = Alignment.TopEnd,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .padding(5.dp)
                                                        .size(20.dp)
                                                        .background(
                                                            MaterialTheme.colorScheme.primary,
                                                            CircleShape,
                                                        ),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = ZarcIcons.Check,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // The fast scrollbar and its date pill, like the vault's.
                    if (rows.size > 15) {
                        val totalItems = rows.size
                        val topInset = 8.dp
                        val bottomInset = FileExplorerBarRoom + 8.dp
                        val thumbHeightDp = 48.dp
                        // Map each grid row to its true logical row in the grid layout
                        val entryToRow = remember(rows, columns) {
                            val map = IntArray(rows.size)
                            var row = 0
                            var colInRow = 0
                            for (i in rows.indices) {
                                val entry = rows[i]
                                if (entry is ZrcRow.Header) {
                                    if (colInRow > 0) {
                                        row++
                                        colInRow = 0
                                    }
                                    map[i] = row
                                    row++
                                } else {
                                    map[i] = row
                                    colInRow++
                                    if (colInRow >= columns) {
                                        row++
                                        colInRow = 0
                                    }
                                }
                            }
                            map
                        }
                        val totalRows = remember(entryToRow) {
                            if (entryToRow.isEmpty()) 1 else (entryToRow.last() + 1).coerceAtLeast(1)
                        }

                        // High precision row-level scroll fraction calculation
                        val scrollFraction by remember(totalRows, entryToRow) {
                            derivedStateOf {
                                val visibleItems = gridState.layoutInfo.visibleItemsInfo
                                if (visibleItems.isEmpty()) return@derivedStateOf 0f
                                val firstVisibleItem = visibleItems.first()
                                val firstIndex = firstVisibleItem.index.coerceIn(0, rows.size - 1)
                                val itemRow = entryToRow.getOrElse(firstIndex) { 0 }
                                val rowHeight = firstVisibleItem.size.height.toFloat().coerceAtLeast(1f)
                                val subRowOffset = (-firstVisibleItem.offset.y.toFloat() / rowHeight).coerceIn(0f, 1f)
                                val currentRow = itemRow.toFloat() + subRowOffset
                                (currentRow / (totalRows - 1).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                            }
                        }
                        val currentFraction = if (isDraggingBar) dragProgress else scrollFraction
                        val usableHeightDp =
                            (maxHeight - topInset - bottomInset - thumbHeightDp).coerceAtLeast(0.dp)
                        val thumbOffsetDp = topInset + usableHeightDp * currentFraction

                        val activeDateLabel by remember(rows) {
                            derivedStateOf {
                                val idx = if (isDraggingBar) {
                                    (dragProgress * (totalItems - 1)).toInt()
                                        .coerceIn(0, totalItems - 1)
                                } else {
                                    gridState.firstVisibleItemIndex.coerceIn(0, totalItems - 1)
                                }
                                when (val row = rows.getOrNull(idx)) {
                                    is ZrcRow.Header -> row.label
                                    is ZrcRow.File ->
                                        SimpleDateFormat("d MMM yyyy", Locale.US)
                                            .format(Date(row.entry.lastModified))
                                    null -> ""
                                }
                            }
                        }

                        if (isDraggingBar && activeDateLabel.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.inverseSurface,
                                shadowElevation = 8.dp,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(
                                        x = (-46).dp,
                                        y = (thumbOffsetDp + 6.dp).coerceAtLeast(topInset),
                                    ),
                            ) {
                                Text(
                                    text = activeDateLabel,
                                    color = MaterialTheme.colorScheme.inverseOnSurface,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = topInset, bottom = bottomInset)
                                .fillMaxHeight()
                                .width(36.dp)
                                .pointerInput(totalItems) {
                                    val thumbHeightPx = 48.dp.toPx()
                                    detectVerticalDragGestures(
                                        onDragStart = { offset ->
                                            isDraggingBar = true
                                            val usablePx = (size.height - thumbHeightPx)
                                                .coerceAtLeast(1f)
                                            val fraction =
                                                ((offset.y - thumbHeightPx / 2f) / usablePx)
                                                    .coerceIn(0f, 1f)
                                            dragProgress = fraction
                                            val target = (fraction * (totalItems - 1)).toInt()
                                                .coerceIn(0, totalItems - 1)
                                            scope.launch { gridState.scrollToItem(target) }
                                        },
                                        onDragEnd = { isDraggingBar = false },
                                        onDragCancel = { isDraggingBar = false },
                                        onVerticalDrag = { change, _ ->
                                            change.consume()
                                            val usablePx = (size.height - thumbHeightPx)
                                                .coerceAtLeast(1f)
                                            val fraction =
                                                ((change.position.y - thumbHeightPx / 2f) / usablePx)
                                                    .coerceIn(0f, 1f)
                                            dragProgress = fraction
                                            val target = (fraction * (totalItems - 1)).toInt()
                                                .coerceIn(0, totalItems - 1)
                                            scope.launch { gridState.scrollToItem(target) }
                                        },
                                    )
                                },
                        ) {
                            val thumbOffsetInsideTrack = usableHeightDp * currentFraction
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(y = thumbOffsetInsideTrack)
                                    .padding(end = 4.dp)
                                    .width(if (isDraggingBar) 7.dp else 4.dp)
                                    .height(thumbHeightDp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        if (isDraggingBar) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                                    ),
                            )
                        }
                    }
                }
            }
            } // end else (roll view)
            } // end AnimatedContent
        }

        // The floating navigation bar: roll, albums, sort & filter.
        AnimatedVisibility(
            visible = selection.isEmpty(),
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
        ) {
            FloatingNavBar(
                current = tab,
                onSelect = { newTab ->
                    tab = newTab
                    // When switching to Roll, clear any open album
                    if (newTab == ZrcExplorerTab.ROLL) {
                        selectedAlbumId = null
                    }
                },
                onSortFilter = { sortFilterOpen = true },
                sortFilterActive = sortBy != ZrcSort.NEWEST || filterBy != ZrcFilter.ALL,
            )
        }

        // The create button is a floating action button, exactly like the
        // roll's import button; the selection keeps its own action bar.
        AnimatedVisibility(
            visible = selection.isEmpty(),
            modifier = Modifier.align(Alignment.BottomEnd),
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
        ) {
            Box(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(end = 20.dp, bottom = FileExplorerBarRoom),
            ) {
                ZrcCreateFab(onClick = { mediaPicker.launch(pickRequest) })
            }
        }

        AnimatedVisibility(
            visible = selection.isNotEmpty(),
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
        ) {
            SelectionBottomBar(
                selectionCount = selection.size,
                selectionAllFavorite = selection.all { it in favouriteUris },
                onFavorite = { toggleFavorite(selection) },
                onDelete = {
                    deleteConfirmCount = selection.size
                },
                onMore = { selectionMoreOpen = true },
            )
        }

        // Delete confirmation dialog with quantity
        if (deleteConfirmCount > 0) {
            AlertDialog(
                onDismissRequest = { deleteConfirmCount = 0 },
                title = { Text("Delete ${deleteConfirmCount} item${if (deleteConfirmCount != 1) "s" else ""}?") },
                text = {
                    Text(
                        "This cannot be undone.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        deleteConfirmCount = 0
                        deleteSelection(selection)
                    }) { Text("Delete") }
                },
                dismissButton = {
                    TextButton(onClick = { deleteConfirmCount = 0 }) { Text("Cancel") }
                },
            )
        }

        // Delete album confirmation dialog.
        albumDeleteConfirm?.let { album ->
            AlertDialog(
                onDismissRequest = { albumDeleteConfirm = null },
                icon = {
                    Icon(
                        imageVector = ZarcIcons.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                },
                title = { Text("Delete album?") },
                text = {
                    Text(
                        "Delete \"${album.name}\"? Containers inside will stay in the folder.",
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val id = album.id
                            albumDeleteConfirm = null
                            val granted = folder ?: return@Button
                            scope.launch {
                                withContext(Dispatchers.IO) { zrc.deleteAlbum(granted, id) }
                                if (selectedAlbumId == id) selectedAlbumId = null
                                changedTick++
                            }
                        },
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                    ) {
                        Text("Delete")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { albumDeleteConfirm = null }) {
                        Text("Cancel")
                    }
                },
            )
        }

        // Rename album dialog.
        albumRenameTarget?.let { album ->
            NameDialog(
                title = "Rename album",
                initial = album.name,
                onDismiss = { albumRenameTarget = null },
                onConfirm = {
                    albumRenameTarget = null
                    val newName = it
                    folder?.let { granted ->
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                zrc.renameAlbum(granted, album.id, newName)
                            }
                            changedTick++
                        }
                    }
                },
            )
        }

        // Choose cover image sheet.
        albumChooseCover?.let { album ->
            val coverMembers = membersOf(album)
            ZarcSheet(onDismiss = { albumChooseCover = null }) {
                SheetHeader("Change cover image", album.name)
                if (coverMembers.isEmpty()) {
                    Text(
                        text = "This album contains no containers yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        contentPadding = PaddingValues(8.dp),
                    ) {
                        items(coverMembers, key = { it.uri.toString() }) { entry ->
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        val granted = folder ?: return@clickable
                                        val entryUri = entry.uri.toString()
                                        scope.launch {
                                            withContext(Dispatchers.IO) {
                                                zrc.setAlbumCover(granted, album.id, entryUri)
                                            }
                                            albumChooseCover = null
                                            changedTick++
                                        }
                                    },
                            ) {
                                val thumb = thumbs[entry.uri.toString()]
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb,
                                        contentDescription = entry.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.surfaceContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "ZRC",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // New album dialog.
        if (newAlbumDialog) {
            NameDialog(
                title = "New album",
                initial = "",
                onDismiss = { newAlbumDialog = false },
                onConfirm = { name ->
                    newAlbumDialog = false
                    val granted = folder ?: return@NameDialog
                    scope.launch {
                        withContext(Dispatchers.IO) { zrc.createAlbum(granted, name) }
                        // Bump the tick so the album-loading effect re-reads the
                        // document on the main thread; the single reload path the
                        // whole screen uses.
                        changedTick++
                    }
                },
            )
        }

        // Selection "More" sheet with export and move to album options.
        if (selectionMoreOpen) {
            ZarcSheet(onDismiss = { selectionMoreOpen = false }) {
                SheetHeader("More options", plural(selection.size, "item selected"))
                SheetAction(
                    icon = Icons.Rounded.Download,
                    title = "Export",
                    subtitle = "Decrypt selected containers to a folder",
                    onClick = {
                        selectionMoreOpen = false
                        exportSelection(selection)
                        selection = emptySet()
                    },
                )
                SheetAction(
                    icon = ZarcIcons.Albums,
                    title = "Move to album",
                    subtitle = "Add selected containers to an album",
                    onClick = {
                        selectionMoreOpen = false
                        moveSelectionDialog = true
                    },
                )
            }
        }

        // Move selection to album dialog.
        if (moveSelectionDialog) {
            val userAlbums = albums.filter { it.id != ALBUM_RECENTS && it.id != ALBUM_FAVOURITES }
            if (userAlbums.isEmpty()) {
                AlertDialog(
                    onDismissRequest = { moveSelectionDialog = false },
                    title = { Text("No albums yet") },
                    text = { Text("Create an album first from the Albums tab.") },
                    confirmButton = {
                        TextButton(onClick = { moveSelectionDialog = false }) { Text("OK") }
                    },
                )
            } else {
                ZarcSheet(onDismiss = { moveSelectionDialog = false }) {
                    SheetHeader("Move to album", "Choose an album")
                    // Lazy and height-bounded: inside the sheet's scrolling
                    // column only the visible rows are composed.
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                    ) {
                        items(userAlbums, key = { it.id }) { album ->
                            SheetAction(
                                icon = ZarcIcons.Albums,
                                title = album.name,
                                subtitle = plural(album.memberUris.size, "item"),
                                onClick = {
                                    moveSelectionDialog = false
                                    val granted = folder ?: return@SheetAction
                                    val uris = selection.toList()
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            uris.forEach { uri ->
                                                zrc.addToAlbum(granted, album.id, uri)
                                            }
                                        }
                                        selection = emptySet()
                                        // Bump the tick so the album list re-reads
                                        // the document on the main thread.
                                        changedTick++
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        // The vault's loader, not a bespoke box.
        BeautifulLoader(visible = busy != null, message = busy)
    }
}

/** The overflow menu of the file explorer, in the vault's own sheet. */
@Composable
private fun ZrcOverflowMenu(
    onDismiss: () -> Unit,
    onOpenFile: () -> Unit,
    onPickFolder: () -> Unit,
    onScan: () -> Unit,
    folderLabel: String,
    showNewAlbum: Boolean = false,
    onCreateAlbum: (() -> Unit)? = null,
) {
    ZarcSheet(onDismiss = onDismiss) {
        SheetHeader("File Explorer", folderLabel)
        if (showNewAlbum && onCreateAlbum != null) {
            SheetAction(
                icon = ZarcIcons.Add,
                title = "New album",
                subtitle = "Create a new album to group your containers",
                onClick = onCreateAlbum,
            )
            SheetDivider()
        }
        SheetAction(
            icon = ZarcIcons.RestoreBackup,
            title = "Open a .zrc file",
            subtitle = "Pick one container from anywhere on the phone",
            onClick = onOpenFile,
        )
        SheetAction(
            icon = Icons.Rounded.FolderOpen,
            title = "Choose folder",
            subtitle = "Pick the folder Zarc watches for .zrc files",
            onClick = onPickFolder,
        )
        SheetAction(
            icon = Icons.Rounded.Refresh,
            title = "Scan for new files",
            subtitle = "Look through the folder again",
            onClick = onScan,
        )
    }
}

/** One row of the file manager grid: a date header, or a container. */
private sealed interface ZrcRow {
    class Header(val label: String, val itemIds: List<String>) : ZrcRow
    class File(val entry: ZrcRepository.Entry, val meta: ZrcRepository.Meta?) : ZrcRow
}

/** One action in the file manager's selection bar. */
@Composable
private fun ZrcBarAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (emphasized) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (emphasized) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (emphasized) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
            )
        }
    }
}

/** One line of the info dialog. */
@Composable
private fun ZrcInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
        )
    }
}

/** Sort & filter bottom sheet, ported from the vault gallery. */
@Composable
private fun ZrcSortFilterSheet(
    onDismiss: () -> Unit,
    itemCount: Int,
    sortBy: ZrcSort,
    filterBy: ZrcFilter,
    onSort: (ZrcSort) -> Unit,
    onFilter: (ZrcFilter) -> Unit,
) {
    ZarcSheet(onDismiss = onDismiss) {
        SheetHeader("Sort & filter", plural(itemCount, "item"))
        SheetLabel("Sort by")
        ZrcSort.entries.forEach { sort ->
            SheetAction(
                icon = ZarcIcons.Sort,
                title = sort.title,
                selected = sortBy == sort,
                onClick = {
                    onSort(sort)
                },
            )
        }
        Spacer(Modifier.height(6.dp))
        SheetLabel("Show")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ZrcFilter.entries.forEach { entry ->
                androidx.compose.material3.FilterChip(
                    selected = filterBy == entry,
                    onClick = {
                        onFilter(entry)
                    },
                    label = { Text(entry.title) },
                    colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            }
        }
    }
}

/** The selection action bar: favourite, delete, more. Ported from the vault gallery. */
@Composable
private fun SelectionBottomBar(
    selectionCount: Int,
    selectionAllFavorite: Boolean,
    onFavorite: () -> Unit,
    onDelete: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = FloatingBarGap),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = Color(0xFF222226),
            contentColor = Color.White,
            shape = RoundedCornerShape(30.dp),
            shadowElevation = 24.dp,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SelectionBottomItem(
                    icon = if (selectionAllFavorite) ZarcIcons.Star else ZarcIcons.StarBorder,
                    label = "Favourite",
                    tint = if (selectionAllFavorite) ZarcPalette.favourite else Color.White,
                    onClick = onFavorite,
                )
                SelectionBottomItem(
                    icon = ZarcIcons.Delete,
                    label = "Delete",
                    tint = MaterialTheme.colorScheme.error,
                    onClick = onDelete,
                )
                SelectionBottomItem(
                    icon = ZarcIcons.More,
                    label = "More",
                    tint = Color.White,
                    onClick = onMore,
                )
            }
        }
    }
}

@Composable
private fun SelectionBottomItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .widthIn(min = 72.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable {
                ZarcHaptics.click(context)
                onClick()
            }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                lineHeight = 14.sp,
            ),
            color = tint,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 2,
        )
    }
}

/** One album card: tap to open the album and see its containers. */
@Composable
private fun ZrcAlbumCard(
    album: ZrcRepository.ZrcAlbum,
    count: Int,
    coverThumb: ImageBitmap?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    val context = LocalContext.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = {
                    ZarcHaptics.click(context)
                    onClick()
                },
                onLongClick = if (onLongClick != null) {
                    {
                        ZarcHaptics.longPress(context)
                        onLongClick()
                    }
                } else null,
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.35f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                if (coverThumb != null) {
                    Image(
                        bitmap = coverThumb,
                        contentDescription = album.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = ZarcIcons.Albums,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center).size(32.dp),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = album.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = plural(count, "item"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** The floating navigation bar: roll, albums, sort & filter. */
@Composable
private fun FloatingNavBar(
    current: ZrcExplorerTab,
    onSelect: (ZrcExplorerTab) -> Unit,
    onSortFilter: () -> Unit,
    sortFilterActive: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = FloatingBarGap),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
            shape = RoundedCornerShape(30.dp),
            shadowElevation = 20.dp,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.07f)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                FloatingNavItem(
                    icon = ZarcIcons.Roll,
                    label = "Roll",
                    selected = current == ZrcExplorerTab.ROLL,
                    onClick = { onSelect(ZrcExplorerTab.ROLL) },
                )
                FloatingNavItem(
                    icon = ZarcIcons.Albums,
                    label = "Albums",
                    selected = current == ZrcExplorerTab.ALBUMS,
                    onClick = { onSelect(ZrcExplorerTab.ALBUMS) },
                )
                FloatingNavItem(
                    icon = ZarcIcons.Sort,
                    label = "Sort & filter",
                    selected = false,
                    showBadge = sortFilterActive,
                    onClick = onSortFilter,
                )
            }
        }
    }
}

/** One destination of the floating navigation bar. */
@Composable
private fun FloatingNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    showBadge: Boolean = false,
    onClick: () -> Unit,
) {
    val tint = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        modifier = Modifier
            .width(84.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(if (selected) tint.copy(alpha = 0.16f) else Color.Transparent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(21.dp),
                )
            }
            if (showBadge) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-2).dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
        )
    }
}

/**
 * The full-screen viewer of a `.zrc` file, ported whole from the vault
 * gallery: the swipe pager, the pinch-zoom media that only claims the
 * gesture once it is zoomed (so a plain drag pages), the chrome, the
 * MiniRoll, and the split view with a pager of its own in each pane.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ZrcMediaViewer(
    entries: List<ZrcRepository.Entry>,
    startIndex: Int,
    split: Boolean,
    repository: ZrcRepository,
    key: ByteArray,
    metas: Map<String, ZrcRepository.Meta>,
    albums: List<ZrcRepository.ZrcAlbum>,
    onToggleSplit: () -> Unit,
    onClose: () -> Unit,
    onRescan: () -> Unit,
    onDeleteConfirm: () -> Unit,
) {
    val pagerState = rememberPagerState(
        initialPage = startIndex.coerceIn(0, maxOf(0, entries.size - 1)),
    ) { entries.size }
    // The split view has a pager per pane, both over the same list.
    val primaryPager = rememberPagerState(initialPage = pagerState.currentPage) { entries.size }
    val secondaryPager = rememberPagerState(
        initialPage = ((startIndex + 1) % entries.size).coerceAtLeast(0),
    ) { entries.size }

    val current = entries.getOrNull(pagerState.currentPage)
    val currentId = current?.uri?.toString()
    val meta = current?.let { metas[it.uri.toString()] }

    var chrome by remember(currentId) { mutableStateOf(true) }
    var viewerMenu by remember(currentId) { mutableStateOf(false) }
    var showInfoInViewer by remember(currentId) { mutableStateOf<String?>(null) }
    var ratio by remember { mutableFloatStateOf(0.5f) }
    // View transforms: rotate (0/90/180/270) and horizontal flip. Non-destructive,
    // view state only - the original container is never modified until saved.
    var rotation by remember(currentId) { mutableIntStateOf(0) }
    var flipX by remember(currentId) { mutableStateOf(false) }
    var hasEdits by remember(currentId) { mutableStateOf(false) }
    var showSaveDialog by remember(currentId) { mutableStateOf(false) }
    var showDeleteDialog by remember(currentId) { mutableStateOf(false) }
    var editedBitmap by remember(currentId) { mutableStateOf<android.graphics.Bitmap?>(null) }
    // Split view picker state
    var picker by remember { mutableStateOf<Int?>(null) } // 0 = primary, 1 = secondary, null = closed
    var pickerTab by remember { mutableStateOf(0) } // 0 = Roll, 1 = Albums
    var pickerSelectedAlbum by remember { mutableStateOf<String?>(null) }
    val onRotate = { rotation = (rotation + 90) % 360; hasEdits = true }
    val onFlip = { flipX = !flipX; hasEdits = true }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Prompt to save before closing when edits are pending.
    BackHandler {
        if (hasEdits) {
            showSaveDialog = true
        } else {
            onClose()
        }
    }

    ZrcImmersiveChrome(hidden = !chrome)

    // The container the viewer's actions answer for: the first pane in the
    // split view, the page otherwise.
    val actionEntry = entries.getOrNull(
        if (split) primaryPager.currentPage else pagerState.currentPage,
    )

    // The vault viewer's overflow sheet: every action it offers, on the
    // container the viewer is showing.
    if (viewerMenu) {
        val entry = actionEntry
        if (entry != null) {
            val itemMeta = metas[entry.uri.toString()]
            ZarcSheet(onDismiss = { viewerMenu = false }) {
                SheetHeader(
                    title = itemMeta?.displayName ?: entry.name,
                    subtitle = SimpleDateFormat("d MMM yyyy - HH:mm", Locale.US)
                        .format(Date(itemMeta?.createdAt ?: entry.lastModified)) +
                        " - " + formatBytes(itemMeta?.sizeBytes ?: entry.sizeBytes),
                )
                SheetAction(
                    icon = ZarcIcons.Info,
                    title = "Details",
                    subtitle = "Show the type, size and what opened it",
                    onClick = {
                        viewerMenu = false
                        showInfoInViewer = entry.uri.toString()
                    },
                )
                if (entries.size > 1) {
                    SheetAction(
                        icon = ZarcIcons.Split,
                        title = if (split) "Close split window" else "Open in split window",
                        subtitle = "See two containers at the same time",
                        onClick = {
                            viewerMenu = false
                            onToggleSplit()
                        },
                    )
                }
                SheetAction(
                    icon = ZarcIcons.OpenWith,
                    title = "Open with another app",
                    subtitle = "Hand a decrypted copy to another application",
                    onClick = {
                        viewerMenu = false
                        scope.launch {
                            val bytes = withContext(Dispatchers.IO) {
                                repository.readMedia(entry, key)
                            } ?: return@launch
                            // The decrypted copy lives in the one cache path
                            // the FileProvider exposes, never anywhere else.
                            val shareDir = File(context.cacheDir, "exports").apply { mkdirs() }
                            val file = File(shareDir, "share_${System.currentTimeMillis()}")
                            file.writeBytes(bytes)
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                file,
                            )
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(
                                    uri,
                                    itemMeta?.mime?.takeIf { it.isNotBlank() } ?: "*/*",
                                )
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching { context.startActivity(intent) }
                                .onFailure {
                                    Toast.makeText(
                                        context,
                                        "no app can open this file",
                                        Toast.LENGTH_LONG,
                                    ).show()
                                }
                        }
                    },
                )
                SheetAction(
                    icon = ZarcIcons.Delete,
                    title = "Delete",
                    subtitle = "Remove the container from the folder",
                    destructive = true,
                    onClick = {
                        viewerMenu = false
                        showDeleteDialog = true
                    },
                )
            }
        }
    }

    showInfoInViewer?.let { id ->
        val entry = entries.firstOrNull { it.uri.toString() == id }
        val itemMeta = entry?.let { metas[it.uri.toString()] }
        if (entry != null) {
            AlertDialog(
                onDismissRequest = { showInfoInViewer = null },
                icon = { Icon(ZarcIcons.Info, contentDescription = null) },
                title = { Text(itemMeta?.displayName ?: entry.name) },
                text = {
                    Column {
                        ZrcInfoRow("File", entry.name)
                        ZrcInfoRow("Size", formatBytes(itemMeta?.sizeBytes ?: entry.sizeBytes))
                        ZrcInfoRow("Type", itemMeta?.mime ?: "-")
                        ZrcInfoRow(
                            "Created",
                            SimpleDateFormat("d MMM yyyy - HH:mm", Locale.US)
                                .format(Date(itemMeta?.createdAt ?: entry.lastModified)),
                        )
                        ZrcInfoRow("Readable by", "Zarc only")
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showInfoInViewer = null }) { Text("Close") }
                },
            )
        }
    }

    // Save changes dialog: appears when viewer closes with pending rotate/flip edits.
    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save changes?") },
            text = {
                Text("Rotated or flipped changes will be saved to the container.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showSaveDialog = false
                    hasEdits = false
                    rotation = 0
                    flipX = false
                    onClose()
                }) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSaveDialog = false
                    scope.launch {
                        val saved = withContext(Dispatchers.IO) {
                            saveEditedMedia(
                                actionEntry,
                                repository,
                                key,
                                context,
                                rotation,
                                flipX,
                                editedBitmap,
                            )
                        }
                        if (saved) {
                            hasEdits = false
                            onClose()
                        } else {
                            Toast.makeText(
                                context,
                                "could not save changes",
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                    }
                }) { Text("Save") }
            },
        )
    }

    // Delete confirmation: appears over the image while the viewer is open,
    // instead of on the explorer screen after the viewer closes.
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete ${current?.name ?: "this item"}?") },
            text = {
                Text(
                    "This cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    onDeleteConfirm()
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            },
        )
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (split && entries.size > 1) {
            // The vault's split view: two panes side by side or one above
            // the other, a pager in each, and a floating divider between.
            val wide = maxWidth > maxHeight
            val minRatio = 0.2f
            val totalWidth = constraints.maxWidth
            val totalHeight = constraints.maxHeight

            if (wide) {
                Row(Modifier.fillMaxSize()) {
                    ZrcSplitPane(
                        entries = entries,
                        pagerState = primaryPager,
                        repository = repository,
                        key = key,
                        metas = metas,
                        chrome = chrome,
                        isTopPane = true,
                        isBottomPane = true,
                        onSingleTap = { chrome = !chrome },
                        onToggleChrome = { chrome = !chrome },
                        onChange = { picker = 0; pickerTab = 0; pickerSelectedAlbum = null },
                        modifier = Modifier
                            .weight(ratio)
                            .fillMaxHeight(),
                    )
                    ZrcSplitPane(
                        entries = entries,
                        pagerState = secondaryPager,
                        repository = repository,
                        key = key,
                        metas = metas,
                        chrome = chrome,
                        isTopPane = true,
                        isBottomPane = true,
                        onSingleTap = { chrome = !chrome },
                        onToggleChrome = { chrome = !chrome },
                        onChange = { picker = 1; pickerTab = 0; pickerSelectedAlbum = null },
                        modifier = Modifier
                            .weight(1f - ratio)
                            .fillMaxHeight(),
                    )
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    ZrcSplitPane(
                        entries = entries,
                        pagerState = primaryPager,
                        repository = repository,
                        key = key,
                        metas = metas,
                        chrome = chrome,
                        isTopPane = true,
                        isBottomPane = false,
                        onSingleTap = { chrome = !chrome },
                        onToggleChrome = { chrome = !chrome },
                        onChange = { picker = 0; pickerTab = 0; pickerSelectedAlbum = null },
                        modifier = Modifier
                            .weight(ratio)
                            .fillMaxWidth(),
                    )
                    ZrcSplitPane(
                        entries = entries,
                        pagerState = secondaryPager,
                        repository = repository,
                        key = key,
                        metas = metas,
                        chrome = chrome,
                        isTopPane = false,
                        isBottomPane = true,
                        onSingleTap = { chrome = !chrome },
                        onToggleChrome = { chrome = !chrome },
                        onChange = { picker = 1; pickerTab = 0; pickerSelectedAlbum = null },
                        modifier = Modifier
                            .weight(1f - ratio)
                            .fillMaxWidth(),
                    )
                }
            }

            // Floating divider overlay: no thick black gap between the panes.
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
                ZrcSplitDivider(
                    vertical = !wide,
                    onDrag = { delta ->
                        ratio = if (wide) {
                            (ratio + delta / totalWidth.toFloat())
                                .coerceIn(minRatio, 1f - minRatio)
                        } else {
                            (ratio + delta / totalHeight.toFloat())
                                .coerceIn(minRatio, 1f - minRatio)
                        }
                    },
                )
            }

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
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = Color.White,
                            )
                            Text(
                                text = "Swipe either pane or tap its mini-roll to switch",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.7f),
                            )
                        }
                        IconButton(onClick = { viewerMenu = true }) {
                            Icon(
                                imageVector = ZarcIcons.MoreVert,
                                contentDescription = "More options",
                                tint = Color.White,
                            )
                        }
                    }
                }
            }
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 84.dp), // MiniRoll height + padding: scrubber stays above miniroll
                key = { index -> entries.getOrNull(index)?.uri?.toString() ?: index },
            ) { page ->
                val entry = entries.getOrNull(page) ?: return@HorizontalPager
                val pageSettled = pagerState.currentPage == page &&
                    pagerState.settledPage == page &&
                    !pagerState.isScrollInProgress
                ZrcZoomableMedia(
                    entry = entry,
                    repository = repository,
                    key = key,
                    onSingleTap = { chrome = !chrome },
                    onToggleChrome = { chrome = !chrome },
                    chrome = chrome,
                    rotation = rotation,
                    flipX = flipX,
                    videoActive = pageSettled,
                    onRotate = { rotation = (rotation + 90) % 360 },
                    onFlip = { flipX = !flipX },
                    onSave = {
                        showSaveDialog = false
                        scope.launch {
                            val saved = withContext(Dispatchers.IO) {
                                saveEditedMedia(
                                    actionEntry,
                                    repository,
                                    key,
                                    context,
                                    rotation,
                                    flipX,
                                    editedBitmap,
                                )
                            }
                            if (saved) {
                                hasEdits = false
                                rotation = 0
                                flipX = false
                                onClose()
                            } else {
                                Toast.makeText(
                                    context,
                                    "could not save changes",
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                        }
                    },
                    onBitmapChanged = { editedBitmap = it },
                    modifier = Modifier.fillMaxSize(),
                    mime = metas[entry.uri.toString()]?.mime,
                )
            }

            AnimatedVisibility(
                visible = chrome,
                modifier = Modifier.align(Alignment.TopCenter),
                enter = fadeIn() + slideInVertically { -it },
                exit = fadeOut() + slideOutVertically { -it },
            ) {
                // The vault gallery's own viewer chrome: a top bar with the
                // close button, the name, the size and the overflow menu.
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = meta?.displayName ?: current?.name ?: "",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${formatBytes(meta?.sizeBytes ?: current?.sizeBytes ?: 0L)} - " +
                                    "${pagerState.currentPage + 1} of ${entries.size} - " +
                                    (meta?.mime ?: "Zarc container"),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.7f),
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onClose) {
                            Icon(ZarcIcons.Back, contentDescription = "Close", tint = Color.White)
                        }
                    },
                    actions = {
                        if (meta?.mime == null || !meta!!.mime.startsWith("video/")) {
                            IconButton(onClick = onRotate) {
                                Icon(
                                    imageVector = ZarcIcons.Rotate,
                                    contentDescription = "Rotate 90\u00B0",
                                    tint = Color.White,
                                )
                            }
                            IconButton(onClick = onFlip) {
                                Icon(
                                    imageVector = ZarcIcons.Flip,
                                    contentDescription = "Flip horizontal",
                                    tint = Color.White,
                                )
                            }
                        }
                        IconButton(onClick = { viewerMenu = true }) {
                            Icon(
                                imageVector = ZarcIcons.MoreVert,
                                contentDescription = "More options",
                                tint = Color.White,
                            )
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

            // The vault's MiniRoll carousel: real thumbnails, the current one
            // enlarged and outlined, a tap jumps to it.
            AnimatedVisibility(
                visible = chrome && entries.size > 1,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp),
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.90f)),
                            ),
                        )
                        .padding(bottom = 8.dp),
                ) {
                    val filmstripState = rememberLazyListState()
                    LaunchedEffect(pagerState.currentPage) {
                        filmstripState.animateScrollToItem(maxOf(0, pagerState.currentPage - 2))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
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
                            itemsIndexed(entries, key = { _, entry -> entry.uri.toString() }) { index, tileEntry ->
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
                                            scope.launch { pagerState.animateScrollToPage(index) }
                                        },
                                ) {
                                    ZrcFilmTile(
                                        entry = tileEntry,
                                        repository = repository,
                                        key = key,
                                        mime = metas[tileEntry.uri.toString()]?.mime,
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

    // Split view picker sheet with Roll/Albums tabs
    picker?.let { target ->
        ZarcSheet(onDismiss = { 
            picker = null
            pickerTab = 0
            pickerSelectedAlbum = null
        }) {
            SheetHeader(
                title = if (target == 0) "Replace the first photo" else "Choose the second photo",
                subtitle = plural(entries.size, "item"),
            )
            
            // Tabs for Roll and Albums
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = pickerTab == 0,
                    onClick = { pickerTab = 0; pickerSelectedAlbum = null },
                    label = { Text("Roll") },
                )
                FilterChip(
                    selected = pickerTab == 1,
                    onClick = { pickerTab = 1 },
                    label = { Text("Albums") },
                )
            }
            
            if (pickerTab == 0) {
                // Show all entries (Roll)
                val choices = entries.filter { it.uri.toString() != entries.getOrNull(if (target == 0) secondaryPager.currentPage else primaryPager.currentPage)?.uri?.toString() }
                if (choices.isEmpty()) {
                    Text(
                        text = "No other items available.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        items(choices, key = { it.uri.toString() }) { entry ->
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        val index = entries.indexOfFirst { it.uri.toString() == entry.uri.toString() }
                                        if (index >= 0) {
                                            if (target == 0) {
                                                scope.launch { primaryPager.animateScrollToPage(index) }
                                            } else {
                                                scope.launch { secondaryPager.animateScrollToPage(index) }
                                            }
                                        }
                                        picker = null
                                        pickerTab = 0
                                        pickerSelectedAlbum = null
                                    },
                            ) {
                                ZrcFilmTile(
                                    entry = entry,
                                    repository = repository,
                                    key = key,
                                    mime = metas[entry.uri.toString()]?.mime,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            } else {
                // Show albums
                val userAlbums = albums.filter { it.id != ALBUM_RECENTS && it.id != ALBUM_FAVOURITES }
                if (pickerSelectedAlbum == null) {
                    // Show album list
                    if (userAlbums.isEmpty()) {
                        Text(
                            text = "No albums yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(360.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(16.dp),
                        ) {
                            items(userAlbums, key = { it.id }) { album ->
                                ZrcAlbumCard(
                                    album = album,
                                    count = album.memberUris.size,
                                    coverThumb = null,
                                    onClick = { pickerSelectedAlbum = album.id },
                                    onLongClick = null,
                                )
                            }
                        }
                    }
                } else {
                    // Show album contents
                    val album = albums.firstOrNull { it.id == pickerSelectedAlbum }
                    val albumEntries = album?.memberUris?.mapNotNull { uri -> entries.firstOrNull { it.uri.toString() == uri } } ?: emptyList()
                    
                    if (albumEntries.isEmpty()) {
                        Text(
                            text = "This album is empty.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(360.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            items(albumEntries, key = { it.uri.toString() }) { entry ->
                                Box(
                                    modifier = Modifier
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            val index = entries.indexOfFirst { it.uri.toString() == entry.uri.toString() }
                                            if (index >= 0) {
                                                if (target == 0) {
                                                    scope.launch { primaryPager.animateScrollToPage(index) }
                                                } else {
                                                    scope.launch { secondaryPager.animateScrollToPage(index) }
                                                }
                                            }
                                            picker = null
                                            pickerTab = 0
                                            pickerSelectedAlbum = null
                                        },
                                ) {
                                    ZrcFilmTile(
                                        entry = entry,
                                        repository = repository,
                                        key = key,
                                        mime = metas[entry.uri.toString()]?.mime,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                    }
                    
                    // Back button
                    SheetAction(
                        icon = ZarcIcons.Back,
                        title = "Back to albums",
                        subtitle = "Choose a different album",
                        onClick = { pickerSelectedAlbum = null },
                    )
                }
            }
        }
    }
}

/** Hide the system bars while the viewer is immersive, and restore them. */
@Composable
private fun ZrcImmersiveChrome(hidden: Boolean) {
    val view = LocalView.current
    val context = LocalContext.current
    if (view.isInEditMode) return
    DisposableEffect(hidden) {
        val window = (context as? android.app.Activity)?.window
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

/**
 * One pane of the split view: its own pager over the containers, its own
 * MiniRoll and its name badge - the vault's split pane, reading `.zrc`.
 */
@Composable
private fun ZrcSplitPane(
    entries: List<ZrcRepository.Entry>,
    pagerState: androidx.compose.foundation.pager.PagerState,
    repository: ZrcRepository,
    key: ByteArray,
    metas: Map<String, ZrcRepository.Meta>,
    chrome: Boolean,
    isTopPane: Boolean,
    isBottomPane: Boolean,
    modifier: Modifier = Modifier,
    onSingleTap: () -> Unit,
    onToggleChrome: () -> Unit,
    onChange: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val filmstripState = rememberLazyListState()
    val current = entries.getOrNull(pagerState.currentPage)

    LaunchedEffect(pagerState.currentPage) {
        filmstripState.animateScrollToItem(maxOf(0, pagerState.currentPage - 2))
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        if (current != null) {
            HorizontalPager(
                state = pagerState,
                key = { index -> entries.getOrNull(index)?.uri?.toString() ?: index },
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val pageEntry = entries.getOrNull(page) ?: current
                val pageSettled = pagerState.currentPage == page &&
                    pagerState.settledPage == page &&
                    !pagerState.isScrollInProgress
                ZrcZoomableMedia(
                    entry = pageEntry,
                    repository = repository,
                    key = key,
                    maxDimension = 1600,
                    onSingleTap = onSingleTap,
                    onToggleChrome = onToggleChrome,
                    chrome = chrome,
                    videoActive = pageSettled,
                    modifier = Modifier.fillMaxSize(),
                    mime = metas[pageEntry.uri.toString()]?.mime,
                )
            }

            // The name badge, kept clear of the viewer's own top bar.
            AnimatedVisibility(
                visible = chrome,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .then(
                        if (isTopPane) {
                            Modifier.statusBarsPadding().padding(top = 56.dp)
                        } else {
                            Modifier
                        },
                    )
                    .padding(start = 12.dp, top = 8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                ) {
                    Text(
                        text = metas[current.uri.toString()]?.displayName ?: current.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .widthIn(max = 180.dp),
                    )
                }
            }

            // Change photo button (TopEnd)
            AnimatedVisibility(
                visible = chrome,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .then(
                        if (isTopPane) {
                            Modifier.statusBarsPadding().padding(top = 56.dp)
                        } else {
                            Modifier
                        },
                    )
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

            // The pane's own MiniRoll.
            AnimatedVisibility(
                visible = chrome && entries.size > 1,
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
                    modifier = Modifier.padding(horizontal = 10.dp),
                ) {
                    LazyRow(
                        state = filmstripState,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.height(48.dp),
                    ) {
                        itemsIndexed(entries, key = { _, entry -> entry.uri.toString() }) { index, tileEntry ->
                            val isSelected = index == pagerState.currentPage
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 38.dp else 32.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(
                                                2.dp,
                                                MaterialTheme.colorScheme.primary,
                                                RoundedCornerShape(6.dp),
                                            )
                                        } else {
                                            Modifier.border(
                                                0.5.dp,
                                                Color.White.copy(alpha = 0.2f),
                                                RoundedCornerShape(6.dp),
                                            )
                                        },
                                    )
                                    .clickable {
                                        ZarcHaptics.click(context)
                                        scope.launch { pagerState.animateScrollToPage(index) }
                                    },
                            ) {
                                ZrcFilmTile(
                                    entry = tileEntry,
                                    repository = repository,
                                    key = key,
                                    mime = metas[tileEntry.uri.toString()]?.mime,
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

/** The draggable hairline between the two panes of the split view. */
@Composable
private fun ZrcSplitDivider(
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
                        ),
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color(0xFFB389F9).copy(alpha = 0.4f),
                            Color.White.copy(alpha = 0.85f),
                            Color(0xFFB389F9).copy(alpha = 0.4f),
                            Color.Transparent,
                        ),
                    )
                },
            ),
        )
        Box(
            modifier = (if (vertical) {
                Modifier
                    .width(36.dp)
                    .height(5.dp)
            } else {
                Modifier
                    .width(5.dp)
                    .height(36.dp)
            }),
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

/**
 * One thumbnail of the viewer's MiniRoll: the container's own media, decoded
 * small in memory and never written to disk.
 */
@Composable
private fun ZrcFilmTile(
    entry: ZrcRepository.Entry,
    repository: ZrcRepository,
    key: ByteArray,
    mime: String? = null,
    modifier: Modifier = Modifier,
) {
    var thumb by remember(entry.uri) { mutableStateOf<ImageBitmap?>(null) }
    val context = LocalContext.current

    LaunchedEffect(entry.uri, mime) {
        thumb = withContext(Dispatchers.IO) {
            val bytes = repository.readMedia(entry, key) ?: return@withContext null
            val image = if (mime?.startsWith("video/") == true) {
                videoFrameFromBytes(bytes, context.cacheDir)?.asImageBitmap()
            } else {
                decodeSampled(bytes, target = 140)?.asImageBitmap()
            }
            bytes.fill(0)
            image
        }
    }

    Box(
        modifier = modifier.background(Color.DarkGray),
        contentAlignment = Alignment.Center,
    ) {
        val image = thumb
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // A video or a file that failed to decode: a quiet dot, not a
            // broken tile.
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.25f)),
            )
        }
    }
}

/**
 * A decrypted `.zrc` video played by ExoPlayer.
 *
 * The media is decrypted into a private cache file, played with Media3, and
 * the file is deleted when the surface leaves the composition. A tap toggles
 * the chrome; play/pause and a seek bar are shown while chrome is visible.
 */
@Composable
private fun ZrcVideoSurface(
    entry: ZrcRepository.Entry,
    repository: ZrcRepository,
    key: ByteArray,
    controlsVisible: Boolean,
    onToggleChrome: () -> Unit,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    DecryptedVideoSurface(
        id = entry.uri.toString(),
        prepare = {
            runCatching {
                val bytes = repository.readMedia(entry, key) ?: return@runCatching null
                val cacheFile = File(
                    context.cacheDir,
                    "zrc_playback_${System.nanoTime()}.tmp",
                )
                try {
                    cacheFile.writeBytes(bytes)
                    cacheFile
                } catch (error: Exception) {
                    cacheFile.delete()
                    throw error
                } finally {
                    bytes.fill(0)
                }
            }.getOrNull()
        },
        fallbackWidth = 0,
        fallbackHeight = 0,
        active = active,
        controlsVisible = controlsVisible,
        onToggleChrome = onToggleChrome,
        modifier = modifier,
    )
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
 * A decoded image with pinch to zoom, centroid aware panning, double tap to
 * zoom in and out, and a single tap callback that lets the viewer hide its
 * chrome.
 *
 * The gesture is the vault's own: the pager only fails to page when this
 * composable actually claims the drag, which it does once the image is
 * zoomed past the touch slop - a plain one-finger swipe is left for the
 * HorizontalPager, so next and previous simply work.
 */
@Composable
private fun ZrcZoomableMedia(
    entry: ZrcRepository.Entry,
    repository: ZrcRepository,
    key: ByteArray,
    modifier: Modifier = Modifier,
    maxDimension: Int = 2048,
    onSingleTap: () -> Unit = {},
    onToggleChrome: () -> Unit = {},
    chrome: Boolean = true,
    rotation: Int = 0,
    flipX: Boolean = false,
    videoActive: Boolean = false,
    onRotate: () -> Unit = {},
    onFlip: () -> Unit = {},
    onSave: () -> Unit = {},
    onBitmapChanged: ((android.graphics.Bitmap?) -> Unit)? = {},
    mime: String? = null,
) {
    val id = entry.uri.toString()
    val isVideo = mime?.startsWith("video/") == true

    if (isVideo) {
        ZrcVideoSurface(
            entry = entry,
            repository = repository,
            key = key,
            controlsVisible = chrome,
            onToggleChrome = onToggleChrome,
            active = videoActive,
            modifier = modifier,
        )
        return@ZrcZoomableMedia
    }

    var scale by remember(id) { mutableFloatStateOf(1f) }
    var offsetX by remember(id) { mutableFloatStateOf(0f) }
    var offsetY by remember(id) { mutableFloatStateOf(0f) }
    var bitmap by remember(id) { mutableStateOf<ImageBitmap?>(null) }
    var androidBitmap by remember(id) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var failed by remember(id) { mutableStateOf(false) }
    var animationJob by remember(id) { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(id) {
        val decoded = withContext(Dispatchers.IO) {
            val bytes = repository.readMedia(entry, key) ?: return@withContext null
            val decoded = decodeSampled(bytes, target = maxDimension)
            bytes.fill(0)
            decoded
        }
        androidBitmap = decoded
        bitmap = decoded?.asImageBitmap()
        if (bitmap == null) failed = true
        onBitmapChanged?.invoke(androidBitmap)
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val viewportWidth = constraints.maxWidth.toFloat()
        val viewportHeight = constraints.maxHeight.toFloat()
        val aspect = when {
            bitmap != null -> bitmap!!.width.toFloat() / bitmap!!.height.coerceAtLeast(1)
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
                bitmap = current,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = (if (flipX) -1f else 1f) * scale
                        scaleY = scale
                        rotationZ = rotation.toFloat()
                        translationX = offsetX
                        translationY = offsetY
                    }
                    .pointerInput(id, displayedWidth, displayedHeight) {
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
                    .pointerInput(id) {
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
        } else if (failed) {
            Text(
                text = "This file cannot be opened here",
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(28.dp))
        }
    }
}

/**
 * Save rotated/flipped edits back to the `.zrc` container. Re-seals the media
 * with the applied transforms and writes it back to the same document URI.
 * Returns true on success.
 */
private fun saveEditedMedia(
    entry: ZrcRepository.Entry?,
    repository: ZrcRepository,
    key: ByteArray,
    ctx: android.content.Context,
    rotation: Int,
    flipX: Boolean,
    androidBitmap: android.graphics.Bitmap?,
): Boolean {
    if (entry == null) return false
    return runCatching {
        // Use the already-edited bitmap if available, otherwise read and decode
        // the original media.
        val sourceBitmap = androidBitmap ?: run {
            val bytes = repository.readMedia(entry, key) ?: return@runCatching false
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching false
        }

        val matrix = Matrix()
        if (flipX) matrix.preScale(-1f, 1f)
        if (rotation != 0) matrix.postRotate(rotation.toFloat())

        val edited = Bitmap.createBitmap(
            sourceBitmap,
            0, 0, sourceBitmap.width, sourceBitmap.height,
            matrix, true
        )

        val out = ByteArrayOutputStream()
        val format = when {
            entry.name.endsWith(".png", ignoreCase = true) -> Bitmap.CompressFormat.PNG
            else -> Bitmap.CompressFormat.JPEG
        }
        edited.compress(format, 90, out)
        val editedBytes = out.toByteArray()
        sourceBitmap.recycle()
        edited.recycle()

        // Re-seal metadata and media
        val meta = JSONObject().apply {
            put("name", entry.name)
            put("mime", entry.name.substringAfterLast(".").takeIf { it.isNotBlank() } ?: "application/octet-stream")
            put("size", editedBytes.size.toLong())
            put("created", System.currentTimeMillis())
        }.toString().toByteArray()

        val metaSealed = ZarcNative.nativeSealBlob(key, meta)
        val mediaSealed = ZarcNative.nativeSealBlob(key, editedBytes)

        // Write back to the same document URI
        ctx.contentResolver.openOutputStream(entry.uri)?.use { out ->
            out.buffered(64 * 1024).use { buffered ->
                buffered.write(byteArrayOf(0x5A, 0x52, 0x43, 0x31)) // "ZRC1"
                writeLength(buffered, metaSealed.size)
                buffered.write(metaSealed)
                writeLength(buffered, mediaSealed.size)
                buffered.write(mediaSealed)
                buffered.flush()
            }
        } ?: return@runCatching false

        true
    }.getOrDefault(false)
    }

/** Extract a video frame from decrypted media bytes via a short-lived cache file. */
private fun videoFrameFromBytes(bytes: ByteArray, cacheDir: File): Bitmap? {
    val file = File(cacheDir, "zrc_thumb_${System.nanoTime()}.tmp")
    var retriever: MediaMetadataRetriever? = null
    return try {
        file.writeBytes(bytes)
        retriever = MediaMetadataRetriever()
        retriever.setDataSource(file.absolutePath)
        retriever.getFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.getFrameAtTime(-1)
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever?.release() }
        file.delete()
    }
}

/** Decode bytes down to a screen-sized bitmap, never larger than needed. */
private fun decodeSampled(bytes: ByteArray, target: Int = 2048): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / sample > target || bounds.outHeight / sample > target) sample *= 2
    val options = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
}

/** The total deadline of one conversion batch, per app run. */
private const val CONVERSION_TIMEOUT_MS = 90_000L

private fun writeLength(out: java.io.OutputStream, length: Int) {
    out.write(length shr 24 and 0xFF)
    out.write(length shr 16 and 0xFF)
    out.write(length shr 8 and 0xFF)
    out.write(length and 0xFF)
}

