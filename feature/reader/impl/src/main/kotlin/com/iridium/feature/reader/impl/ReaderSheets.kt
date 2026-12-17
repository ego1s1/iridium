package com.iridium.feature.reader.impl

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iridium.core.designsystem.IridiumSheet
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
