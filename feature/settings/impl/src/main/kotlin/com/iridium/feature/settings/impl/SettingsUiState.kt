package com.iridium.feature.settings.impl

import com.iridium.core.model.AppColorScheme
import com.iridium.core.model.LibraryDisplay
import com.iridium.core.model.LibraryFilter
import com.iridium.core.model.LibrarySortOrder
import com.iridium.core.model.MotionStyle
import com.iridium.core.model.ReaderPreferences
import com.iridium.core.model.ThemeMode
import com.iridium.core.model.ThemePreferences
import com.iridium.core.ttsengine.VoiceDownloadState

data class SettingsUiState(
    val theme: ThemePreferences = ThemePreferences(),
    val motionStyle: MotionStyle = MotionStyle.EXPRESSIVE,
    val reader: ReaderPreferences = ReaderPreferences(),
    val libraryDisplay: LibraryDisplay = LibraryDisplay(),
    val crashReportingEnabled: Boolean = false,
    val linkedFolders: Set<String> = emptySet(),
    val revokedFolders: Set<String> = emptySet(),
    val checkForUpdatesOnLaunch: Boolean = true,
    val updateChecking: Boolean = false,
    val updateAvailable: UpdatePrompt? = null,
    /** False on Play builds: the update rows hide entirely. */
    val updatesSupported: Boolean = true,
    val readAloudVoice: ReadAloudVoiceUi = ReadAloudVoiceUi.NotDownloaded,
)

/** A newer release found by the update check; shown as a dialog. */
data class UpdatePrompt(
    val version: String,
    val htmlUrl: String,
    val apkUrl: String?,
    val currentVersion: String,
)

sealed interface SettingsAction {
    data class SetThemeMode(val mode: ThemeMode) : SettingsAction
    data class SetDynamicColor(val enabled: Boolean) : SettingsAction
    data class SetColorScheme(val scheme: AppColorScheme) : SettingsAction
    data class SetAmoled(val enabled: Boolean) : SettingsAction
    data class SetHapticsEnabled(val enabled: Boolean) : SettingsAction
    data class SetMotionStyle(val style: MotionStyle) : SettingsAction
    data class SetSortOrder(val order: LibrarySortOrder) : SettingsAction
    data class SetFilter(val filter: LibraryFilter) : SettingsAction
    data class SetHideErrors(val hide: Boolean) : SettingsAction
    data class SetKeepScreenOn(val enabled: Boolean) : SettingsAction
    data class SetVolumeKeys(val enabled: Boolean) : SettingsAction
    data class SetFontSize(val scale: Float) : SettingsAction
    data class SetMargins(val margins: Float) : SettingsAction
    data class SetLineHeight(val lineHeight: Float) : SettingsAction
    data class SetCrashReporting(val enabled: Boolean) : SettingsAction

    data object CheckForUpdates : SettingsAction
    data class SetCheckForUpdatesOnLaunch(val enabled: Boolean) : SettingsAction
    data object DismissUpdatePrompt : SettingsAction

    /** Links one SAF folder for library scans. */
    data class AddLinkedFolder(val uri: String) : SettingsAction

    /** Forget a revoked folder (also releases its persisted grant). */
    data class RemoveLinkedFolder(val uri: String) : SettingsAction

    data object DownloadKokoroVoice : SettingsAction
    data object RemoveKokoroVoice : SettingsAction
}

/** Read-aloud voice row state in Settings. */
sealed interface ReadAloudVoiceUi {
    data object NotDownloaded : ReadAloudVoiceUi
    data class Downloading(val fraction: Float) : ReadAloudVoiceUi
    data object Extracting : ReadAloudVoiceUi
    data object Ready : ReadAloudVoiceUi
    data class Failed(val message: String) : ReadAloudVoiceUi
}

/** Maps engine download progress onto the settings voice row. */
fun VoiceDownloadState.toReadAloudUi(installed: Boolean): ReadAloudVoiceUi {
    if (installed) return ReadAloudVoiceUi.Ready
    return when (this) {
        VoiceDownloadState.Idle -> ReadAloudVoiceUi.NotDownloaded
        is VoiceDownloadState.Downloading -> ReadAloudVoiceUi.Downloading(fraction)
        VoiceDownloadState.Extracting -> ReadAloudVoiceUi.Extracting
        VoiceDownloadState.Ready -> ReadAloudVoiceUi.Ready
        is VoiceDownloadState.Failed -> ReadAloudVoiceUi.Failed(message = reason)
    }
}

