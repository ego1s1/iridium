package com.iridium.feature.settings.impl

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.iridium.core.designsystem.IridiumChoiceGroup
import com.iridium.core.designsystem.IridiumChoiceOption
import com.iridium.core.designsystem.IridiumEmphasized
import com.iridium.core.designsystem.IridiumIcons
import com.iridium.core.designsystem.IridiumSectionCard
import com.iridium.core.designsystem.IridiumSettingSwitch
import com.iridium.core.designsystem.SchemePickerRow
import com.iridium.core.model.MotionStyle
import com.iridium.core.model.ThemeMode

/** Public tab content for the main viewport. */
@Composable
internal fun AppearanceSection(
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
) {
    IridiumSectionCard(
        title = stringResource(R.string.settings_card_appearance),
        icon = IridiumIcons.Palette,
    ) {
        OptionLabel(stringResource(R.string.settings_theme))
        val themeModes = listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK)
        val themeOptions = listOf(
            IridiumChoiceOption(
                label = stringResource(R.string.settings_theme_system),
                icon = IridiumIcons.Contrast,
            ),
            IridiumChoiceOption(
                label = stringResource(R.string.settings_theme_light),
                icon = IridiumIcons.LightMode,
            ),
            IridiumChoiceOption(
                label = stringResource(R.string.settings_theme_dark),
                icon = IridiumIcons.DarkMode,
            ),
        )
        IridiumChoiceGroup(
            options = themeOptions,
            selectedIndex = themeModes.indexOf(state.theme.mode).coerceAtLeast(0),
            onSelect = { index -> onAction(SettingsAction.SetThemeMode(themeModes[index])) },
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        IridiumSettingSwitch(
            title = stringResource(R.string.settings_wallpaper_title),
            subtitle = stringResource(R.string.settings_wallpaper_subtitle),
            checked = state.theme.dynamicColor,
            onCheckedChange = { onAction(SettingsAction.SetDynamicColor(it)) },
            icon = IridiumIcons.Palette,
        )
        IridiumSettingSwitch(
            title = stringResource(R.string.settings_haptics_title),
            subtitle = stringResource(R.string.settings_haptics_subtitle),
            checked = state.theme.hapticsEnabled,
            onCheckedChange = { onAction(SettingsAction.SetHapticsEnabled(it)) },
            icon = IridiumIcons.Vibration,
        )
        IridiumSettingSwitch(
            title = stringResource(R.string.settings_amoled_title),
            subtitle = stringResource(R.string.settings_amoled_subtitle),
            checked = state.theme.amoled,
            onCheckedChange = { onAction(SettingsAction.SetAmoled(it)) },
            icon = IridiumIcons.DarkMode,
            // Pure black only reads on a dark canvas: explicit LIGHT
            // never allows it; SYSTEM follows the system theme.
            enabled = state.theme.mode == ThemeMode.DARK ||
                (state.theme.mode == ThemeMode.SYSTEM && isSystemInDarkTheme()),
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        OptionLabel(stringResource(R.string.settings_colors))
        SchemePickerRow(
            theme = state.theme,
            onDynamic = { onAction(SettingsAction.SetDynamicColor(true)) },
            onScheme = { onAction(SettingsAction.SetColorScheme(it)) },
        )
    }
    IridiumSectionCard(
        title = stringResource(R.string.settings_card_motion),
        icon = IridiumIcons.Animation,
    ) {
        val motionStyles = listOf(MotionStyle.EXPRESSIVE, MotionStyle.CALM)
        val motionOptions = listOf(
            IridiumChoiceOption(
                label = stringResource(R.string.settings_motion_expressive),
                icon = IridiumIcons.Animation,
            ),
            IridiumChoiceOption(
                label = stringResource(R.string.settings_motion_calm),
                icon = IridiumIcons.Spa,
            ),
        )
        IridiumChoiceGroup(
            options = motionOptions,
            selectedIndex = motionStyles.indexOf(state.motionStyle).coerceAtLeast(0),
            onSelect = { index -> onAction(SettingsAction.SetMotionStyle(motionStyles[index])) },
        )
        Spacer(Modifier.height(2.dp))
        Text(
            stringResource(R.string.settings_motion_caption),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Small section label inside a card, heading-marked for accessibility. */
@Composable
internal fun OptionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = IridiumEmphasized.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.semantics { heading() },
    )
}
