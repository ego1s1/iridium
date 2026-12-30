package com.iridium.feature.library.impl

import android.os.Build
import android.os.Trace
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iridium.core.data.BooksRepository
import com.iridium.core.data.ContentHit
import com.iridium.core.datastore.IridiumPreferencesDataSource
import com.iridium.core.datastore.SafGrantStore
import com.iridium.core.model.Book
import com.iridium.core.model.LibraryDisplay
import com.iridium.core.model.LibraryQuery
import com.iridium.core.model.resumeTarget
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: BooksRepository,
    private val preferences: IridiumPreferencesDataSource,
    private val grants: SafGrantStore,
    private val launchScanGate: LaunchScanGate = LaunchScanGate(),
) : ViewModel() {

    /**
     * Effective query: persisted display options (sort/filter/errors, survive
     * restarts) overlaid with ephemeral search text (restored across process
     * death via [SavedStateHandle], cleared on full restart).
     */
    private val searchText = MutableStateFlow(
        savedStateHandle.get<String>(KEY_QUERY_TEXT).orEmpty(),
    )
    private val query: StateFlow<LibraryQuery> = combine(
        preferences.libraryDisplay,
        searchText,
        LibraryDisplay::toQuery,
    ).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryQuery(),
    )
    private val menuBook = MutableStateFlow<Book?>(null)
    private val menuDeleteConfirm = MutableStateFlow(false)

    private val filterOpen = MutableStateFlow(false)

    /**
     * Serializes scans: a folder pick is never dropped behind a running scan,
     * and rapid rescan taps queue instead of overlapping index writes. The
     * counter keeps the progress bar up across queued runs.
     */
    private val scanMutex = Mutex()

    private val scanPending = AtomicInteger(0)
    private val scanQueued = AtomicBoolean(false)
    private val indexProgress = MutableStateFlow<IndexProgress?>(null)
    private val contentHits = MutableStateFlow<List<ContentHit>>(emptyList())
    private val _libraryReady = MutableStateFlow(false)
    val libraryReady: StateFlow<Boolean> = _libraryReady
    private val libraryReadyTraceCookie = System.identityHashCode(this)
    private var libraryReadyTraceActive = false

    /**
     * Database subscription query: the text field echoes instantly through
     * [query], but the grid re-queries at most once per typing pause. Empty
     * text passes through with no delay.
     */
    private val dbQuery: Flow<LibraryQuery> = combine(
        preferences.libraryDisplay,
        searchText.debounce { text -> if (text.isEmpty()) 0L else SEARCH_DEBOUNCE_MS },
        LibraryDisplay::toQuery,
    )

    /** One-shot messages (scan failures). A channel, not state. */
    private val messageChannel = Channel<LibraryMessage>(Channel.BUFFERED)
    val messages = messageChannel.receiveAsFlow()

    /** Shared list subscription feeding both the screen and resume candidate. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val books: StateFlow<List<Book>> = dbQuery
        .flatMapLatest { repository.observeLibrary(it) }
        .onEach { _libraryReady.value = true }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList(),
        )

    /**
     * Bumped after a folder pick and after each scan pass. The revoked set
     * otherwise only recomputes on linked-folder changes, so restoring a
     * grant for the same URI string would leave it stale.
     */
    private val folderAccessRefresh = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val revokedFolders: StateFlow<Set<String>> = combine(
        preferences.linkedFolders,
        folderAccessRefresh,
    ) { folders, _ -> folders }
        .mapLatest { folders -> folders - grants.persistedReadUris() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptySet(),
        )

    private val deadFolders: StateFlow<DeadFolders> = combine(
        revokedFolders,
        preferences.warnedDeadFolders,
    ) { dead, warned ->
        DeadFolders(
            names = dead.map(::deadFolderDisplayName).sorted().toImmutableList(),
            show = dead.isNotEmpty() && dead != warned,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = DeadFolders(persistentListOf(), false),
    )

    val uiState: StateFlow<LibraryUiState> = combine(
        combine(
            combine(books, query, ::Shelf),
            combine(filterOpen, _libraryReady, ::Chrome),
            combine(indexProgress, contentHits, ::Indexing),
            preferences.libraryDisplay,
            combine(menuBook, menuDeleteConfirm, ::MenuChrome),
        ) { shelf, chrome, indexing, display, menu ->
            // Refresh the retained snapshot against the live list so the sheet
            // never shows stale progress/bookmarks; fall back to the snapshot so
            // the menu survives filtering the book out of the grid.
            val menuBook = menu.book?.let { retained ->
                shelf.books.firstOrNull { it.id == retained.id } ?: retained
            }
            LibraryUiState(
                books = shelf.books.toImmutableList(),
                query = shelf.query,
                filterOpen = chrome.filterOpen,
                indexProgress = indexing.progress,
                contentHits = indexing.contentHits.toImmutableList(),
                display = display,
                menuBook = menuBook,
                menuDeleteConfirm = menu.deleteConfirm,
                ready = chrome.ready,
            )
        },
        deadFolders,
    ) { state, dead ->
        state.copy(
            deadFolderNames = dead.names,
            showDeadFoldersDialog = dead.show,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = LibraryUiState(
            books = persistentListOf(),
            query = LibraryQuery(),
            filterOpen = false,
            ready = false,
        ),
    )

    /** Most recently touched book; backs a resume affordance in the shell. */
    val resumeTarget: StateFlow<Book?> = books
        .map { list -> list.resumeTarget() }
        .distinctUntilChanged { a, b ->
            a?.id == b?.id && a?.progress == b?.progress && a?.error == b?.error
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    /** SAF folders linked for scans; empty means the grant UI shows. */
    val linkedFolders: StateFlow<Set<String>> = preferences.linkedFolders
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptySet(),
        )

    init {
        beginLibraryReadyTrace()
        // Single non-blocking folder check after the cached shelf is on screen,
        // gated once per process so rotation or returning from the reader
        // never re-scans.
        viewModelScope.launch {
            _libraryReady.first { it }
            if (launchScanGate.claim()) {
                scan()
            }
        }
        // Content search rides the same typed text but its own debounce: FTS
        // is cheap per query, yet we still avoid a query per keystroke.
        viewModelScope.launch {
            searchText
                .debounce { text -> if (text.length < MIN_CONTENT_QUERY) 0L else CONTENT_DEBOUNCE_MS }
                .distinctUntilChanged()
                .collectLatest { text ->
                    contentHits.value = if (text.length < MIN_CONTENT_QUERY) {
                        emptyList()
                    } else {
                        try {
                            repository.searchContent(text)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            emptyList()
                        }
                    }
                }
        }
    }

    /** Ends the readiness span after the first database-backed state is drawn. */
    fun markLibraryReadyFrame() {
        if (libraryReadyTraceActive) {
            Trace.endAsyncSection(LIBRARY_READY_TRACE_SECTION, libraryReadyTraceCookie)
            libraryReadyTraceActive = false
        }
    }

    private fun beginLibraryReadyTrace() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !libraryReadyTraceActive) {
            Trace.beginAsyncSection(LIBRARY_READY_TRACE_SECTION, libraryReadyTraceCookie)
            libraryReadyTraceActive = true
        }
    }

    fun onAction(action: LibraryAction) {
        when (action) {
            is LibraryAction.SearchTextChanged -> {
                searchText.value = action.text
                savedStateHandle[KEY_QUERY_TEXT] = action.text
            }
            is LibraryAction.SortSelected -> updateDisplay { it.copy(sortOrder = action.sort) }
            is LibraryAction.FilterSelected -> updateDisplay { it.copy(filter = action.filter) }
            is LibraryAction.ToggleHideErrors -> updateDisplay { it.copy(hideErrors = action.hide) }
            is LibraryAction.DisplayModeSelected -> updateDisplay { it.copy(displayMode = action.mode) }
            is LibraryAction.GridColumnsSelected -> updateDisplay {
                it.copy(gridColumns = action.columns.coerceIn(2, 4))
            }
            LibraryAction.OpenFilter -> filterOpen.value = true
            LibraryAction.CloseFilter -> filterOpen.value = false
            LibraryAction.Rescan -> scan()
            LibraryAction.DismissDeadFolders -> viewModelScope.launch {
                preferences.setWarnedDeadFolders(revokedFolders.value)
            }
            is LibraryAction.AddLinkedFolder -> viewModelScope.launch {
                preferences.addLinkedFolder(action.uri)
                folderAccessRefresh.update { it + 1 }
                scan()
            }
            is LibraryAction.RemoveBook -> remove(action.bookId)
            is LibraryAction.OpenMenu -> {
                menuBook.value = books.value.firstOrNull { it.id == action.bookId }
                menuDeleteConfirm.value = false
            }
            LibraryAction.CloseMenu -> {
                menuBook.value = null
                menuDeleteConfirm.value = false
            }
            LibraryAction.ToggleMenuBookmark -> {
                val id = menuBook.value?.id ?: return
                viewModelScope.launch { repository.toggleBookmarked(id) }
            }
            LibraryAction.OpenMenuDelete -> menuDeleteConfirm.value = true
            LibraryAction.ConfirmMenuDelete -> {
                val id = menuBook.value?.id ?: return
                menuDeleteConfirm.value = false
                menuBook.value = null
                remove(id)
            }
        }
    }


    /** Ephemeral chrome state kept out of the query/data flows. */
    private data class Chrome(
        val filterOpen: Boolean,
        val ready: Boolean,
    )

    /** Shelf rows plus the query that produced them. */
    private data class Shelf(
        val books: List<Book>,
        val query: LibraryQuery,
    )

    /** Background indexing state: scan progress + full-text hits. */
    private data class Indexing(
        val progress: IndexProgress?,
        val contentHits: List<ContentHit>,
    )

    /** Lost-access warning state: names for the dialog plus its visibility. */
    private data class DeadFolders(
        val names: kotlinx.collections.immutable.ImmutableList<String>,
        val show: Boolean,
    )

    /** Ephemeral menu chrome kept out of the query/data flows. */
    private data class MenuChrome(
        val book: Book?,
        val deleteConfirm: Boolean,
    )

    private fun updateDisplay(transform: (LibraryDisplay) -> LibraryDisplay) {
        viewModelScope.launch { preferences.updateLibraryDisplay(transform) }
    }

    private fun remove(bookId: String) {
        viewModelScope.launch {
            val deleted = repository.removeBook(bookId)
            if (!deleted) {
                messageChannel.send(LibraryMessage.DeleteFailed)
            }
        }
    }

    /**
     * Filesystem scan: re-indexes every EPUB on shared storage in place —
     * nothing is ever copied. A scan during a running scan folds into at
     * most one follow-up run.
     */
    private fun scan() {
        viewModelScope.launch {
            // No linked folders, no scan: running the repository with an
            // empty folder set would read as an empty device and prune the
            // whole library.
            if (preferences.linkedFolders.first().isEmpty()) return@launch
            // Atomic gate (not isLocked-check-then-act): exactly one holder
            // scans; latecomers fold into at most one follow-up run.
            if (!scanMutex.tryLock()) {
                scanQueued.set(true)
                return@launch
            }
            try {
                scanPending.incrementAndGet()
                try {
                    do {
                        scanQueued.set(false)
                        runScan()
                    } while (scanQueued.getAndSet(false))
                } finally {
                    if (scanPending.decrementAndGet() == 0) {
                        indexProgress.value = null
                    }
                }
            } finally {
                scanMutex.unlock()
            }
            // A request that folded in after the loop's final scanQueued check
            // but before the unlock would otherwise be lost. Drain it now the
            // lock is free: tryLock succeeds (re-runs) or a fresh holder owns
            // the run (idempotent queued flag).
            if (scanQueued.getAndSet(false)) scan()
        }
    }

    override fun onCleared() {
        markLibraryReadyFrame()
        super.onCleared()
    }

    /** One filesystem pass, reporting failures to the UI. */
    private suspend fun runScan() {
        // Trace marker for the benchmark harness: the scan is the largest
        // background cost of a launch, and it competes with the first shelf
        // frame, so it needs its own span in a Perfetto/systrace capture.
        android.os.Trace.beginSection("iri.library.scan")
        try {
            val removed = preferences.removedBookPaths.first()
            val report = repository.indexFilesystem(
                removedPaths = removed,
                onProgress = { done, total ->
                    // One event per book used to rebuild the whole shelf
                    // state (a list copy per tick), which is O(n^2) across a
                    // scan. Report sparsely; the last one always reports.
                    if (done == total || done == 1 || done % INDEX_PROGRESS_STRIDE == 0) {
                        indexProgress.value = IndexProgress(done, total)
                    }
                },
            )
            if (report.failed > 0) {
                messageChannel.send(LibraryMessage.IndexFailed(report.failed))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            messageChannel.send(LibraryMessage.ScanFailed)
        } finally {
            android.os.Trace.endSection()
            folderAccessRefresh.update { it + 1 }
        }
    }


    private companion object {
        const val KEY_QUERY_TEXT = "iridium_query_text"
        const val SEARCH_DEBOUNCE_MS = 250L
        /** Books between scan-progress UI updates; the end always reports. */
        const val INDEX_PROGRESS_STRIDE = 8
        const val CONTENT_DEBOUNCE_MS = 300L
        const val LIBRARY_READY_TRACE_SECTION = "iri.library.ready"

        /** Below this, content search would match almost everything. */
        const val MIN_CONTENT_QUERY = 2
    }
}

/** Human label for a SAF tree URI: the folder name after the volume prefix. */
internal fun deadFolderDisplayName(uri: String): String {
    val last = uri.substringAfterLast('/')
    val folder = when {
        last.contains("%3A") -> last.substringAfter("%3A")
        last.contains("%3a") -> last.substringAfter("%3a")
        last.contains(':') -> last.substringAfter(':')
        else -> last
    }
    return runCatching { java.net.URLDecoder.decode(folder, "UTF-8") }.getOrDefault(folder)
}
