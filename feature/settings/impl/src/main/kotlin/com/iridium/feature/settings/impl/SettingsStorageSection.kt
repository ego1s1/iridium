package com.iridium.feature.settings.impl

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.iridium.core.designsystem.IridiumHaptic
import com.iridium.core.designsystem.IridiumLinkedFolderCard
import com.iridium.core.designsystem.IridiumPrimaryButton

/** Public tab content for the main viewport. */
@Composable
internal fun StorageSection(
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
    onAddFolder: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    driveAccount: String?,
    onDriveSignIn: () -> Unit,
    onDriveSignOut: () -> Unit,
    onSyncNow: () -> Unit,
    driveAvailable: Boolean = true,
) {
    SettingsSection(
        title = stringResource(R.string.settings_card_storage),
    ) {
        val folderCount = state.linkedFolders.size
        IridiumPrimaryButton(
            onClick = onAddFolder,
            haptic = IridiumHaptic.Select,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_storage_location_title),
            )
        }
        if (state.linkedFolders.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.linkedFolders.forEach { uri ->
                    key(uri) {
                        IridiumLinkedFolderCard(
                            label = displayNameForTreeUri(uri),
                            removeContentDescription = stringResource(R.string.settings_storage_remove_folder),
                            onRemove = { onAction(SettingsAction.RemoveLinkedFolder(uri)) },
                        )
                    }
                }
            }
        }
        Text(
            text = if (folderCount == 0) {
                stringResource(R.string.settings_storage_location_subtitle)
            } else {
                pluralStringResource(
                    R.plurals.settings_storage_linked,
                    folderCount,
                    folderCount,
                )
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        state.revokedFolders.forEach { uri ->
            key(uri) {
                SettingsActionRow(
                    title = stringResource(R.string.settings_storage_revoked_title),
                    subtitle = stringResource(
                        R.string.settings_storage_revoked_body,
                        displayNameForTreeUri(uri),
                    ),
                    onClick = { onAction(SettingsAction.RemoveLinkedFolder(uri)) },
                )
            }
        }
    }
    SettingsSection(
        title = stringResource(R.string.settings_backup_title),
    ) {
        SettingsActionRow(
            title = stringResource(R.string.settings_backup_export),
            subtitle = stringResource(R.string.settings_backup_export_body),
            onClick = onExportBackup,
        )
        SettingsActionRow(
            title = stringResource(R.string.settings_backup_import),
            subtitle = stringResource(R.string.settings_backup_import_body),
            onClick = onImportBackup,
        )
        // Builds without a vendor sign-in client have no Drive at all:
        // show the local export/import rows only, never a dead control.
        if (driveAvailable) {
            if (driveAccount == null) {
                SettingsActionRow(
                    title = stringResource(R.string.settings_backup_sign_in),
                    subtitle = stringResource(R.string.settings_backup_sign_in_body),
                    onClick = onDriveSignIn,
                )
            } else {
                SettingsActionRow(
                    title = stringResource(R.string.settings_backup_sync),
                    subtitle = driveAccount,
                    onClick = onSyncNow,
                )
                SettingsActionRow(
                    title = stringResource(R.string.settings_backup_sign_out),
                    subtitle = driveAccount,
                    onClick = onDriveSignOut,
                )
            }
        }
    }
}


/** Human label for a SAF tree URI: the folder name after the volume prefix. */
internal fun displayNameForTreeUri(uri: String): String {
    val last = uri.substringAfterLast('/')
    val folder = last.substringAfter("%3A", last).substringAfter(':', last)
    return runCatching { java.net.URLDecoder.decode(folder, "UTF-8") }.getOrDefault(folder)
}

