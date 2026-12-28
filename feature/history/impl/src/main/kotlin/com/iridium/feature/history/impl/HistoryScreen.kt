package com.iridium.feature.history.impl

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iridium.core.designsystem.IridiumCollapsingTopBar
import com.iridium.core.designsystem.IridiumContentWell

/** Public tab content for the main viewport. */
@Composable
fun StatsTabContent(
    onReadClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    StatsRoute(
        onReadClick = onReadClick,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StatsRoute(
    onReadClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HistoryStatsViewModel = hiltViewModel(),
) {
    val snapshot by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    Scaffold(
        topBar = {
            IridiumCollapsingTopBar(
                title = stringResource(R.string.stats_title),
                scrollBehavior = scrollBehavior,
            )
        },
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0),
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    ) { padding ->
        Surface(Modifier.fillMaxSize().padding(padding)) {
            IridiumContentWell {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        top = 8.dp,
                        end = 16.dp,
                        bottom = 112.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(key = "stats", contentType = "stats") {
                        HistoryStatsBentoContent(
                            snapshot = snapshot,
                            onRangeSelect = viewModel::onRangeSelect,
                            includeTopBooks = false,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (snapshot.topBooks.isNotEmpty()) {
                        item(key = "topBooksHeader", contentType = "header") {
                            Text(
                                text = stringResource(R.string.history_stats_most_read),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(start = 4.dp, top = 8.dp)
                                    .semantics { heading() }
                                    .testTag(HistoryStatsTestTags.TopBooks),
                            )
                        }
                        items(
                            items = snapshot.topBooks,
                            key = { it.book.id },
                            contentType = { "topBook" },
                        ) { top ->
                            HistoryTopBookRow(
                                top = top,
                                onClick = { onReadClick(top.book.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}
