package com.iridium.feature.settings.impl

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iridium.core.designsystem.IridiumAlertDialog
import com.iridium.core.designsystem.IridiumEmphasized
import com.iridium.core.designsystem.IridiumExpressiveCard
import com.iridium.core.designsystem.IridiumHaptic
import com.iridium.core.designsystem.IridiumIcons
import com.iridium.core.designsystem.IridiumSectionCard
import com.iridium.core.designsystem.IridiumSettingRow
import com.iridium.core.designsystem.IridiumSettingSwitch
import com.iridium.core.designsystem.IridiumTonalButton
import com.iridium.core.designsystem.IridiumTextButton
import com.iridium.core.designsystem.LocalAppFonts
import com.iridium.core.designsystem.rememberIridiumHaptics

/** About section displaying app identity, repository owner card, and project links. */
@Composable
internal fun AboutSection(
    appVersion: String,
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
    onLicensesClick: () -> Unit,
) {
    IridiumSectionCard(
        title = stringResource(R.string.settings_card_about),
        icon = IridiumIcons.Info,
    ) {
        AboutBrandCard(appVersion = appVersion)
        RepositoryOwnerCard()
        AboutLinkRows(
            onLicensesClick = onLicensesClick,
            crashReportingEnabled = state.crashReportingEnabled,
            checkForUpdatesOnLaunch = state.checkForUpdatesOnLaunch,
            updateChecking = state.updateChecking,
            updatesSupported = state.updatesSupported,
            onAction = onAction,
        )
        state.updateAvailable?.let { prompt ->
            UpdateAvailableDialog(
                prompt = prompt,
                onDismiss = { onAction(SettingsAction.DismissUpdatePrompt) },
            )
        }
    }
}

/** App identity card with scannable version pill. */
@Composable
internal fun AboutBrandCard(
    appVersion: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
            ) {
                Icon(
                    imageVector = IridiumIcons.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp),
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_about_app),
                    style = IridiumEmphasized.headlineMedium.copy(
                        fontFamily = LocalAppFonts.current.displaySoft,
                        fontWeight = FontWeight.Black,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.settings_about_tagline),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = stringResource(R.string.settings_about_version, appVersion),
                        style = IridiumEmphasized.labelLarge.copy(
                            fontFamily = LocalAppFonts.current.topBarTitle,
                        ),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

/** Prominent M3 Expressive card highlighting the repository owner with click affordance. */
@Composable
internal fun RepositoryOwnerCard(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    IridiumExpressiveCard(
        onClick = { context.openUrl(AboutLinks.DEVELOPER) },
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        elevation = CardDefaults.elevatedCardElevation(
            defaultElevation = 2.dp,
            pressedElevation = 0.dp,
        ),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.dev_avatar),
                contentDescription = stringResource(R.string.settings_about_developer),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .border(
                        width = 2.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        shape = CircleShape,
                    ),
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_about_owner_role),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                )
                Text(
                    text = stringResource(R.string.settings_about_developer),
                    style = IridiumEmphasized.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.settings_about_handle),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = LocalAppFonts.current.topBarTitle,
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_github_mark),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Icon(
                        imageVector = IridiumIcons.Forward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

/**
 * About link rows plus the crash-reporting switch. The licenses row keeps the
 * existing [onLicensesClick] wiring intact.
 */
@Composable
internal fun AboutLinkRows(
    onLicensesClick: () -> Unit,
    crashReportingEnabled: Boolean,
    checkForUpdatesOnLaunch: Boolean = true,
    updateChecking: Boolean = false,
    updatesSupported: Boolean = true,
    onAction: (SettingsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = rememberIridiumHaptics()
    var privacyOpen by remember { mutableStateOf(false) }
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        IridiumSettingRow(
            title = stringResource(R.string.settings_about_github),
            subtitle = stringResource(R.string.settings_about_github_subtitle),
            icon = IridiumIcons.Code,
            onClick = {
                haptics(IridiumHaptic.Select)
                context.openUrl(AboutLinks.REPOSITORY)
            },
            trailing = { ForwardChevron() },
        )
        IridiumSettingRow(
            title = stringResource(R.string.settings_about_issue),
            subtitle = stringResource(R.string.settings_about_issue_subtitle),
            icon = IridiumIcons.BugReport,
            onClick = {
                haptics(IridiumHaptic.Select)
                context.openUrl(AboutLinks.ISSUES)
            },
            trailing = { ForwardChevron() },
        )
        IridiumSettingRow(
            title = stringResource(R.string.settings_about_privacy),
            subtitle = stringResource(R.string.settings_about_privacy_subtitle),
            icon = IridiumIcons.PrivacyLock,
            onClick = {
                haptics(IridiumHaptic.Select)
                privacyOpen = true
            },
            trailing = { ForwardChevron() },
        )
        IridiumSettingRow(
            title = stringResource(R.string.settings_about_licenses),
            subtitle = stringResource(R.string.settings_about_licenses_subtitle),
            icon = IridiumIcons.Info,
            onClick = {
                haptics(IridiumHaptic.Select)
                onLicensesClick()
            },
            trailing = { ForwardChevron() },
        )
        if (updatesSupported) {
            IridiumSettingRow(
                title = stringResource(
                    if (updateChecking) R.string.settings_update_checking
                    else R.string.settings_update_check_title,
                ),
                subtitle = stringResource(R.string.settings_update_check_subtitle),
                icon = IridiumIcons.NewReleases,
                onClick = {
                    if (!updateChecking) {
                        haptics(IridiumHaptic.Select)
                        onAction(SettingsAction.CheckForUpdates)
                    }
                },
                trailing = { ForwardChevron() },
            )
            IridiumSettingSwitch(
                title = stringResource(R.string.settings_update_check_on_launch_title),
                subtitle = stringResource(R.string.settings_update_check_on_launch_subtitle),
                checked = checkForUpdatesOnLaunch,
                onCheckedChange = { onAction(SettingsAction.SetCheckForUpdatesOnLaunch(it)) },
                icon = IridiumIcons.Refresh,
            )
        }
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
                style = IridiumEmphasized.headlineSmall.copy(
                    fontFamily = LocalAppFonts.current.displaySoft,
                    fontWeight = FontWeight.Black,
                ),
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

/** Newer-release dialog shared by the manual check (Settings). */
@Composable
internal fun UpdateAvailableDialog(
    prompt: UpdatePrompt,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberIridiumHaptics()
    IridiumAlertDialog(
        onDismissRequest = onDismiss,
        icon = IridiumIcons.NewReleases,
        title = {
            Text(
                text = stringResource(R.string.settings_update_available_title),
                style = IridiumEmphasized.headlineSmall.copy(
                    fontFamily = LocalAppFonts.current.displaySoft,
                    fontWeight = FontWeight.Black,
                ),
            )
        },
        text = {
            Text(
                text = stringResource(
                    R.string.settings_update_available_body,
                    prompt.version,
                    prompt.currentVersion,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            IridiumTonalButton(
                onClick = {
                    haptics(IridiumHaptic.Select)
                    context.openUrl(prompt.apkUrl ?: prompt.htmlUrl)
                    onDismiss()
                },
            ) {
                Text(
                    stringResource(
                        if (prompt.apkUrl != null) R.string.settings_update_download
                        else R.string.settings_update_view_release,
                    ),
                )
            }
        },
        dismissButton = {
            IridiumTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_dialog_cancel))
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
