package com.iridium.feature.settings.impl

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.iridium.core.designsystem.IridiumHaptic
import com.iridium.core.designsystem.IridiumIcons
import com.iridium.core.designsystem.IridiumLinkedFolderCard
import com.iridium.core.designsystem.IridiumSectionCard
import com.iridium.core.designsystem.IridiumSettingRow
import com.iridium.core.designsystem.rememberIridiumHaptics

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
    val haptics = rememberIridiumHaptics()
    IridiumSectionCard(
        title = stringResource(R.string.settings_card_storage),
        icon = IridiumIcons.Folder,
    ) {
        val folderCount = state.linkedFolders.size
        Button(
            onClick = {
                haptics(IridiumHaptic.Select)
                onAddFolder()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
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
            IridiumSettingRow(
                title = stringResource(R.string.settings_storage_revoked_title),
                subtitle = stringResource(
                    R.string.settings_storage_revoked_body,
                    displayNameForTreeUri(uri),
                ),
                onClick = { onAction(SettingsAction.RemoveLinkedFolder(uri)) },
            )
        }
    }
        IridiumSectionCard(
            title = stringResource(R.string.settings_backup_title),
            icon = IridiumIcons.Storage,
        ) {
            IridiumSettingRow(
                title = stringResource(R.string.settings_backup_export),
                subtitle = stringResource(R.string.settings_backup_export_body),
                icon = com.iridium.core.designsystem.IridiumIcons.Share,
                onClick = onExportBackup,
            )
            IridiumSettingRow(
                title = stringResource(R.string.settings_backup_import),
                subtitle = stringResource(R.string.settings_backup_import_body),
                icon = com.iridium.core.designsystem.IridiumIcons.ImportFile,
                onClick = onImportBackup,
            )
            // Builds without a vendor sign-in client have no Drive at all:
            // show the local export/import rows only, never a dead control.
            if (driveAvailable) {
                if (driveAccount == null) {
                    IridiumSettingRow(
                        title = stringResource(R.string.settings_backup_sign_in),
                        subtitle = stringResource(R.string.settings_backup_sign_in_body),
                        icon = com.iridium.core.designsystem.IridiumIcons.Storage,
                        onClick = onDriveSignIn,
                    )
                } else {
                    IridiumSettingRow(
                        title = stringResource(R.string.settings_backup_sync),
                        subtitle = driveAccount,
                        icon = com.iridium.core.designsystem.IridiumIcons.Refresh,
                        onClick = onSyncNow,
                    )
                    IridiumSettingRow(
                        title = stringResource(R.string.settings_backup_sign_out),
                        subtitle = driveAccount,
                        icon = com.iridium.core.designsystem.IridiumIcons.Close,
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

