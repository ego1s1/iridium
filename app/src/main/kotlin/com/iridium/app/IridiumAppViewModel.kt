package com.iridium.app

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iridium.core.datastore.IridiumPreferencesDataSource
import com.iridium.core.model.MotionStyle
import com.iridium.core.model.ThemePreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** App-wide chrome state: theme, motion personality and crash-report consent. */
data class AppUiState(
    val theme: ThemePreferences = ThemePreferences(),
    val motionStyle: MotionStyle = MotionStyle.EXPRESSIVE,
    val crashReportingEnabled: Boolean = false,
    /** True until we know otherwise, so the prompt never flashes mid-load. */
    val crashConsentAsked: Boolean = true,
    val hasPendingCrashReport: Boolean = false,
)

@HiltViewModel
class IridiumAppViewModel @Inject constructor(
    @ApplicationContext context: Context,
    private val preferences: IridiumPreferencesDataSource,
    private val crashReporter: CrashReporter,
    deepLinkNavigator: DeepLinkNavigator,
) : ViewModel() {

    private val bootPrefs = context.getSharedPreferences(BOOT_PREFS, Context.MODE_PRIVATE)

    /** Book ids imported via deep link, awaiting reader navigation. */
    val openBookEvents = deepLinkNavigator.openBook

    /**
     * Seeded synchronously from [bootPrefs] so returning users skip the
     * cold-start loading spinner completely; null only on first-ever launch.
     */
    val onboardingCompleted: StateFlow<Boolean?> = preferences.onboardingCompleted
        .onEach { completed ->
            bootPrefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, completed).apply()
        }
        .map { it as Boolean? }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = if (bootPrefs.contains(KEY_ONBOARDING_COMPLETED)) {
                bootPrefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)
            } else {
                null
            },
        )

    private val pendingCrash = MutableStateFlow(false)
    private val onboardingIncompleteAtLaunch = AtomicReference<Boolean?>(null)

    val uiState: StateFlow<AppUiState> = combine(
        preferences.themePreferences,
        preferences.motionStyle,
        preferences.crashReportingEnabled,
        preferences.crashReportingAsked,
        pendingCrash,
        preferences.onboardingCompleted,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val crashAsked = values[3] as Boolean
        val hasPending = values[4] as Boolean
        val onboardingDone = values[5] as Boolean
        onboardingIncompleteAtLaunch.compareAndSet(null, !onboardingDone)
        // Defer the consent dialog on the first launch (including right after
        // onboarding finishes) until a subsequent launch or a pending report.
        val suppressConsent = onboardingIncompleteAtLaunch.get() == true && !hasPending
        AppUiState(
            theme = values[0] as ThemePreferences,
            motionStyle = values[1] as MotionStyle,
            crashReportingEnabled = values[2] as Boolean,
            crashConsentAsked = crashAsked || suppressConsent,
            hasPendingCrashReport = hasPending,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppUiState(),
    )

    init {
        // The handler is installed only while consent is granted, so nothing
        // is ever captured before the user opts in.
        viewModelScope.launch {
            preferences.crashReportingEnabled.collect { enabled ->
                if (enabled) crashReporter.install() else crashReporter.uninstall()
                pendingCrash.value = crashReporter.pending().isNotEmpty()
            }
        }
    }

    fun setCrashReporting(enabled: Boolean) {
        viewModelScope.launch { preferences.setCrashReporting(enabled) }
    }

    fun dismissCrashConsent() {
        viewModelScope.launch { preferences.setCrashReportingAsked(true) }
    }

    /** Text of the newest pending report, for a user-initiated share. */
    suspend fun crashReportText(): String? =
        crashReporter.pending().firstOrNull()?.let { crashReporter.read(it) }

    fun markCrashReportShared() {
        viewModelScope.launch {
            crashReporter.pending().firstOrNull()?.let { crashReporter.clear(it) }
            pendingCrash.value = crashReporter.pending().isNotEmpty()
        }
    }

    private companion object {
        const val BOOT_PREFS = "iridium_boot"
        const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
    }

    fun discardCrashReports() {
        viewModelScope.launch {
            crashReporter.clearAll()
            pendingCrash.value = false
        }
    }
}
