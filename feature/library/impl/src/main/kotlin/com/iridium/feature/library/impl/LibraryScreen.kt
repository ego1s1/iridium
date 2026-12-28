package com.iridium.feature.library.impl

import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import com.iridium.core.designsystem.IridiumMotion
import com.iridium.core.designsystem.LocalExpressiveMotionEnabled
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iridium.core.data.ContentHit
import com.iridium.core.designsystem.IridiumCollapsingTopBar
import com.iridium.core.designsystem.IridiumContentWell
import com.iridium.core.designsystem.IridiumEmphasized
import com.iridium.core.designsystem.IridiumEmptyState
import com.iridium.core.designsystem.IridiumIcons
import com.iridium.core.designsystem.IridiumProgressBar
import com.iridium.core.designsystem.prefetchBookCover
import com.iridium.core.designsystem.rememberLinkedFolderPicker
import com.iridium.core.model.Book
import com.iridium.core.model.LibraryDisplay
import com.iridium.core.model.LibraryDisplayMode
import kotlinx.coroutines.flow.distinctUntilChanged

/** Public tab content for the main viewport. The ViewModel type never appears here. */
@Composable
fun LibraryTabContent(
    onReadClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenChapter: (bookId: String, href: String) -> Unit = { _, _ -> },
    onResumeAvailable: (Book?) -> Unit = {},
) {
    LibraryRoute(
        onBookClick = onReadClick,
        modifier = modifier,
        onOpenChapter = onOpenChapter,
        onResumeAvailable = onResumeAvailable,
    )
}

