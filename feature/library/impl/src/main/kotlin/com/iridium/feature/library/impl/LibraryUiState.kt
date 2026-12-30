package com.iridium.feature.library.impl

import androidx.compose.runtime.Immutable
import com.iridium.core.data.ContentHit
import com.iridium.core.model.Book
import com.iridium.core.model.LibraryFilter
import com.iridium.core.model.LibraryQuery
import com.iridium.core.model.LibrarySortOrder
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * No blocking Loading state: Room is local and emits its first list almost
 * immediately, so the grid renders straight from an empty list and fills in
 * as rows arrive. Scanning surfaces as a thin progress bar, never a spinner
 * that hides content the user already has.
 */
@Immutable
data class LibraryUiState(
    val books: ImmutableList<Book>,
    val query: LibraryQuery,
    val filterOpen: Boolean,
    /** Determinate scan progress (done/total); null when idle. */
    val indexProgress: IndexProgress? = null,
    /** Full-text matches for the current query, newest-first. */
    val contentHits: ImmutableList<ContentHit> = persistentListOf(),
    /** Persisted display options (card density, grid width). */
    val display: com.iridium.core.model.LibraryDisplay =
        com.iridium.core.model.LibraryDisplay(),
    /** Open quick-actions sheet's book (retained, not re-looked-up, so
     * filtering while the sheet is open cannot dismiss it); null when closed. */
    val menuBook: Book? = null,
    /** True while the menu's remove-confirm dialog is showing. */
    val menuDeleteConfirm: Boolean = false,
    /** True once Room has emitted the initial cached shelf snapshot. */
    val ready: Boolean = true,
    /** Display names of linked folders whose access grant is gone. */
    val deadFolderNames: ImmutableList<String> = persistentListOf(),
    /** True while the lost-access warning should show. */
    val showDeadFoldersDialog: Boolean = false,
) {
    val isEmpty: Boolean get() = books.isEmpty()
}

/** Determinate scan progress forwarded from the index callback. */
data class IndexProgress(val done: Int, val total: Int)

sealed interface LibraryAction {
    data class SearchTextChanged(val text: String) : LibraryAction
    data class SortSelected(val sort: LibrarySortOrder) : LibraryAction
    data class FilterSelected(val filter: LibraryFilter) : LibraryAction
    data class ToggleHideErrors(val hide: Boolean) : LibraryAction
    data object OpenFilter : LibraryAction
    data object CloseFilter : LibraryAction
    data class DisplayModeSelected(val mode: com.iridium.core.model.LibraryDisplayMode) : LibraryAction
    data class GridColumnsSelected(val columns: Int) : LibraryAction
    data object Rescan : LibraryAction

    /** Remembers the current dead set so its warning does not repeat. */
    data object DismissDeadFolders : LibraryAction

    /** Links one SAF folder for library scans. */
    data class AddLinkedFolder(val uri: String) : LibraryAction


    /** Unlinks a book (the user's original file is never touched). */
    data class RemoveBook(val bookId: String) : LibraryAction

    /** Opens the long-press quick-actions sheet for a book. */
    data class OpenMenu(val bookId: String) : LibraryAction

    /** Closes the quick-actions sheet and any confirm dialog. */
    data object CloseMenu : LibraryAction

    /** Toggles the bookmark flag of the book in the open menu. */
    data object ToggleMenuBookmark : LibraryAction

    /** Shows the remove-confirm dialog inside the open menu. */
    data object OpenMenuDelete : LibraryAction

    /** Confirms removal of the book in the open menu. */
    data object ConfirmMenuDelete : LibraryAction
}

/** One-shot library messages; the UI maps each to localized copy. */
sealed interface LibraryMessage {
    data class IndexFailed(val failed: Int) : LibraryMessage
    data object ScanFailed : LibraryMessage
    data object DeleteFailed : LibraryMessage
}
