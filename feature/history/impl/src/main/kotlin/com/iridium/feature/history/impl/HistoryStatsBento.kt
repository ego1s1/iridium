package com.iridium.feature.history.impl

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iridium.core.designsystem.IridiumIcons
import com.iridium.core.designsystem.IridiumSectionCard

/** Test tags for the history stats bento. */
object HistoryStatsTestTags {
    const val Content = "historyStatsContent"
    const val EmptyState = "historyStatsEmpty"
    const val Hero = "historyStatsHero"
    const val Segments = "historyStatsSegments"
    const val Finished = "historyStatsFinished"
    const val Chart = "historyStatsChart"
    const val Streak = "historyStatsStreak"
    const val TopBooks = "historyStatsTopBooks"

    fun rangeFor(range: HistoryStatsRange): String = "historyStatsRange:${range.name}"
}

/** Route entry: bento grid bound to [HistoryStatsViewModel]. */
@Composable
fun HistoryStatsBentoRoute(
    modifier: Modifier = Modifier,
    viewModel: HistoryStatsViewModel = hiltViewModel(),
) {
    val snapshot by viewModel.uiState.collectAsStateWithLifecycle()
    HistoryStatsBentoContent(
        snapshot = snapshot,
        onRangeSelect = viewModel::onRangeSelect,
        modifier = modifier,
    )
}

/**
 * Responsive stats bento grid: shows live data once reading starts, or an
 * honest locked preview (em-dashes and a quiet reminder, never fake numbers)
 * so the page always looks intentional and ready.
 */
@Composable
fun HistoryStatsBentoContent(
    snapshot: HistoryStatsSnapshot,
    onRangeSelect: (HistoryStatsRange) -> Unit,
    modifier: Modifier = Modifier,
    includeTopBooks: Boolean = true,
    onBookClick: ((String) -> Unit)? = null,
) {
    val locked = snapshot.totals.booksStarted == 0
    val placeholder = stringResource(R.string.history_stats_locked_placeholder)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag(if (locked) HistoryStatsTestTags.EmptyState else HistoryStatsTestTags.Content),
    ) {
        val wide = maxWidth >= 560.dp
        val gap = if (wide) 16.dp else 12.dp
        val chartHeight = if (wide) 168.dp else 132.dp
        val heroCard: @Composable (Modifier) -> Unit = { cardMod ->
            ReadingTimeHeroCard(
                durationMs = snapshot.totals.estimatedReadingMs,
                locked = locked,
                modifier = cardMod.testTag(HistoryStatsTestTags.Hero),
            )
        }
        val companionCards: @Composable (Modifier, Modifier) -> Unit = { segMod, finMod ->
            val cardColor = MaterialTheme.colorScheme.surfaceContainerLow
            val mutedContent = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
            CompanionStatCard(
                label = stringResource(R.string.history_stats_segments),
                value = if (locked) placeholder else snapshot.totals.segmentsRead.toString(),
                icon = IridiumIcons.MenuBook,
                containerColor = if (locked) cardColor else MaterialTheme.colorScheme.secondaryContainer,
                contentColor = if (locked) mutedContent else MaterialTheme.colorScheme.onSecondaryContainer,
                locked = locked,
                modifier = segMod.testTag(HistoryStatsTestTags.Segments),
            )
            CompanionStatCard(
                label = stringResource(R.string.history_stats_finished),
                value = if (locked) placeholder else snapshot.totals.booksFinished.toString(),
                icon = IridiumIcons.Check,
                containerColor = if (locked) cardColor else MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = if (locked) mutedContent else MaterialTheme.colorScheme.onTertiaryContainer,
                locked = locked,
                modifier = finMod.testTag(HistoryStatsTestTags.Finished),
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(gap),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (locked) {
                StatsLockedBanner()
            }
            if (wide) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    heroCard(Modifier.weight(1.25f))
                    companionCards(Modifier.weight(1f), Modifier.weight(1f))
                }
            } else {
                heroCard(Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    companionCards(Modifier.weight(1f), Modifier.weight(1f))
                }
            }
            IridiumSectionCard(
                title = stringResource(R.string.history_stats_activity),
                containerColor = if (locked) {
                    MaterialTheme.colorScheme.surfaceContainerLow
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
            ) {
                HistoryRangeSelector(
                    range = snapshot.range,
                    onSelect = onRangeSelect,
                )
                HistoryActivityChart(
                    buckets = snapshot.buckets,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight)
                        .padding(top = 12.dp)
                        .testTag(HistoryStatsTestTags.Chart),
                )
            }
            HistoryStreakCard(
                streak = snapshot.streak,
                locked = locked,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(HistoryStatsTestTags.Streak),
            )
            if (includeTopBooks && snapshot.topBooks.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.history_stats_most_read),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(start = 4.dp, top = 8.dp)
                        .semantics { heading() }
                        .testTag(HistoryStatsTestTags.TopBooks),
                )
                snapshot.topBooks.forEach { top ->
                    HistoryTopBookRow(top = top, onClick = onBookClick?.let { click -> { click(top.book.id) } })
                }
            }
        }
    }
}

@Composable
private fun StatsLockedBanner(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.7f), CircleShape),
            ) {
                Icon(
                    imageVector = IridiumIcons.PrivacyLock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = stringResource(R.string.stats_empty_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = stringResource(R.string.history_stats_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                )
            }
        }
    }
}
