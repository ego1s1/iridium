package com.iridium.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.iridium.core.data.UpdateChannel
import com.iridium.core.data.UpdateChecker
import com.iridium.core.fakes.TestPreferencesDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class IridiumAppViewModelTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val testDispatcher = UnconfinedTestDispatcher()
    private val originalHandler = Thread.getDefaultUncaughtExceptionHandler()
    private lateinit var crashReporter: CrashReporter
    private lateinit var preferences: TestPreferencesDataSource

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context.getSharedPreferences("iridium_boot", Context.MODE_PRIVATE).edit().clear().apply()
        crashReporter = CrashReporter(context, Dispatchers.Unconfined)
        preferences = TestPreferencesDataSource()
    }

    @After
    fun tearDown() {
        crashReporter.uninstall()
        Thread.setDefaultUncaughtExceptionHandler(originalHandler)
        Dispatchers.resetMain()
    }

    private fun createViewModel() = IridiumAppViewModel(
        context = context,
        preferences = preferences,
        crashReporter = crashReporter,
        updateChecker = UpdateChecker(testDispatcher, UpdateChannel.PLAY),
        deepLinkNavigator = DeepLinkNavigator(),
    )

    private fun TestScope.collectUiState(viewModel: IridiumAppViewModel) =
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

    @Test
    fun `first launch suppresses crash consent even after onboarding completes`() = runTest {
        crashReporter.clearAll()
        val viewModel = createViewModel()
        collectUiState(viewModel)

        assertTrue(viewModel.uiState.value.crashConsentAsked)

        preferences.setOnboardingCompleted(true)
        assertTrue(viewModel.uiState.value.crashConsentAsked)
        assertFalse(preferences.crashReportingAsked.first())
    }

    @Test
    fun `subsequent launch prompts for crash consent when not yet asked`() = runTest {
        crashReporter.clearAll()
        preferences.setOnboardingCompleted(true)
        val viewModel = createViewModel()
        collectUiState(viewModel)

        assertFalse(viewModel.uiState.value.crashConsentAsked)

        viewModel.dismissCrashConsent()
        assertTrue(viewModel.uiState.value.crashConsentAsked)
        assertTrue(preferences.crashReportingAsked.first())
    }

    @Test
    fun `enabling crash reporting installs handler and surfaces pending report`() = runTest {
        crashReporter.clearAll()
        preferences.setOnboardingCompleted(true)
        Thread.setDefaultUncaughtExceptionHandler { _, _ -> }

        val firstSession = createViewModel()
        collectUiState(firstSession)
        firstSession.setCrashReporting(true)

        assertTrue(firstSession.uiState.value.crashReportingEnabled)
        assertTrue(firstSession.uiState.value.crashConsentAsked)

        Thread.getDefaultUncaughtExceptionHandler()!!
            .uncaughtException(Thread.currentThread(), IllegalStateException("boom"))
        crashReporter.uninstall()

        val nextSession = createViewModel()
        collectUiState(nextSession)

        assertTrue(nextSession.uiState.value.hasPendingCrashReport)
        assertNotNull(nextSession.crashReportText())
    }

    @Test
    fun `pending crash report is not suppressed on first launch`() = runTest {
        crashReporter.clearAll()
        Thread.setDefaultUncaughtExceptionHandler { _, _ -> }
        crashReporter.install()
        Thread.getDefaultUncaughtExceptionHandler()!!
            .uncaughtException(Thread.currentThread(), RuntimeException("crash"))
        crashReporter.uninstall()

        val viewModel = createViewModel()
        collectUiState(viewModel)

        assertTrue(viewModel.uiState.value.hasPendingCrashReport)
        assertFalse(viewModel.uiState.value.crashConsentAsked)
    }
}
