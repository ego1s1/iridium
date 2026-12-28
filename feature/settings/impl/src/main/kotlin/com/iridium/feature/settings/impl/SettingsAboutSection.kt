package com.iridium.feature.settings.impl

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.iridium.core.designsystem.IridiumAlertDialog
import com.iridium.core.designsystem.IridiumHaptic
import com.iridium.core.designsystem.IridiumIcons
import com.iridium.core.designsystem.IridiumSettingSwitch
import com.iridium.core.designsystem.IridiumTonalButton
import com.iridium.core.designsystem.rememberIridiumHaptics

/** App identity, repository owner, and project links. */
@Composable
internal fun AboutSection(
    appVersion: String,
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
    onLicensesClick: () -> Unit,
) {
    SettingsSection(
        title = stringResource(R.string.settings_card_about),
    ) {
        AboutBrandCard(appVersion = appVersion)
        RepositoryOwnerCard()
        AboutLinkRows(
            onLicensesClick = onLicensesClick,
            crashReportingEnabled = state.crashReportingEnabled,
            onAction = onAction,
        )
    }
}

@Composable
internal fun AboutBrandCard(
    appVersion: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_about_app),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(R.string.settings_about_tagline),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.settings_about_version, appVersion),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun RepositoryOwnerCard(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = rememberIridiumHaptics()
    SettingsActionRow(
        title = stringResource(R.string.settings_about_developer),
        subtitle = stringResource(
            R.string.settings_about_owner_summary,
            stringResource(R.string.settings_about_owner_role),
            stringResource(R.string.settings_about_handle),
        ),
        onClick = {
            haptics(IridiumHaptic.Select)
            context.openUrl(AboutLinks.DEVELOPER)
        },
        modifier = modifier,
        trailing = { ForwardChevron() },
    )
}

/**
 * About link rows plus the crash-reporting switch. The licenses row keeps the
 * existing [onLicensesClick] wiring intact.
 */
@Composable
internal fun AboutLinkRows(
    onLicensesClick: () -> Unit,
    crashReportingEnabled: Boolean,
    onAction: (SettingsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = rememberIridiumHaptics()
    var privacyOpen by remember { mutableStateOf(false) }
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        SettingsActionRow(
            title = stringResource(R.string.settings_about_github),
            subtitle = stringResource(R.string.settings_about_github_subtitle),
            onClick = {
                haptics(IridiumHaptic.Select)
                context.openUrl(AboutLinks.REPOSITORY)
            },
            trailing = { ForwardChevron() },
        )
        SettingsActionRow(
            title = stringResource(R.string.settings_about_issue),
            subtitle = stringResource(R.string.settings_about_issue_subtitle),
            onClick = {
                haptics(IridiumHaptic.Select)
                context.openUrl(AboutLinks.ISSUES)
            },
            trailing = { ForwardChevron() },
        )
        SettingsActionRow(
            title = stringResource(R.string.settings_about_privacy),
            subtitle = stringResource(R.string.settings_about_privacy_subtitle),
            onClick = {
                haptics(IridiumHaptic.Select)
                privacyOpen = true
            },
            trailing = { ForwardChevron() },
        )
        SettingsActionRow(
            title = stringResource(R.string.settings_about_licenses),
            subtitle = stringResource(R.string.settings_about_licenses_subtitle),
            onClick = {
                haptics(IridiumHaptic.Select)
                onLicensesClick()
            },
            trailing = { ForwardChevron() },
        )
        IridiumSettingSwitch(
            title = stringResource(R.string.settings_crash_title),
            subtitle = stringResource(R.string.settings_crash_subtitle),
            checked = crashReportingEnabled,
            onCheckedChange = { onAction(SettingsAction.SetCrashReporting(it)) },
        )
    }
    if (privacyOpen) {
        PrivacyDialog(onDismiss = { privacyOpen = false })
    }
}

@Composable
private fun ForwardChevron() {
    Icon(
        imageVector = IridiumIcons.Forward,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
    )
}

@Composable
private fun PrivacyDialog(onDismiss: () -> Unit) {
    IridiumAlertDialog(
        onDismissRequest = onDismiss,
        icon = IridiumIcons.PrivacyLock,
        title = {
            Text(
                text = stringResource(R.string.settings_about_privacy),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.settings_about_privacy_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            IridiumTonalButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_dialog_understood))
            }
        },
    )
}

/** External destinations for the About rows. */
internal object AboutLinks {
    const val REPOSITORY = "https://github.com/ego1s1/iridium"
    const val ISSUES = "https://github.com/ego1s1/iridium/issues"
    const val DEVELOPER = "https://github.com/ego1s1"
}

internal fun Context.openUrl(url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
    }
}
