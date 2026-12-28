package com.iridium.feature.library.impl

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.iridium.core.designsystem.IridiumChoiceGroup
import com.iridium.core.designsystem.IridiumChoiceOption
import com.iridium.core.designsystem.IridiumSettingSwitch
import com.iridium.core.designsystem.IridiumSheet
import com.iridium.core.model.LibraryDisplay
import com.iridium.core.model.LibraryDisplayMode
import com.iridium.core.model.LibrarySortOrder

private val SheetHorizontalInset = 20.dp

/** Sort/display sheet: choice groups + hide-errors switch with edge-to-edge scrolling rows. */
@Composable
internal fun LibrarySortFilterSheet(
    display: LibraryDisplay,
    onAction: (LibraryAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    IridiumSheet(
        onDismiss = { onAction(LibraryAction.CloseFilter) },
        skipPartiallyExpanded = true,
        modifier = modifier.testTag(LibraryTestTags.SortFilterSheet),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(top = 4.dp, bottom = 20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SheetSectionLabel(stringResource(R.string.library_sheet_filter))
                LibraryQuickFilters(
                    selected = display.filter,
                    onSelect = { onAction(LibraryAction.FilterSelected(it)) },
                    contentPadding = PaddingValues(horizontal = SheetHorizontalInset),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SheetSectionLabel(stringResource(R.string.library_sheet_sort_by))
                IridiumChoiceGroup(
                    options = LibrarySortOrder.entries.map {
                        IridiumChoiceOption(sortLabel(it))
                    },
                    selectedIndex = LibrarySortOrder.entries.indexOf(display.sortOrder),
                    onSelect = { onAction(LibraryAction.SortSelected(LibrarySortOrder.entries[it])) },
                    fillWidth = false,
                    contentPadding = PaddingValues(horizontal = SheetHorizontalInset),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SheetSectionLabel(stringResource(R.string.library_sheet_display))
                IridiumChoiceGroup(
                    options = LibraryDisplayMode.entries.map {
                        IridiumChoiceOption(displayModeLabel(it))
                    },
                    selectedIndex = LibraryDisplayMode.entries.indexOf(display.displayMode),
                    onSelect = {
                        onAction(LibraryAction.DisplayModeSelected(LibraryDisplayMode.entries[it]))
                    },
                    fillWidth = false,
                    contentPadding = PaddingValues(horizontal = SheetHorizontalInset),
                )
            }
            if (display.displayMode != LibraryDisplayMode.LIST) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SheetSectionLabel(stringResource(R.string.library_sheet_columns))
                    val columnChoices = listOf(LibraryDisplay.AUTO_GRID_COLUMNS, 2, 3, 4)
                    IridiumChoiceGroup(
                        options = columnChoices.map { columns ->
                            IridiumChoiceOption(
                                if (columns == LibraryDisplay.AUTO_GRID_COLUMNS) {
                                    stringResource(R.string.library_grid_columns_auto)
                                } else {
                                    columns.toString()
                                },
                            )
                        },
                        selectedIndex = columnChoices
                            .indexOf(display.gridColumns)
                            .coerceAtLeast(0),
                        onSelect = {
                            onAction(LibraryAction.GridColumnsSelected(columnChoices[it]))
                        },
                        contentPadding = PaddingValues(horizontal = SheetHorizontalInset),
                    )
                }
            }
            IridiumSettingSwitch(
                title = stringResource(R.string.library_sheet_hide_errors),
                checked = display.hideErrors,
                onCheckedChange = { onAction(LibraryAction.ToggleHideErrors(it)) },
                modifier = Modifier.padding(horizontal = SheetHorizontalInset),
            )
        }
    }
}

@Composable
private fun SheetSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(horizontal = SheetHorizontalInset)
            .semantics { heading() },
    )
}

@Composable
private fun sortLabel(sort: LibrarySortOrder): String = when (sort) {
    LibrarySortOrder.RECENTLY_ADDED -> stringResource(R.string.library_sort_recently_added)
    LibrarySortOrder.RECENTLY_READ -> stringResource(R.string.library_sort_recently_read)
    LibrarySortOrder.TITLE -> stringResource(R.string.library_sort_title)
    LibrarySortOrder.UNFINISHED_FIRST -> stringResource(R.string.library_sort_unfinished_first)
}

@Composable
private fun displayModeLabel(mode: LibraryDisplayMode): String = when (mode) {
    LibraryDisplayMode.COMPACT -> stringResource(R.string.library_display_compact)
    LibraryDisplayMode.COMFORTABLE -> stringResource(R.string.library_display_comfortable)
    LibraryDisplayMode.COVER_ONLY -> stringResource(R.string.library_display_cover_only)
    LibraryDisplayMode.LIST -> stringResource(R.string.library_display_list)
}
