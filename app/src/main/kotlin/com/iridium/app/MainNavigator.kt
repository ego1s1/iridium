package com.iridium.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.FloatingToolbarExitDirection
import androidx.compose.material3.FloatingToolbarScrollBehavior
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonColors
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iridium.core.designsystem.IridiumHaptic
import com.iridium.core.designsystem.IridiumIcons
import com.iridium.core.designsystem.IridiumMotion
import com.iridium.core.designsystem.LocalExpressiveMotionEnabled
import com.iridium.core.designsystem.rememberIridiumHaptics

/**
 * Floating navigator: a vibrant [HorizontalFloatingToolbar] carrying the three
 * destinations as pill [ToggleButton]s — the selected tab swaps to its filled
 * icon and expands to reveal its label, idle tabs stay bare outlined icons.
 * Tab state lives in [MainScreen]; every tap delegates out.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MainNavigator(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    scrollBehavior: FloatingToolbarScrollBehavior = FloatingToolbarDefaults.exitAlwaysScrollBehavior(
        FloatingToolbarExitDirection.Bottom,
    ),
) {
    val surfaceContainerHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
    val onSecondaryContainer = MaterialTheme.colorScheme.onSecondaryContainer
    val expressive = LocalExpressiveMotionEnabled.current
    val motionScheme = MaterialTheme.motionScheme
    val toggleButtonColors = toggleColors(
        container = surfaceContainerHigh,
        content = onSurfaceVariant,
        checkedContainer = secondaryContainer,
        checkedContent = onSecondaryContainer,
    )
    val navExpandSpec: () -> FiniteAnimationSpec<IntSize> =
        { if (expressive) motionScheme.defaultSpatialSpec() else IridiumMotion.calmFadeSpec() }

    HorizontalFloatingToolbar(
        expanded = true,
        scrollBehavior = scrollBehavior,
        colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
            toolbarContainerColor = surfaceContainerHigh,
        ),
        contentPadding = if (compact) PaddingValues(5.dp) else FloatingToolbarDefaults.ContentPadding,
        modifier = modifier
            .then(if (compact) Modifier.height(62.dp) else Modifier)
            .testTag(MainTestTags.Navigator),
    ) {
        NavDestination(
            selected = selectedTab == 0,
            onClick = { onSelectTab(0) },
            outlinedIcon = IridiumIcons.MenuBookOutlined,
            filledIcon = IridiumIcons.MenuBook,
            label = stringResource(R.string.main_tab_library),
            testTag = MainTestTags.LibraryTab,
            colors = toggleButtonColors,
            expandSpec = navExpandSpec,
            compact = compact,
        )
        NavDestination(
            selected = selectedTab == 1,
            onClick = { onSelectTab(1) },
            outlinedIcon = IridiumIcons.BarChartOutlined,
            filledIcon = IridiumIcons.BarChart,
            label = stringResource(R.string.main_tab_stats),
            testTag = MainTestTags.StatsTab,
            colors = toggleButtonColors,
            expandSpec = navExpandSpec,
            compact = compact,
        )
        NavDestination(
            selected = selectedTab == 2,
            onClick = { onSelectTab(2) },
            outlinedIcon = IridiumIcons.SettingsOutlined,
            filledIcon = IridiumIcons.Settings,
            label = stringResource(R.string.main_tab_settings),
            testTag = MainTestTags.SettingsTab,
            colors = toggleButtonColors,
            expandSpec = navExpandSpec,
            compact = compact,
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
private fun toggleColors(
    container: Color,
    content: Color,
    checkedContainer: Color,
    checkedContent: Color,
): ToggleButtonColors = ToggleButtonDefaults.toggleButtonColors(
    containerColor = container,
    contentColor = content,
    checkedContainerColor = checkedContainer,
    checkedContentColor = checkedContent,
)

/**
 * One destination: a circular [ToggleButton] that crossfades outlined↔filled on
 * selection and expands to reveal its label, wrapped in a tooltip so icon-only
 * tabs stay discoverable.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NavDestination(
    selected: Boolean,
    onClick: () -> Unit,
    outlinedIcon: ImageVector,
    filledIcon: ImageVector,
    label: String,
    testTag: String,
    colors: ToggleButtonColors,
    expandSpec: () -> FiniteAnimationSpec<IntSize>,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberIridiumHaptics()
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        ToggleButton(
            checked = selected,
            onCheckedChange = {
                haptics(IridiumHaptic.Select)
                onClick()
            },
            colors = colors,
            shapes = ToggleButtonDefaults.shapes(CircleShape, CircleShape, CircleShape),
            contentPadding = if (compact) {
                PaddingValues(0.dp)
            } else {
                ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight)
            },
            modifier = modifier
                .then(if (compact) Modifier.size(52.dp) else Modifier.height(60.dp))
                .testTag(testTag)
                .semantics { this.selected = selected },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val expressive = LocalExpressiveMotionEnabled.current
                Crossfade(
                    targetState = selected,
                    animationSpec = if (expressive) IridiumMotion.defaultEffectsSpec() else IridiumMotion.calmFadeSpec(),
                    label = "navIcon",
                ) { isSelected ->
                    if (isSelected) {
                        Icon(
                            filledIcon,
                            contentDescription = label,
                            modifier = Modifier.size(26.dp),
                        )
                    } else {
                        Icon(
                            outlinedIcon,
                            contentDescription = label,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
                AnimatedVisibility(
                    visible = selected && !compact,
                    enter = expandHorizontally(animationSpec = expandSpec()),
                    exit = shrinkHorizontally(animationSpec = expandSpec()),
                ) {
                    Text(
                        text = label,
                        fontSize = 16.sp,
                        lineHeight = 24.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.padding(start = ButtonDefaults.IconSpacing),
                    )
                }
            }
        }
    }
}

/** Standalone resume action beside the navigator. */
@Composable
internal fun ResumeButton(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val haptics = rememberIridiumHaptics()
    val buttonSize = if (compact) 52.dp else 60.dp
    Surface(
        onClick = {
            haptics(IridiumHaptic.PrimaryAction)
            onClick()
        },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        tonalElevation = 0.dp,
        shadowElevation = 3.dp,
        modifier = modifier
            .size(buttonSize)
            .testTag(MainTestTags.ResumeAction),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(buttonSize),
        ) {
            Icon(
                imageVector = IridiumIcons.Play,
                contentDescription = stringResource(R.string.main_resume_action, title),
                modifier = Modifier.size(26.dp),
            )
        }
    }
}