@Composable
internal fun LibraryRoute(
    onBookClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenChapter: (bookId: String, href: String) -> Unit = { _, _ -> },
    onResumeAvailable: (Book?) -> Unit = {},
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    val context = LocalContext.current
    // Linked folders are the storage grant: empty means the grant UI shows.
    // Persisted across restarts via DataStore (no local remember needed).
    val folders by viewModel.linkedFolders.collectAsStateWithLifecycle()
    val libraryReady by viewModel.libraryReady.collectAsStateWithLifecycle()
    val launchPicker = rememberLinkedFolderPicker {
        viewModel.onAction(LibraryAction.AddLinkedFolder(it))
    }
    // A newly linked folder triggers one scan; the launch scan in init covers
    // returning users, so transitions out of empty are the only trigger.
    var seenEmpty by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(folders) {
        if (folders.isEmpty()) {
            seenEmpty = true
        } else if (seenEmpty) {
            seenEmpty = false
            viewModel.onAction(LibraryAction.Rescan)
        }
    }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            val text = when (message) {
                is LibraryMessage.IndexFailed ->
                    context.resources.getQuantityString(
                        R.plurals.library_snack_index_failed,
                        message.failed,
                        message.failed,
                    )
                LibraryMessage.ScanFailed ->
                    context.getString(R.string.library_snack_scan_failed)
                LibraryMessage.DeleteFailed ->
                    context.getString(R.string.library_snack_delete_failed)
            }
            snackbarHost.showSnackbar(text)
        }
    }
    LaunchedEffect(libraryReady) {
        if (libraryReady) {
            androidx.compose.runtime.withFrameNanos { }
            viewModel.markLibraryReadyFrame()
        }
    }
    // Resume rides its own cached flow so chrome-only changes never rescan.
    val resumeTarget by viewModel.resumeTarget.collectAsStateWithLifecycle()
    LaunchedEffect(resumeTarget) { onResumeAvailable(resumeTarget) }
    val rememberedReadClick = remember(onBookClick) { { book: Book -> onBookClick(book.id) } }
    val rememberedDetailsClick = remember(viewModel) {
        { book: Book -> viewModel.onAction(LibraryAction.OpenMenu(book.id)) }
    }
    LibraryScreen(
        uiState = uiState,
        hasStorageAccess = folders.isNotEmpty(),
        onGrantAccess = launchPicker,
        onAction = viewModel::onAction,
        onReadClick = rememberedReadClick,
        // Long-press opens the quick-actions sheet; details live inside it.
        onDetailsClick = rememberedDetailsClick,
        onOpenChapter = onOpenChapter,
        snackbarHost = snackbarHost,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LibraryScreen(
    uiState: LibraryUiState,
    hasStorageAccess: Boolean,
    onGrantAccess: () -> Unit,
    onAction: (LibraryAction) -> Unit,
    onReadClick: (Book) -> Unit,
    onDetailsClick: (Book) -> Unit,
    modifier: Modifier = Modifier,
    onOpenChapter: (bookId: String, href: String) -> Unit = { _, _ -> },
    snackbarHost: SnackbarHostState = remember { SnackbarHostState() },
) {
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    // Only the launching card registers a shared cover: tracking every card
    // costs a shared-transition overlay per scroll frame. Launchers are
    // remembered so grid item lambdas survive recomposition memoization.
    var launchingId by remember { mutableStateOf<String?>(null) }
    val launchRead: (Book) -> Unit = remember(onReadClick) {
        { book ->
            launchingId = book.id
            onReadClick(book)
        }
    }
    Scaffold(
        topBar = {
            IridiumCollapsingTopBar(
                title = stringResource(R.string.library_title),
                scrollBehavior = scrollBehavior,
                actions = {
                    LibraryFilterAction(
                        filterActive = uiState.query.hasActiveFilters(),
                        onFilterClick = { onAction(LibraryAction.OpenFilter) },
                    )
                },
                modifier = Modifier.testTag(LibraryChromeTestTags.TopBar),
            )
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHost,
                modifier = Modifier.testTag("librarySnackbar"),
            )
        },
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0),
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    ) { padding ->
        Surface(Modifier.fillMaxSize().padding(padding)) {
            IridiumContentWell {
                LibraryContent(
                    state = uiState,
                    hasStorageAccess = hasStorageAccess,
                    onGrantAccess = onGrantAccess,
                    onAction = onAction,
                    onReadClick = launchRead,
                    onDetailsClick = onDetailsClick,
                    onOpenChapter = onOpenChapter,
                    launchingId = launchingId,
                )
            }
            if (uiState.filterOpen) {
                LibrarySortFilterSheet(
                    display = uiState.display,
                    onAction = onAction,
                )
            }
            val menuBook = uiState.menuBook
            if (menuBook != null) {
                LibraryMenuSheet(
                    book = menuBook,
                    deleteConfirm = uiState.menuDeleteConfirm,
                    onAction = onAction,
                    onReadClick = { id ->
                        uiState.books.firstOrNull { it.id == id }?.let(launchRead)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryContent(
    state: LibraryUiState,
    hasStorageAccess: Boolean,
    onGrantAccess: () -> Unit,
    onAction: (LibraryAction) -> Unit,
    onReadClick: (Book) -> Unit,
    onDetailsClick: (Book) -> Unit,
    onOpenChapter: (bookId: String, href: String) -> Unit,
    launchingId: String?,
    modifier: Modifier = Modifier,
) {
    val books = state.books
    val query = state.query
    val indexProgress = state.indexProgress
    val contentHits = state.contentHits
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val context = LocalContext.current
    val sizeTag = if (state.display.displayMode == LibraryDisplayMode.LIST) "row" else "grid"
    // Reset to top when the filter, the search text, or the full-text
    // hits change: a new search must open at the top of its results, not
    // at whatever shelf position the grid was scrolled to. The hits key
    // matters because hits stream in after typing and are prepended
    // above the books — without it the grid stays anchored to the first
    // book item and the viewport ends up carried down the hit list.
    // Guarded on an actual change so the scroll never fires on initial
    // composition before first layout.
    var previousFilter by remember { mutableStateOf(query.filter) }
    var previousText by remember { mutableStateOf(query.text) }
    var previousHits by remember { mutableStateOf(contentHits) }
    LaunchedEffect(query.filter, query.text, contentHits) {
        if (query.filter != previousFilter ||
            query.text != previousText ||
            contentHits != previousHits
        ) {
            previousFilter = query.filter
            previousText = query.text
            previousHits = contentHits
            gridState.scrollToItem(0)
        }
    }
    // Warm initial viewport + upcoming cover bitmaps into Coil's memory cache.
    LaunchedEffect(books, sizeTag) {
        val initialEnd = minOf(12, books.size)
        for (i in 0 until initialEnd) {
            val book = books[i]
            prefetchBookCover(
                context = context,
                coverPath = book.coverPath,
                version = book.sourceModified,
                sizeTag = sizeTag,
            )
        }
    }
    LaunchedEffect(books, sizeTag, gridState) {
        snapshotFlow {
            gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        }
            .distinctUntilChanged()
            .collect { lastVisible ->
                val start = (lastVisible + 1).coerceAtLeast(0)
                val end = (start + 6).coerceAtMost(books.size)
                for (i in start until end) {
                    val book = books[i]
                    prefetchBookCover(
                        context = context,
                        coverPath = book.coverPath,
                        version = book.sourceModified,
                        sizeTag = sizeTag,
                    )
                }
            }
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics { testTagsAsResourceId = true },
    ) {
        Column(Modifier.fillMaxSize()) {
            // Thin determinate bar: scanning never hides the books already on
            // screen, and large rescans never read as a stuck spinner.
            val progress = indexProgress
            if (progress != null && progress.total > 0) {
                IridiumProgressBar(
                    progress = {
                        progress.done.coerceAtMost(progress.total).toFloat() / progress.total
                    },
                    animated = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            BoxWithConstraints(
                modifier = Modifier.weight(1f).fillMaxSize(),
            ) {
                val horizontalPadding = when {
                    maxWidth >= 640.dp -> 24.dp
                    maxWidth >= 400.dp -> 20.dp
                    else -> 16.dp
                }
                val gridSpacing = when {
                    maxWidth >= 640.dp -> 16.dp
                    maxWidth >= 400.dp -> 14.dp
                    else -> 12.dp
                }
                if (books.isEmpty()) {
                    if (state.ready) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 76.dp)
                                .padding(horizontal = horizontalPadding),
                        ) {
                            LibraryEmptyState(
                                searching = query.text.isNotBlank(),
                                hasStorageAccess = hasStorageAccess,
                                onRescan = { onAction(LibraryAction.Rescan) },
                                onGrantAccess = onGrantAccess,
                            )
                        }
                    } else {
                        Box(Modifier.fillMaxSize())
                    }
                } else {
                    val display = state.display
                    val columns = LibraryDisplay.normalizeGridColumns(display.gridColumns)
                    val adaptiveMinSize = when (display.displayMode) {
                        LibraryDisplayMode.COVER_ONLY -> when {
                            maxWidth >= 640.dp -> 148.dp
                            maxWidth >= 400.dp -> 124.dp
                            else -> 108.dp
                        }
                        LibraryDisplayMode.COMFORTABLE -> when {
                            maxWidth >= 640.dp -> 184.dp
                            maxWidth >= 400.dp -> 168.dp
                            else -> 152.dp
                        }
                        else -> when {
                            maxWidth >= 640.dp -> 156.dp
                            maxWidth >= 400.dp -> 136.dp
                            else -> 116.dp
                        }
                    }
                    LazyVerticalGrid(
                        columns = when {
                            display.displayMode == LibraryDisplayMode.LIST -> GridCells.Fixed(1)
                            columns == LibraryDisplay.AUTO_GRID_COLUMNS -> GridCells.Adaptive(minSize = adaptiveMinSize)
                            else -> GridCells.Fixed(columns)
                        },
                        state = gridState,
                        contentPadding = PaddingValues(
                            start = horizontalPadding,
                            top = 76.dp,
                            end = horizontalPadding,
                            bottom = 176.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(gridSpacing),
                        horizontalArrangement = Arrangement.spacedBy(gridSpacing),
                        modifier = Modifier.fillMaxSize().testTag(LibraryTestTags.Grid),
                    ) {
                        // Full-text matches sit above the shelf results: when the
                        // user typed a word they are usually looking inside books.
                        if (contentHits.isNotEmpty()) {
                            item(
                                key = "hitsHeader",
                                span = { GridItemSpan(maxLineSpan) },
                                contentType = "hitsHeader",
                            ) {
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.library_content_hits,
                                        contentHits.size,
                                        contentHits.size,
                                    ),
                                    style = IridiumEmphasized.titleMedium,
                                    modifier = Modifier
                                        .padding(top = 8.dp, bottom = 4.dp)
                                        .semantics { heading() }
                                        .testTag(LibraryChromeTestTags.ContentHitsHeader),
                                )
                            }
                            items(
                                contentHits,
                                key = { "${it.bookId}#${it.href}" },
                                span = { GridItemSpan(maxLineSpan) },
                                contentType = { "hit" },
                            ) { hit ->
                                ContentHitRow(
                                    hit = hit,
                                    onClick = { onOpenChapter(hit.bookId, hit.href) },
                                )
                            }
                        }
                        items(
                            books,
                            key = { it.id },
                            contentType = { book ->
                                // Stable across progress writes: only layout-affecting
                                // state (display mode + error) changes type.
                                // Progress/error badges render inside the card.
                                if (book.error != null) 1 else 0
                            },
                        ) { book ->
                            val cardSharedCover = launchingId == book.id
                            when (display.displayMode) {
                                LibraryDisplayMode.COMFORTABLE -> ComfortableBookCard(
                                    book = book,
                                    onRead = onReadClick,
                                    onDetails = onDetailsClick,
                                    sharedCover = cardSharedCover,
                                )
                                LibraryDisplayMode.COVER_ONLY -> CoverOnlyBookCard(
                                    book = book,
                                    onRead = onReadClick,
                                    onDetails = onDetailsClick,
                                    sharedCover = cardSharedCover,
                                )
                                LibraryDisplayMode.LIST -> BookListRow(
                                    book = book,
                                    onRead = onReadClick,
                                    onDetails = onDetailsClick,
                                )
                                LibraryDisplayMode.COMPACT -> BookCard(
                                    book = book,
                                    onRead = onReadClick,
                                    onDetails = onDetailsClick,
                                    sharedCover = cardSharedCover,
                                )
                            }
                        }
                    }
                }
            }
        }
        // Floating search island: isolated in its own scope so scroll-state
        // color/elevation animations never recompose the grid below.
        LibrarySearchIslandOverlay(
            gridState = gridState,
            queryText = query.text,
            onTextChange = { onAction(LibraryAction.SearchTextChanged(it)) },
        )
    }
}

@Composable
private fun LibrarySearchIslandOverlay(
    gridState: LazyGridState,
    queryText: String,
    onTextChange: (String) -> Unit,
) {
    val scrolled by remember(gridState) {
        derivedStateOf {
            gridState.firstVisibleItemIndex > 0 ||
                gridState.firstVisibleItemScrollOffset > 0
        }
    }
    val expressiveMotion = LocalExpressiveMotionEnabled.current
    val islandColor by animateColorAsState(
        targetValue = if (scrolled) {
            MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = if (expressiveMotion) IridiumMotion.defaultEffectsSpec() else snap(),
        label = "searchIslandColor",
    )
    val islandElevation by animateDpAsState(
        targetValue = if (scrolled) 6.dp else 0.dp,
        animationSpec = if (expressiveMotion) IridiumMotion.defaultSpatialSpec() else snap(),
        label = "searchIslandElevation",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    ) {
        LibrarySearchIsland(
            text = queryText,
            onTextChange = onTextChange,
            placeholder = stringResource(R.string.library_search_label),
            containerColor = islandColor,
            shadowElevation = islandElevation,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )
    }
}

@Composable
private fun LibraryEmptyState(
    searching: Boolean,
    hasStorageAccess: Boolean,
    onRescan: () -> Unit,
    onGrantAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Without full-storage access a scan is a dead end: offer the grant.
    // Otherwise offer a rescan (new files may have landed since launch).
    val grant = !searching && !hasStorageAccess
    IridiumEmptyState(
        icon = IridiumIcons.MenuBook,
        title = if (searching) {
            stringResource(R.string.library_empty_search_title)
        } else {
            stringResource(R.string.library_empty_title)
        },
        body = if (searching) {
            stringResource(R.string.library_empty_search_body)
        } else {
            stringResource(R.string.library_empty_body)
        },
        actionLabel = if (grant) {
            stringResource(R.string.library_grant_access)
        } else {
            stringResource(R.string.library_rescan)
        },
        onAction = if (grant) onGrantAccess else onRescan,
        modifier = modifier,
        bottomPadding = 112.dp,
    )
}

/** One full-text match: book, chapter, and the sentence around the hit. */
@Composable
private fun ContentHitRow(
    hit: ContentHit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(
                text = hit.bookTitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = hit.chapterTitle,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = hit.snippet,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
