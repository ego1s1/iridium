package com.iridium.core.designsystem

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** One option in a [IridiumChoiceGroup]: label plus an optional leading icon. */
data class IridiumChoiceOption(
    val label: String,
    val icon: ImageVector? = null,
)

/**
 * Expressive single-choice group: connected morphing [ToggleButton] pills —
 * 56dp targets, icon + label content, Flex-emphasized selected label.
 *
 * Weighted full-width layout fits short labels ("System/Light/Dark").
 * Long labels ("Recently added", "Unfinished first") squeeze to stubs, so
 * those call sites pass `fillWidth = false` for a scrollable row where
 * every pill keeps its full text.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IridiumChoiceGroup(
    options: List<IridiumChoiceOption>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    testTagFor: (String) -> String = { it },
    fillWidth: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val haptics = rememberIridiumHaptics()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(if (!fillWidth) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
            .padding(contentPadding),
    ) {
        options.forEachIndexed { index, option ->
            val selected = index == selectedIndex
            ToggleButton(
                checked = selected,
                onCheckedChange = {
                    haptics(IridiumHaptic.Select)
                    onSelect(index)
                },
                shapes = ToggleButtonDefaults.shapes(CircleShape, CircleShape, CircleShape),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                modifier = Modifier
                    .then(if (fillWidth) Modifier.weight(1f) else Modifier)
                    .testTag(testTagFor(option.label))
                    .semantics { this.selected = selected },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (option.icon != null) {
                        Icon(
                            imageVector = option.icon,
                            contentDescription = null,
                        )
                    }
                    Text(
                        text = option.label,
                        style = if (selected) {
                            IridiumEmphasized.labelLarge
                        } else {
                            MaterialTheme.typography.labelLarge
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Expressive single-choice pills for open-ended option counts: same
 * [ToggleButton] language as [IridiumChoiceGroup], but wrapping in a
 * [FlowRow] instead of squeezing into one weighted row.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun IridiumFilterPills(
    options: List<IridiumChoiceOption>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    testTagFor: (Int) -> String = { "filter:$it" },
) {
    val haptics = rememberIridiumHaptics()
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        options.forEachIndexed { index, option ->
            val selected = index == selectedIndex
            ToggleButton(
                checked = selected,
                onCheckedChange = {
                    haptics(IridiumHaptic.Select)
                    onSelect(index)
                },
                shapes = ToggleButtonDefaults.shapes(CircleShape, CircleShape, CircleShape),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(testTagFor(index))
                    .semantics { this.selected = selected },
            ) {
                Text(
                    text = option.label,
                    style = if (selected) {
                        IridiumEmphasized.labelLarge
                    } else {
                        MaterialTheme.typography.labelLarge
                    },
                    maxLines = 1,
                )
            }
        }
    }
}
