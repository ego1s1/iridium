package com.iridium.feature.reader.impl

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.iridium.core.designsystem.IridiumIconButton
import com.iridium.core.designsystem.IridiumIcons

/**
 * Opaque top bar: title + quick actions.
 *
 * Painted in the picked page colors, not the app surface: the bar extends
 * behind the status bar, so an app-surface bar pinned a dark strip over
 * every light page (sepia included) while the window itself was tinted to
 * the page. Page foreground keeps title and glyphs legible on either.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderTopBar(
    title: String,
    author: String?,
    containerColor: Color,
    contentColor: Color,
    onBackClick: () -> Unit,
    onAction: (ReaderAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Opaque surface: no blur means text must not show through.
    TopAppBar(
        modifier = modifier,
        title = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                author?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        navigationIcon = {
            IridiumIconButton(onClick = onBackClick) {
                Icon(IridiumIcons.Back, contentDescription = stringResource(R.string.reader_action_back))
            }
        },
        actions = {
            IridiumIconButton(onClick = { onAction(ReaderAction.OpenToc) }) {
                Icon(IridiumIcons.List, contentDescription = stringResource(R.string.reader_toc_title))
            }
            IridiumIconButton(onClick = { onAction(ReaderAction.OpenThemeSheet) }) {
                Icon(
                    IridiumIcons.Contrast,
                    contentDescription = stringResource(R.string.reader_settings_theme),
                )
            }
            IridiumIconButton(onClick = { onAction(ReaderAction.OpenSettings) }) {
                Icon(
                    IridiumIcons.Settings,
                    contentDescription = stringResource(R.string.reader_action_settings),
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = containerColor,
            scrolledContainerColor = containerColor,
            navigationIconContentColor = contentColor,
            titleContentColor = contentColor,
            actionIconContentColor = contentColor,
            subtitleContentColor = contentColor.copy(alpha = 0.72f),
        ),
    )
}
