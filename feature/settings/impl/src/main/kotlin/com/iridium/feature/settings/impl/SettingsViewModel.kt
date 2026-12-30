package com.iridium.feature.settings.impl

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iridium.core.data.DriveSignIn
import com.iridium.core.data.DriveSyncManager
import com.iridium.core.data.DriveSyncResult
import com.iridium.core.data.LibraryBackupManager
import com.iridium.core.data.UpdateCheckResult
import com.iridium.core.data.UpdateChecker
import com.iridium.core.data.UpdateChannel
import com.iridium.core.data.RestoreReport
import com.iridium.core.datastore.IridiumPreferencesDataSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.iridium.core.datastore.SafGrantStore
import com.iridium.core.model.LibraryDisplay
import com.iridium.core.model.MotionStyle
import com.iridium.core.model.ReaderPreferences
import com.iridium.core.model.ThemeMode
import com.iridium.core.model.ThemePreferences
import com.iridium.core.ttsengine.VoiceDownloadState
import com.iridium.core.ttsengine.VoiceDownloader
import com.iridium.core.ttsengine.VoiceModelStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferences: IridiumPreferencesDataSource,
    private val grants: SafGrantStore,
    private val backup: LibraryBackupManager,
    private val sync: DriveSyncManager,
    private val driveSignIn: DriveSignIn,
    private val updateChecker: UpdateChecker,
    private val voiceDownloader: VoiceDownloader,
    private val voiceModelStore: VoiceModelStore,
    private val updateChannel: UpdateChannel = UpdateChannel.GITHUB,
) : ViewModel() {

    /**
     * Installed version name, supplied by the settings route (which already
     * receives it from :app for the About card). Empty until then.
     */
    @Volatile
    var appVersion: String = ""

    private val _updateChecking = MutableStateFlow(false)
    private val _updateAvailable = MutableStateFlow<UpdatePrompt?>(null)

    /** One-shot manual-check feedback, rendered as a snackbar by the route. */
    private val _updateMessage = MutableStateFlow<String?>(null)
    val updateMessage: StateFlow<String?> = _updateMessage.asStateFlow()

    /** Serializes the whole library's metadata for export. */
    suspend fun exportSnapshot(): String = backup.snapshot()

    /** Applies a backup's metadata; returns how many books were restored. */
    suspend fun importSnapshot(json: String): RestoreReport = backup.restore(json)

    /** Signed-in Drive account for sync, or null. */
    val driveAccount: StateFlow<String?> = preferences.driveAccount
        .catch { error ->
            if (error is CancellationException) throw error
            // A failed read would otherwise cancel this flow and leave the row
            // showing "signed out" with no explanation. Fall back to signed-out
            // and say so, so the user knows why sync is unavailable.
            _syncMessage.value = "Couldn't read the Drive account"
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    fun onDriveSignedIn(email: String) {
        viewModelScope.launch { preferences.setDriveAccount(email) }
    }

    /** Whether this build can reach Drive at all; false hides every Drive row. */
    val driveSupported: Boolean get() = driveSignIn.isSupported

    /** Account-picker intent, or null when this build has no Drive support. */
    fun driveSignInIntent(): Intent? =
        if (driveSignIn.isSupported) driveSignIn.signInIntent() else null

    /** Records the account chosen in the picker; cancelled results are ignored. */
    fun onDriveAuthResult(data: Intent?) {
        driveSignIn.emailFromResult(data)?.let(::onDriveSignedIn)
    }

    private var syncJob: Job? = null

    fun onDriveSignOut() {
        syncJob?.cancel()
        syncJob = null
        driveSignIn.signOut()
        viewModelScope.launch { preferences.setDriveAccount(null) }
    }

    fun onSyncNow() {
        if (syncJob?.isActive == true) return
        val email = driveAccount.value ?: return
        syncJob = viewModelScope.launch {
            _syncMessage.value = when (val result = sync.syncNow(email)) {
                DriveSyncResult.SignedOut -> null
                DriveSyncResult.UpToDate -> "Already up to date"
                is DriveSyncResult.Uploaded -> "Backed up ${result.books} book(s)"
                is DriveSyncResult.Downloaded -> "Restored ${result.restored} book(s)"
                is DriveSyncResult.Failed -> "Sync failed: ${result.reason}"
            }
        }
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }

    /** Folders whose persisted SAF grant died: scans skip them, the UI
     * offers re-link or forget. Refreshes whenever the linked set changes. */
    private val revokedFolders: StateFlow<Set<String>> = preferences.linkedFolders
        .mapLatest { folders -> folders - grants.persistedReadUris() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private fun kokoroInstalled(): Boolean =
        runCatching { voiceModelStore.isInstalled(VoiceDownloader.KOKORO_EN_VOICE_ID) }.getOrDefault(false)

    /** Voice download row state; falls back to the on-disk check if the
     * download flow fails, so an installed voice never reads as missing. */
    private val readAloudVoice: StateFlow<ReadAloudVoiceUi> = voiceDownloader.state
        .map { downloadState -> downloadState.toReadAloudUi(kokoroInstalled()) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(VoiceDownloadState.Idle.toReadAloudUi(kokoroInstalled()))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = voiceDownloader.state.value.toReadAloudUi(kokoroInstalled()),
        )

    val uiState: StateFlow<SettingsUiState> = combine(
        preferences.themePreferences,
        preferences.motionStyle,
        preferences.readerPreferences,
        preferences.libraryDisplay,
        preferences.crashReportingEnabled,
        preferences.linkedFolders,
        revokedFolders,
        preferences.checkForUpdatesOnLaunch,
        _updateChecking,
        _updateAvailable,
        readAloudVoice,
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        SettingsUiState(
            theme = args[0] as ThemePreferences,
            motionStyle = args[1] as MotionStyle,
            reader = args[2] as ReaderPreferences,
            libraryDisplay = args[3] as LibraryDisplay,
            crashReportingEnabled = args[4] as Boolean,
            linkedFolders = args[5] as Set<String>,
            revokedFolders = args[6] as Set<String>,
            checkForUpdatesOnLaunch = args[7] as Boolean,
            updateChecking = args[8] as Boolean,
            updateAvailable = args[9] as UpdatePrompt?,
            updatesSupported = updateChannel.allowGithub,
            readAloudVoice = args[10] as ReadAloudVoiceUi,
        )
    }.catch { error ->
        // A failed read would otherwise cancel the state flow and leave the
        // screen on its initial value forever. Settings has no dedicated error
        // state, so fall back to the documented defaults: the screen stays
        // usable and writes still reach DataStore.
        if (error is CancellationException) throw error
        emit(SettingsUiState())
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    /** Latest pending slider write per field; cancelled-and-replaced per drag tick so
     * scrubbing persists once, on settle, instead of hammering DataStore. */
    private val sliderJobs = mutableMapOf<String, Job>()

    private fun coalesceSliderWrite(key: String, transform: (ReaderPreferences) -> ReaderPreferences) {
        sliderJobs[key]?.cancel()
        sliderJobs[key] = viewModelScope.launch {
            delay(SLIDER_WRITE_DEBOUNCE_MS)
            preferences.updateReaderPreferences(transform)
        }
    }

    fun onAction(action: SettingsAction) {
        when (action) {
            is SettingsAction.SetThemeMode -> updateTheme {
                // Pure black needs a dark canvas: leaving for LIGHT clears a
                // stale flag instead of resurrecting it later.
                it.copy(
                    mode = action.mode,
                    amoled = if (action.mode == ThemeMode.LIGHT) false else it.amoled,
                )
            }
            is SettingsAction.SetDynamicColor -> updateTheme { it.copy(dynamicColor = action.enabled) }
            is SettingsAction.SetColorScheme ->
                updateTheme { it.copy(colorScheme = action.scheme, dynamicColor = false) }
            is SettingsAction.SetAmoled -> updateTheme { it.copy(amoled = action.enabled) }
            is SettingsAction.SetHapticsEnabled ->
                updateTheme { it.copy(hapticsEnabled = action.enabled) }
            is SettingsAction.SetMotionStyle -> viewModelScope.launch {
                preferences.updateMotionStyle(action.style)
            }
            is SettingsAction.SetSortOrder ->
                updateDisplay { it.copy(sortOrder = action.order) }
            is SettingsAction.SetFilter -> updateDisplay { it.copy(filter = action.filter) }
            is SettingsAction.SetHideErrors -> updateDisplay { it.copy(hideErrors = action.hide) }
            is SettingsAction.SetKeepScreenOn -> updateReader { it.copy(keepScreenOn = action.enabled) }
            is SettingsAction.SetVolumeKeys -> updateReader { it.copy(volumeKeys = action.enabled) }
            is SettingsAction.SetFontSize -> coalesceSliderWrite("fontScale") { it.copy(fontScale = action.scale) }
            is SettingsAction.SetMargins -> coalesceSliderWrite("margins") { it.copy(pageMargins = action.margins) }
            is SettingsAction.SetLineHeight -> coalesceSliderWrite("lineHeight") { it.copy(lineHeight = action.lineHeight) }
            is SettingsAction.AddLinkedFolder -> viewModelScope.launch {
                preferences.addLinkedFolder(action.uri)
            }
            is SettingsAction.RemoveLinkedFolder -> viewModelScope.launch {
                grants.releaseReadUri(action.uri)
                preferences.removeLinkedFolder(action.uri)
            }
            is SettingsAction.SetCrashReporting -> viewModelScope.launch {
                preferences.setCrashReporting(action.enabled)
            }
            SettingsAction.CheckForUpdates -> checkForUpdates()
            is SettingsAction.SetCheckForUpdatesOnLaunch -> viewModelScope.launch {
                preferences.setCheckForUpdatesOnLaunch(action.enabled)
            }
            SettingsAction.DismissUpdatePrompt -> _updateAvailable.value = null
            SettingsAction.DownloadKokoroVoice -> viewModelScope.launch { voiceDownloader.downloadKokoroEn() }
            SettingsAction.RemoveKokoroVoice -> viewModelScope.launch {
                withContext(Dispatchers.IO) { voiceDownloader.deleteKokoroEn() }
            }
        }
    }

    /** Manual check from About. Snackbar feedback via [updateMessage]. */
    private fun checkForUpdates() {
        if (_updateChecking.value) return
        viewModelScope.launch {
            _updateChecking.value = true
            try {
                when (val result = updateChecker.check(appVersion)) {
                    is UpdateCheckResult.Available -> {
                        val release = result.release
                        _updateAvailable.value = UpdatePrompt(
                            version = release.version,
                            htmlUrl = release.htmlUrl,
                            apkUrl = release.apkUrl,
                            currentVersion = appVersion,
                        )
                        preferences.setLastPromptedUpdateVersion(release.version)
                    }
                    UpdateCheckResult.UpToDate -> _updateMessage.value = "up-to-date"
                    UpdateCheckResult.Failed -> _updateMessage.value = "failed"
                }
            } finally {
                _updateChecking.value = false
            }
        }
    }

    fun clearUpdateMessage() {
        _updateMessage.value = null
    }

    private fun updateTheme(transform: (ThemePreferences) -> ThemePreferences) {
        viewModelScope.launch { preferences.updateThemePreferences(transform) }
    }

    private fun updateReader(transform: (ReaderPreferences) -> ReaderPreferences) {
        viewModelScope.launch { preferences.updateReaderPreferences(transform) }
    }

    private fun updateDisplay(transform: (LibraryDisplay) -> LibraryDisplay) {
        viewModelScope.launch { preferences.updateLibraryDisplay(transform) }
    }

    private companion object {
        /** Settles slider drags before the single DataStore write. */
        const val SLIDER_WRITE_DEBOUNCE_MS = 150L
    }
}
