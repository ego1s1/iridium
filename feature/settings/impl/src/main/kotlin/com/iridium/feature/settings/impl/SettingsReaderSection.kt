package com.iridium.feature.settings.impl

import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.iridium.core.designsystem.IridiumIcons
import com.iridium.core.designsystem.IridiumSectionCard
import com.iridium.core.designsystem.IridiumSettingSwitch
import com.iridium.core.designsystem.IridiumSliderRow

/** Public tab content for the main viewport. */
@Composable
internal fun ReaderSection(
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
) {
    IridiumSectionCard(
        title = stringResource(R.string.settings_card_reading),
        icon = IridiumIcons.Tune,
    ) {
        IridiumSliderRow(
            label = stringResource(R.string.settings_reading_font_size),
            value = state.reader.fontScale,
            valueRange = 0.5f..2.5f,
            valueText = "${(state.reader.fontScale * 100).toInt()}%",
            onValueChange = { onAction(SettingsAction.SetFontSize(it)) },
        )
        IridiumSliderRow(
            label = stringResource(R.string.settings_reading_margins),
            value = state.reader.pageMargins,
            valueRange = 0.5f..3.0f,
            valueText = String.format(
                java.util.Locale.US,
                "%.1fx",
                state.reader.pageMargins,
            ),
            onValueChange = { onAction(SettingsAction.SetMargins(it)) },
        )
        IridiumSliderRow(
            label = stringResource(R.string.settings_reading_line_height),
            value = state.reader.lineHeight,
            valueRange = 1.0f..2.5f,
            valueText = String.format(
                java.util.Locale.US,
                "%.2f",
                state.reader.lineHeight,
            ),
            onValueChange = { onAction(SettingsAction.SetLineHeight(it)) },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        IridiumSettingSwitch(
            title = stringResource(R.string.settings_reading_keep_screen_on),
            checked = state.reader.keepScreenOn,
            onCheckedChange = { onAction(SettingsAction.SetKeepScreenOn(it)) },
        )
        IridiumSettingSwitch(
            title = stringResource(R.string.settings_reading_volume_keys),
            checked = state.reader.volumeKeys,
            onCheckedChange = { onAction(SettingsAction.SetVolumeKeys(it)) },
        )
    }
}
