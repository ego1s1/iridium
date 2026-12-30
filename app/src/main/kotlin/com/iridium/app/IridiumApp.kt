@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.iridium.app

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.LocalActivity
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.iridium.core.designsystem.IridiumLoading
import com.iridium.core.designsystem.IridiumTheme
import com.iridium.core.designsystem.LocalExpressiveMotionEnabled
import com.iridium.core.designsystem.LocalSharedTransitionScope
import com.iridium.core.designsystem.rememberSystemReduceMotion
import com.iridium.core.designsystem.resolveExpressiveMotionEnabled
import com.iridium.core.designsystem.screenEnter
import com.iridium.core.designsystem.screenExit
import com.iridium.core.designsystem.screenPopEnter
import com.iridium.core.designsystem.screenPopExit
import com.iridium.core.designsystem.wizardEnter
import com.iridium.core.designsystem.wizardExit
import com.iridium.core.model.ThemeMode
import com.iridium.feature.onboarding.api.OnboardingRoute
import com.iridium.feature.onboarding.impl.onboardingScreen
import com.iridium.feature.reader.api.navigateToReader
import com.iridium.feature.reader.impl.readerScreen

/**
 * App entry point: theme + top-level navigation. Onboarding shows until the
 * user finishes (or skips); afterwards Main hosts Library/History/Settings.
 */
@Composable
fun IridiumApp(
    modifier: Modifier = Modifier,
    viewModel: IridiumAppViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val completed by viewModel.onboardingCompleted.collectAsStateWithLifecycle()
    val systemReduceMotion = rememberSystemReduceMotion()

    val darkTheme = when (state.theme.mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val expressiveMotion = resolveExpressiveMotionEnabled(state.motionStyle, systemReduceMotion)

    IridiumTheme(
        darkTheme = darkTheme,
        dynamicColor = state.theme.dynamicColor,
        colorScheme = state.theme.colorScheme,
        amoled = state.theme.amoled,
        expressiveMotion = expressiveMotion,
        hapticsEnabled = state.theme.hapticsEnabled,
    ) {
        CompositionLocalProvider(LocalExpressiveMotionEnabled provides expressiveMotion) {
            Surface(modifier = modifier.fillMaxSize()) {
                // Null until DataStore's first emission: never flash the wizard.
                if (completed == null) {
                    IridiumLoading()
                    return@Surface
                }
                // Cold-start end marker: the shell is composed with the user's
                // real theme and destination, not the loading surface. The
                // benchmark harness and Play vitals both read this.
                val activity = LocalActivity.current
                LaunchedEffect(completed) { activity?.reportFullyDrawn() }
                val navController = rememberNavController()
                // The reader owns system-bar glyphs per book theme (sepia
                // needs dark glyphs, pitch-black needs light ones). The app
                // default must stand down there, or its SideEffect would
                // overwrite the reader's on every recomposition. Matched on
                // the typed route's class name (stable across arguments).
                val backStackEntry by navController.currentBackStackEntryAsState()
                val inReader = backStackEntry?.destination?.route
                    ?.contains("ReaderRoute") == true
                if (!inReader) {
                    SystemBarGlyphs(darkTheme)
                }
                // Deep-link imports land here: open the imported book once
                // the graph exists (replay-1 covers the cold-start race).
                androidx.compose.runtime.LaunchedEffect(navController) {
                    viewModel.openBookEvents.collect { bookId ->
                        navController.navigateToReader(bookId)
                    }
                }
                SharedTransitionLayout {
                    CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                        NavHost(
                            navController = navController,
                            startDestination = if (completed == true) MainRoute else OnboardingRoute,
                            enterTransition = {
                                if (initialState.destination.isOnboarding()) {
                                    wizardEnter(expressiveMotion)
                                } else {
                                    screenEnter(expressiveMotion)
                                }
                            },
                            exitTransition = {
                                if (targetState.destination.isMain()) {
                                    wizardExit(expressiveMotion)
                                } else {
                                    screenExit(expressiveMotion)
                                }
                            },
                            popEnterTransition = { screenPopEnter(expressiveMotion) },
                            popExitTransition = { screenPopExit(expressiveMotion) },
                        ) {
                            onboardingScreen(
                                onOnboardingComplete = { navController.navigateToMain() },
                            )
                            mainScreen(
                                // Library taps open the book instantly: no
                                // intermediate details page.
                                onReadClick = { navController.navigateToReader(it) },
                                onOpenChapter = { bookId, href ->
                                    navController.navigateToReader(bookId, href)
                                },
                                appVersion = BuildConfig.VERSION_NAME,
                                onLicensesClick = { navController.navigateToLicenses() },
                            )
                            readerScreen(
                                onBackClick = { navController.popBackStack() },
                                expressiveMotion = expressiveMotion,
                            )
                            licensesScreen(
                                onBackClick = { navController.popBackStack() },
                            )
                        }
                    }
                }

                // Consent-first crash reporting prompts, only once onboarding is
                // behind us (or a pending report exists) so they never compete with the wizard.
                if (completed == true || state.hasPendingCrashReport) {
                    // Update prompt queues behind crash consent: only once
                    // consent is settled does CrashPrompts go silent.
                    if (state.crashConsentAsked && !state.hasPendingCrashReport) {
                        UpdatePromptHost(viewModel = viewModel)
                    }
                    CrashPrompts(
                        asked = state.crashConsentAsked,
                        enabled = state.crashReportingEnabled,
                        hasPendingReport = state.hasPendingCrashReport,
                        onEnable = { viewModel.setCrashReporting(true) },
                        onDecline = { viewModel.dismissCrashConsent() },
                        onShared = { viewModel.markCrashReportShared() },
                        onDiscard = { viewModel.discardCrashReports() },
                        reportText = { viewModel.crashReportText() },
                    )
                }
            }
        }
    }
}

@Suppress("unused")
private fun NavDestination.isOnboarding(): Boolean =
    route?.substringAfterLast('.') == "OnboardingRoute"

private fun NavDestination.isMain(): Boolean =
    route?.substringAfterLast('.') == "MainRoute"

/**
 * System-bar glyphs follow the Compose theme: light glyphs on dark theme and
 * vice versa, regardless of the system night mode (which can disagree when
 * the user forces a theme).
 */
@Composable
private fun SystemBarGlyphs(darkTheme: Boolean) {
    val context = LocalContext.current
    SideEffect {
        val window = (context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !darkTheme
            isAppearanceLightNavigationBars = !darkTheme
        }
    }
}
