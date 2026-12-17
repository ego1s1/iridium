package com.iridium.feature.reader.impl

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iridium.core.designsystem.IridiumAlertDialog
import com.iridium.core.designsystem.IridiumHaptic
import com.iridium.core.designsystem.IridiumIconButton
import com.iridium.core.designsystem.IridiumIcons
import com.iridium.core.designsystem.IridiumPrimaryButton
import com.iridium.core.designsystem.IridiumSheet
import com.iridium.core.designsystem.IridiumTextButton
import com.iridium.core.designsystem.rememberIridiumHaptics
import com.iridium.core.model.Highlight
import com.iridium.core.model.HighlightColor
import com.iridium.core.model.TocEntry

/** Table-of-contents sheet: chapters navigate via Readium locators. */
@Composable
internal fun ReaderTocSheet(
    toc: List<TocEntry>,
    onEntryClick: (TocEntry) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IridiumSheet(onDismiss = onDismiss, modifier = modifier) {
        Text(
            stringResource(R.string.reader_toc_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .semantics { heading() },
        )
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp),
        ) {
            // Index-qualified keys: nav entries often share one file
            // (fragment hrefs resolve to the same path).
            itemsIndexed(toc, key = { index, entry -> "$index:${entry.href}" }) { _, entry ->
                Column(
                    Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onEntryClick(entry) }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    HorizontalDivider(Modifier.padding(top = 10.dp))
                }
            }
        }
    }
}

/** Highlights + notes sheet: color dots, notes, delete. */
@Composable
internal fun ReaderHighlightsSheet(
    highlights: List<Highlight>,
    focusedId: String?,
    onDelete: (String) -> Unit,
    onExport: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IridiumSheet(onDismiss = onDismiss, modifier = modifier) {
        Text(
            pluralStringResource(R.plurals.reader_highlights_title, highlights.size, highlights.size),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .semantics { heading() },
        )
        Spacer(Modifier.height(8.dp))
        if (highlights.isEmpty()) {
            Text(
                stringResource(R.string.reader_highlights_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            Spacer(Modifier.height(24.dp))
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(highlights, key = { it.id }) { highlight ->
                    HighlightRow(
                        highlight = highlight,
                        focused = highlight.id == focusedId,
                        onDelete = { onDelete(highlight.id) },
                    )
                }
            }
        }
        IridiumTextButton(
            onClick = onExport,
            haptic = IridiumHaptic.Select,
            modifier = Modifier.align(Alignment.End).padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            Text(stringResource(R.string.reader_highlights_export))
        }
    }
}

@Composable
private fun HighlightRow(
    highlight: Highlight,
    focused: Boolean,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.Top,
        modifier = modifier.fillMaxWidth()
            .background(
                if (focused) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                } else {
                    Color.Transparent
                },
            )
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Box(
            Modifier.size(16.dp)
                .clip(CircleShape)
                .background(Color(highlightTint(highlight.color)))
                .align(Alignment.CenterVertically),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            highlight.note?.let {
                Text(it, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(2.dp))
            }
            Text(
                text = highlight.selectedText.ifBlank { highlight.href.substringAfterLast('/') },
                style = if (highlight.note == null) {
                    MaterialTheme.typography.bodyLarge
                } else {
                    MaterialTheme.typography.bodySmall
                },
                color = if (highlight.note == null) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IridiumIconButton(onClick = onDelete, haptic = IridiumHaptic.Warning) {
            Icon(IridiumIcons.Delete, contentDescription = stringResource(R.string.reader_highlight_delete))
        }
    }
}

/**
 * Add-highlight dialog (a color row + "Tap to add a note"):
 * pick a color, optionally attach a note, save the current selection.
 */
@Composable
internal fun AddHighlightDialog(
    onSave: (HighlightColor, String?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var color by remember { mutableStateOf(HighlightColor.YELLOW) }
    var note by remember { mutableStateOf("") }
    val haptics = rememberIridiumHaptics()
    IridiumAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(R.string.reader_add_highlight_title),
                modifier = Modifier.semantics { heading() },
            )
        },
        text = {
            Column {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                ) {
                    HighlightColor.entries.forEach { candidate ->
                        ColorDot(
                            color = candidate,
                            selected = candidate == color,
                            onClick = {
                                haptics(IridiumHaptic.Select)
                                color = candidate
                            },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.reader_add_highlight_note_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            IridiumPrimaryButton(onClick = { onSave(color, note.ifBlank { null }) }) {
                Text(stringResource(R.string.reader_add_highlight_save))
            }
        },
        dismissButton = {
            IridiumTextButton(onClick = onDismiss) { Text(stringResource(R.string.reader_dialog_cancel)) }
        },
        modifier = modifier,
    )
}

@Composable
private fun ColorDot(
    color: HighlightColor,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .semantics {
                this.selected = selected
                contentDescription = color.name.lowercase()
            }
            .clickable(role = Role.RadioButton, onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(if (selected) 36.dp else 28.dp)
                .clip(CircleShape)
                .background(Color(highlightTint(color))),
        ) {
            if (selected) {
                Text("✓", color = Color.Black)
            }
        }
    }
}
