package com.iridium.core.fakes

import com.iridium.core.datastore.IridiumPreferencesDataSource
import com.iridium.core.model.LibraryDisplay
import com.iridium.core.model.MotionStyle
import com.iridium.core.model.ReaderPreferences
import com.iridium.core.model.ThemePreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** In-memory [IridiumPreferencesDataSource] with direct state hooks. */
class TestPreferencesDataSource : IridiumPreferencesDataSource {

    private val onboarding = MutableStateFlow(false)
    private val reader = MutableStateFlow(ReaderPreferences())
    private val theme = MutableStateFlow(ThemePreferences())
    private val motion = MutableStateFlow(MotionStyle.EXPRESSIVE)
    private val display = MutableStateFlow(LibraryDisplay())
    private val crashEnabled = MutableStateFlow(false)
    private val crashAsked = MutableStateFlow(false)
    private val folders = MutableStateFlow(setOf<String>())
    private val removedPaths = MutableStateFlow(setOf<String>())

    override val onboardingCompleted: Flow<Boolean> = onboarding
    override val readerPreferences: Flow<ReaderPreferences> = reader
    override val themePreferences: Flow<ThemePreferences> = theme
    override val motionStyle: Flow<MotionStyle> = motion
    override val libraryDisplay: Flow<LibraryDisplay> = display
    override val crashReportingEnabled: Flow<Boolean> = crashEnabled
    override val crashReportingAsked: Flow<Boolean> = crashAsked
    override val linkedFolders: Flow<Set<String>> = folders
    override val removedBookPaths: Flow<Set<String>> = removedPaths

    override suspend fun rememberRemovedBookPath(path: String) {
        removedPaths.update { it + path }
    }

    override suspend fun setCrashReporting(enabled: Boolean) {
        crashEnabled.value = enabled
        crashAsked.value = true
    }

    override suspend fun setCrashReportingAsked(asked: Boolean) {
        crashAsked.value = asked
    }

    private val checkForUpdates = MutableStateFlow(true)
    override val checkForUpdatesOnLaunch: Flow<Boolean> = checkForUpdates

    override suspend fun setCheckForUpdatesOnLaunch(enabled: Boolean) {
        checkForUpdates.value = enabled
    }

    private val lastPromptedUpdate = MutableStateFlow<String?>(null)
    override val lastPromptedUpdateVersion: Flow<String?> = lastPromptedUpdate

    override suspend fun setLastPromptedUpdateVersion(version: String?) {
        lastPromptedUpdate.value = version
    }

    private val warnedDead = MutableStateFlow(setOf<String>())
    override val warnedDeadFolders: Flow<Set<String>> = warnedDead

    override suspend fun setWarnedDeadFolders(uris: Set<String>) {
        warnedDead.value = uris
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        onboarding.value = completed
    }

    override suspend fun updateReaderPreferences(transform: (ReaderPreferences) -> ReaderPreferences) {
        reader.update(transform)
    }

    override suspend fun updateThemePreferences(transform: (ThemePreferences) -> ThemePreferences) {
        theme.update(transform)
    }

    override suspend fun updateMotionStyle(style: MotionStyle) {
        motion.value = style
    }

    override suspend fun updateLibraryDisplay(transform: (LibraryDisplay) -> LibraryDisplay) {
        display.update(transform)
    }

    override suspend fun addLinkedFolder(uri: String) {
        folders.update { it + uri }
    }

    override suspend fun removeLinkedFolder(uri: String) {
        folders.update { it - uri }
    }

    private val driveAccountFlow = MutableStateFlow<String?>(null)
    override val driveAccount: Flow<String?> = driveAccountFlow

    override suspend fun setDriveAccount(email: String?) {
        driveAccountFlow.value = email
    }

    /** Seed hooks so tests start from non-default state without transforms. */
    fun setReader(prefs: ReaderPreferences) {
        reader.value = prefs
    }

    fun setTheme(prefs: ThemePreferences) {
        theme.value = prefs
    }

    fun setDisplay(display: LibraryDisplay) {
        this.display.value = display
    }
}
