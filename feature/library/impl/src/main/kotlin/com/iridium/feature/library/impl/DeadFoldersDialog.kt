package com.iridium.feature.library.impl

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.iridium.core.designsystem.IridiumAlertDialog
import com.iridium.core.designsystem.IridiumPrimaryButton
import com.iridium.core.designsystem.IridiumTonalButton

/** Warning for linked folders whose access grant is gone. */
@Composable
internal fun DeadFoldersDialog(
    folderNames: List<String>,
    onReAddFolder: () -> Unit,
    onDismiss: () -> Unit,
) {
    val names = folderNames.joinToString("\n") { "• $it" }
    IridiumAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.library_dead_folders_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
        },
        text = {
            Text(
                text = stringResource(R.string.library_dead_folders_body, names),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            IridiumPrimaryButton(onClick = onReAddFolder) {
                Text(stringResource(R.string.library_dead_folders_readd))
            }
        },
        dismissButton = {
            IridiumTonalButton(onClick = onDismiss) {
                Text(stringResource(R.string.library_dead_folders_not_now))
            }
        },
    )
}
