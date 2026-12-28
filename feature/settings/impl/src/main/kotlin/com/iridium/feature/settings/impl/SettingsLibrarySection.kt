package com.iridium.feature.settings.impl

import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.iridium.core.designsystem.IridiumSettingSwitch
import com.iridium.core.model.LibrarySortOrder

/** Public tab content for the main viewport. */
@Composable
internal fun LibrarySection(
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
) {
    SettingsSection(
        title = stringResource(R.string.settings_card_library),
    ) {
        OptionLabel(stringResource(R.string.settings_library_sort))
        val sortOrders = listOf(
            LibrarySortOrder.RECENTLY_ADDED,
            LibrarySortOrder.RECENTLY_READ,
            LibrarySortOrder.TITLE,
        )
        val sortOptions = listOf(
            stringResource(R.string.settings_library_added),
            stringResource(R.string.settings_library_read),
            stringResource(R.string.settings_library_title),
        )
        SettingsChoices(
            options = sortOptions,
            selectedIndex = sortOrders.indexOf(state.libraryDisplay.sortOrder).coerceAtLeast(0),
            onSelect = { index -> onAction(SettingsAction.SetSortOrder(sortOrders[index])) },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        IridiumSettingSwitch(
            title = stringResource(R.string.settings_library_hide_errors),
            checked = state.libraryDisplay.hideErrors,
            onCheckedChange = { onAction(SettingsAction.SetHideErrors(it)) },
        )
    }
}
