package com.iridium.core.datastore

import com.iridium.core.model.LibraryDisplay
import com.iridium.core.model.MotionStyle
import com.iridium.core.model.ReaderPreferences
import com.iridium.core.model.ThemePreferences
import kotlinx.coroutines.flow.Flow

/**
 * Persisted user preferences. Implemented by DataStore; faked in tests.
 */
interface IridiumPreferencesDataSource {
    /** True once the user completes onboarding. */
    val onboardingCompleted: Flow<Boolean>

    /** Reader preferences (flow, font scale, align, theme, brightness). */
    val readerPreferences: Flow<ReaderPreferences>

    /** App theme preferences (mode, dynamic color, AMOLED black). */
    val themePreferences: Flow<ThemePreferences>

    /** Motion personality (spring physics vs calm fades). */
    val motionStyle: Flow<MotionStyle>

    /** Persisted library display options (sort, filter, error visibility). */
    val libraryDisplay: Flow<LibraryDisplay>

    /** True when the user opted in to sending crash reports. Defaults to off. */
    val crashReportingEnabled: Flow<Boolean>

    /** SAF tree URIs (folders) the user linked for book scans. */
    val linkedFolders: Flow<Set<String>>

    /**
     * Source paths the user removed from the library. Scans skip them: linked
     * books are unlinked, never deleted from disk, so without this a rescan
     * would find the file again and put the book back.
     */
    val removedBookPaths: Flow<Set<String>>

    /** True once the user has answered the crash-reporting prompt. */
    val crashReportingAsked: Flow<Boolean>

    /** Check for a newer release on launch (default on; manual check ignores it). */
    val checkForUpdatesOnLaunch: Flow<Boolean>

    /** Version the update prompt was last shown for; prompts re-arm only for a newer one. */
    val lastPromptedUpdateVersion: Flow<String?>

    /** Folder URIs the lost-access warning was last shown for. */
    val warnedDeadFolders: Flow<Set<String>>

    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun updateReaderPreferences(transform: (ReaderPreferences) -> ReaderPreferences)

    suspend fun updateThemePreferences(transform: (ThemePreferences) -> ThemePreferences)

    suspend fun updateMotionStyle(style: MotionStyle)

    suspend fun updateLibraryDisplay(transform: (LibraryDisplay) -> LibraryDisplay)

    suspend fun setCrashReporting(enabled: Boolean)

    suspend fun setCrashReportingAsked(asked: Boolean)

    suspend fun setCheckForUpdatesOnLaunch(enabled: Boolean)

    suspend fun setLastPromptedUpdateVersion(version: String?)

    suspend fun setWarnedDeadFolders(uris: Set<String>)

    /** Remembers a removed book so the next scan does not re-add it. */
    suspend fun rememberRemovedBookPath(path: String)

    suspend fun addLinkedFolder(uri: String)

    suspend fun removeLinkedFolder(uri: String)

    /** Signed-in Drive account email for sync, or null when signed out. */
    val driveAccount: Flow<String?>

    suspend fun setDriveAccount(email: String?)
}
