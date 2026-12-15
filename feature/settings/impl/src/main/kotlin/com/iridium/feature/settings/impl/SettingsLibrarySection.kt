package com.iridium.feature.settings.impl

import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.iridium.core.designsystem.IridiumChoiceGroup
import com.iridium.core.designsystem.IridiumChoiceOption
import com.iridium.core.designsystem.IridiumIcons
import com.iridium.core.designsystem.IridiumSectionCard
import com.iridium.core.designsystem.IridiumSettingSwitch
import com.iridium.core.model.LibrarySortOrder

/** Public tab content for the main viewport. */
@Composable
internal fun LibrarySection(
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
) {
    IridiumSectionCard(
        title = stringResource(R.string.settings_card_library),
        icon = IridiumIcons.Shelves,
    ) {
        OptionLabel(stringResource(R.string.settings_library_sort))
        val sortOrders = listOf(
            LibrarySortOrder.RECENTLY_ADDED,
            LibrarySortOrder.RECENTLY_READ,
            LibrarySortOrder.TITLE,
        )
        val sortOptions = listOf(
            IridiumChoiceOption(label = stringResource(R.string.settings_library_added)),
            IridiumChoiceOption(label = stringResource(R.string.settings_library_read)),
            IridiumChoiceOption(label = stringResource(R.string.settings_library_title)),
        )
        IridiumChoiceGroup(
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
