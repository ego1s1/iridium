package com.iridium.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.iridium.core.designsystem.IridiumEmphasized
import com.iridium.core.designsystem.IridiumHaptic
import com.iridium.core.designsystem.IridiumIcons
import com.iridium.core.designsystem.IridiumMotion
import com.iridium.core.designsystem.LocalExpressiveMotionEnabled
import com.iridium.core.designsystem.rememberIridiumHaptics

/**
 * The floating navigator: Library, Stats and Settings destinations with a
 * selected pill that carries icon + label while idle tabs are bare icons.
 * Tab state lives in [MainScreen]; every tap delegates out.
 */
@Composable
internal fun MainNavigator(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val expressiveMotion = LocalExpressiveMotionEnabled.current
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp,
        shadowElevation = 6.dp,
        modifier = modifier
            .animateContentSize(
                animationSpec = if (expressiveMotion) {
                    IridiumMotion.fastSpatialSpec()
                } else {
                    IridiumMotion.calmFadeSpec()
                },
            )
            .testTag(MainTestTags.Navigator),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .padding(4.dp)
                .selectableGroup(),
        ) {
            NavDestination(
                selected = selectedTab == 0,
                onClick = { onSelectTab(0) },
                icon = IridiumIcons.MenuBook,
                label = stringResource(R.string.main_tab_library),
                contentDescription = stringResource(R.string.main_tab_library),
                testTag = MainTestTags.LibraryTab,
            )
            NavDestination(
                selected = selectedTab == 1,
                onClick = { onSelectTab(1) },
                icon = IridiumIcons.BarChart,
                label = stringResource(R.string.main_tab_stats),
                contentDescription = stringResource(R.string.main_tab_stats),
                testTag = MainTestTags.StatsTab,
            )
            NavDestination(
                selected = selectedTab == 2,
                onClick = { onSelectTab(2) },
                icon = IridiumIcons.Settings,
                label = stringResource(R.string.main_tab_settings),
                contentDescription = stringResource(R.string.main_tab_settings),
                testTag = MainTestTags.SettingsTab,
            )
        }
    }
}

/** Standalone resume action: a 56dp circle riding beside the navigator. */
@Composable
internal fun ResumeButton(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberIridiumHaptics()
    Surface(
        onClick = {
            haptics(IridiumHaptic.PrimaryAction)
            onClick()
        },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        tonalElevation = 0.dp,
        shadowElevation = 3.dp,
        modifier = modifier.size(56.dp).testTag(MainTestTags.ResumeAction),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = IridiumIcons.Play,
                contentDescription = stringResource(R.string.main_resume_action, title),
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NavDestination(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
    contentDescription: String,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val expressiveMotion = LocalExpressiveMotionEnabled.current
    val container by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            Color.Transparent
        },
        animationSpec = if (expressiveMotion) {
            IridiumMotion.defaultEffectsSpec()
        } else {
            IridiumMotion.calmFadeSpec()
        },
        label = "navPillContainer",
    )
    val content by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = if (expressiveMotion) {
            IridiumMotion.defaultEffectsSpec()
        } else {
            IridiumMotion.calmFadeSpec()
        },
        label = "navPillContent",
    )
    val haptics = rememberIridiumHaptics()
    TooltipBox(
        positionProvider = androidx.compose.material3.TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .clip(CircleShape)
                .background(container, CircleShape)
                .clickable(
                    onClick = {
                        haptics(IridiumHaptic.Select)
                        onClick()
                    },
                    role = Role.Tab,
                )
                .semantics { this.selected = selected }
                .testTag(testTag)
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp),
        ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = if (selected) null else contentDescription,
                tint = content,
                modifier = Modifier.size(20.dp),
            )
            AnimatedVisibility(
                visible = selected,
                enter = if (expressiveMotion) {
                    fadeIn(animationSpec = IridiumMotion.defaultEffectsSpec()) +
                        expandHorizontally(animationSpec = IridiumMotion.fastSpatialSpec())
                } else {
                    fadeIn(animationSpec = IridiumMotion.calmFadeSpec())
                },
                exit = if (expressiveMotion) {
                    fadeOut(animationSpec = IridiumMotion.defaultEffectsSpec()) +
                        shrinkHorizontally(animationSpec = IridiumMotion.fastSpatialSpec())
                } else {
                    fadeOut(animationSpec = IridiumMotion.calmFadeSpec())
                },
            ) {
                Text(
                    text = label,
                    style = IridiumEmphasized.labelLarge,
                    color = content,
                    maxLines = 1,
                )
            }
        }
    }
}
}


