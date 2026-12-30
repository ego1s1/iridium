package com.iridium.feature.settings.impl

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.iridium.core.designsystem.IridiumIcons
import com.iridium.core.designsystem.IridiumSectionCard
import com.iridium.core.designsystem.IridiumTextButton
import com.iridium.core.designsystem.IridiumTonalButton

/** Read-aloud voice download card: opt-in download, progress, and removal. */
@Composable
internal fun ReadAloudSection(
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
) {
    IridiumSectionCard(
        title = stringResource(R.string.settings_read_aloud_title),
        icon = IridiumIcons.Play,
    ) {
        Text(
            text = stringResource(R.string.settings_read_aloud_voice),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.settings_read_aloud_consent),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        when (val readAloudVoice = state.readAloudVoice) {
            ReadAloudVoiceUi.NotDownloaded -> {
                IridiumTonalButton(onClick = { onAction(SettingsAction.DownloadKokoroVoice) }) {
                    Text(stringResource(R.string.settings_read_aloud_download))
                }
            }
            is ReadAloudVoiceUi.Downloading -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    LinearProgressIndicator(
                        progress = { readAloudVoice.fraction },
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${(readAloudVoice.fraction * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            ReadAloudVoiceUi.Extracting -> {
                Text(
                    text = stringResource(R.string.settings_read_aloud_extracting),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ReadAloudVoiceUi.Ready -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.settings_read_aloud_ready),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IridiumTextButton(onClick = { onAction(SettingsAction.RemoveKokoroVoice) }) {
                        Text(stringResource(R.string.settings_read_aloud_remove))
                    }
                }
            }
            is ReadAloudVoiceUi.Failed -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(
                            R.string.settings_read_aloud_failed,
                            readAloudVoice.message,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                    )
                    IridiumTextButton(onClick = { onAction(SettingsAction.DownloadKokoroVoice) }) {
                        Text(stringResource(R.string.settings_read_aloud_retry))
                    }
                }
            }
        }
    }
}
