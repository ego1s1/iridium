package com.iridium.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

/** Grouped settings/content card; the 28dp shape is the expressive default. */
@Composable
fun IridiumSectionCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    border: BorderStroke? = null,
    icon: ImageVector? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = containerColor,
        border = border,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(20.dp),
        ) {
            if (!title.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (icon != null) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Text(
                        text = title,
                        style = IridiumEmphasized.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                }
            }
            content()
        }
    }
}

/**
 * Shared linked-folder card used by both Onboarding and Settings -> Storage:
 * folder icon + human-readable folder label + remove action with warning haptic.
 */
@Composable
fun IridiumLinkedFolderCard(
    label: String,
    removeContentDescription: String,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    removeModifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Icon(
                imageVector = IridiumIcons.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            IridiumIconButton(
                onClick = onRemove,
                haptic = IridiumHaptic.Warning,
                modifier = removeModifier,
            ) {
                Icon(
                    imageVector = IridiumIcons.Close,
                    contentDescription = removeContentDescription,
                )
            }
        }
    }
}

/**
 * Settings row switch: the whole row toggles with switch semantics, so text
 * taps and TalkBack gestures flip the setting — not just the thumb itself.
 */
@Composable
fun IridiumSettingSwitch(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    icon: ImageVector? = null,
    titleStyle: TextStyle = IridiumEmphasized.bodyLarge,
    enabled: Boolean = true,
) {
    val haptics = rememberIridiumHaptics()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 56.dp)
            .padding(vertical = 4.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                onValueChange = { next ->
                    haptics(if (next) IridiumHaptic.ToggleOn else IridiumHaptic.ToggleOff)
                    onCheckedChange(next)
                },
                role = Role.Switch,
            ),
    ) {
        if (icon != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = titleStyle,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            thumbContent = {
                Icon(
                    imageVector = if (checked) IridiumIcons.Check else IridiumIcons.Close,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            },
        )
    }
}

/** Small translucent label used over artwork/reading content (page counter). */
@Composable
fun IridiumScrimPill(
    text: String,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.small,
    contentPadding: PaddingValues = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
    icon: ImageVector? = null,
    textStyle: TextStyle = MaterialTheme.typography.labelSmall,
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.65f),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(contentPadding),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
            if (text.isNotBlank()) {
                Text(
                    text = text,
                    style = textStyle,
                    color = Color.White,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * One expressive setting row: leading icon container, title + subtitle, and
 * a trailing control slot. Click lives on the Surface so test tag and action
 * stay on one node.
 */
@Composable
fun IridiumSettingRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    titleStyle: TextStyle = IridiumEmphasized.bodyLarge,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    iconTint: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    @Composable
    fun RowContent() {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            if (icon != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = if (icon != null) 16.dp else 0.dp),
            ) {
                Text(
                    text = title,
                    style = titleStyle,
                    color = titleColor,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            trailing()
        }
    }
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 72.dp),
    ) {
        RowContent()
    }
}

/**
 * Bottom sheet wrapper. Keeps the experimental ModalBottomSheet API behind
 * one composable so feature code never opts into it directly.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IridiumSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    skipPartiallyExpanded: Boolean = false,
    /**
     * Pins the sheet to this fraction of the screen height while keeping
     * swipe-to-dismiss active. Skipping partial expansion ensures only Hidden
     * and the pinned height exist, so upward drags scroll the content and
     * downward drags at scroll position 0 dismiss the sheet via nested scroll.
     */
    pinnedHeightFraction: Float? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val pinned = pinnedHeightFraction != null
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // A pinned sheet has no taller expanded state to move to; skipping
        // partial expansion leaves only Hidden and the pinned height.
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = skipPartiallyExpanded || pinned),
        // Keep sheet gestures enabled so Material 3's nested scroll lets the
        // inner list scroll first and dismisses on downward drag at the top.
        sheetGesturesEnabled = true,
        shape = MaterialTheme.shapes.topSheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        if (pinnedHeightFraction != null) {
            val containerHeightPx = LocalWindowInfo.current.containerSize.height
            val screenHeight = with(LocalDensity.current) { containerHeightPx.toDp() }
            Column(Modifier.height(screenHeight * pinnedHeightFraction)) { content() }
        } else {
            content()
        }
    }
}
