package com.iridium.app

import android.content.Intent
import android.net.Uri
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iridium.core.designsystem.IridiumAlertDialog
import com.iridium.core.designsystem.IridiumIcons
import com.iridium.core.designsystem.IridiumTextButton
import com.iridium.core.designsystem.IridiumTonalButton

/**
 * Launch update prompt. Silent unless the app ViewModel holds a newer
 * release the user has not been shown yet. Rendered below the crash prompts
 * so consent dialogs always win.
 */
@Composable
internal fun UpdatePromptHost(
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier,
    viewModel: IridiumAppViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prompt = state.updatePrompt ?: return
    val context = LocalContext.current

    IridiumAlertDialog(
        onDismissRequest = { viewModel.dismissUpdatePrompt() },
        modifier = modifier,
        icon = IridiumIcons.NewReleases,
        title = {
            Text(text = stringResource(R.string.update_available_title))
        },
        text = {
            Text(
                text = stringResource(
                    R.string.update_available_body,
                    prompt.version,
                    prompt.currentVersion,
                ),
            )
        },
        confirmButton = {
            IridiumTonalButton(
                onClick = {
                    val url = prompt.apkUrl ?: prompt.htmlUrl
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                    viewModel.dismissUpdatePrompt()
                },
            ) {
                Text(
                    stringResource(
                        if (prompt.apkUrl != null) R.string.update_download
                        else R.string.update_view_release,
                    ),
                )
            }
        },
        dismissButton = {
            IridiumTextButton(onClick = { viewModel.dismissUpdatePrompt() }) {
                Text(stringResource(R.string.update_later))
            }
        },
    )
}
