package com.iridium.feature.reader.impl

import androidx.lifecycle.SavedStateHandle
import com.iridium.core.data.OpenResult
import com.iridium.core.fakes.FakeClock
import com.iridium.feature.reader.api.ReaderKeyInterceptor
import com.iridium.core.fakes.FakeOpener
import com.iridium.core.fakes.TestBooksRepository
import com.iridium.core.fakes.TestPreferencesDataSource
import com.iridium.core.testing.TestData
import com.iridium.core.testing.TestDispatcherRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Covers the "never attach the navigator host to a session that does not
 * exist" contract: a missing or unreadable book must leave the session neither
 * ready nor in flight, so the UI shows an error instead of composing a host
 * fragment with no navigator factory.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReaderViewModelTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    private val repository = TestBooksRepository()
    private val clock = FakeClock()
    private lateinit var preferences: TestPreferencesDataSource
    private lateinit var store: ReaderSessionStore
    private lateinit var viewModel: ReaderViewModel
    private val opener = FakeOpener()
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    @Before
    fun setup() {
        preferences = TestPreferencesDataSource()
        store = ReaderSessionStore()
        viewModel = ReaderViewModel(
            savedStateHandle = SavedStateHandle(mapOf("bookId" to "book-1")),
            clock = clock,
            keyInterceptor = ReaderKeyInterceptor(),
            repository = repository,
            preferences = preferences,
            opener = opener,
            dictionaryLookup = FakeDictionaryLookup(),
            speechEngine = FakeSpeechEngine(),
            narrationTextSource = testNarrationTextSource(),
            store = store,
            appScope = appScope,
        )
    }

    @After
    fun teardown() {
        appScope.cancel()
    }

    @Test
    fun `missing file routes to OpenFailed with fileMissing`() = runTest {
        repository.setBooks(listOf(TestData.book(id = "book-1")))
        opener.failure = OpenResult.FileMissing
        val missing = ReaderViewModel(
            savedStateHandle = SavedStateHandle(mapOf("bookId" to "book-1")),
            clock = FakeClock(),
            keyInterceptor = ReaderKeyInterceptor(),
            repository = repository,
            preferences = preferences,
            opener = opener,
            dictionaryLookup = FakeDictionaryLookup(),
            speechEngine = FakeSpeechEngine(),
            narrationTextSource = testNarrationTextSource(),
            store = store,
            appScope = appScope,
        )

        val state = missing.uiState.first { it is ReaderUiState.OpenFailed }
        assertTrue((state as ReaderUiState.OpenFailed).fileMissing)
    }

    @Test
    fun `parse failure routes to OpenFailed without fileMissing`() = runTest {
        repository.setBooks(listOf(TestData.book(id = "book-1")))
        opener.failure = OpenResult.ParseFailed
        val broken = ReaderViewModel(
            savedStateHandle = SavedStateHandle(mapOf("bookId" to "book-1")),
            clock = FakeClock(),
            keyInterceptor = ReaderKeyInterceptor(),
            repository = repository,
            preferences = preferences,
            opener = opener,
            dictionaryLookup = FakeDictionaryLookup(),
            speechEngine = FakeSpeechEngine(),
            narrationTextSource = testNarrationTextSource(),
            store = store,
            appScope = appScope,
        )

        val state = broken.uiState.first { it is ReaderUiState.OpenFailed }
        assertFalse((state as ReaderUiState.OpenFailed).fileMissing)
    }

    @Test
    fun `a book that is not in the library never becomes attachable`() = runTest {
        repository.setBooks(emptyList())

        viewModel.uiState.first { it == ReaderUiState.Gone }

        assertFalse("no publication was opened", store.sessionReady.value)
        assertFalse("nothing may be left in flight", store.openInFlight.value)
        assertFalse(viewModel.sessionReady.value)
    }

    // NOTE: the unreadable-file path (open fails -> failOpen -> OpenFailed) is
    // not exercised here on purpose. Driving it means calling Readium's
    // Streamer, which needs a real main looper and hangs under Robolectric.
    // The store half of that contract is covered by ReaderSessionStoreTest's
    // `a failed open leaves nothing in flight and nothing ready`.

    @Test
    fun `process death leaves the reader instead of parking on the loader`() = runTest {
        // ReaderHostFragment reports this when the in-memory publication is
        // gone, and the navigator host refuses to re-add itself afterwards.
        // Staying would leave a dummy factory behind a permanent spinner.
        // Unconfined main: the ViewModel's event collector is already
        // subscribed when it is constructed.
        dispatcherRule.runCurrent()
        store.tryEmit(ReaderSessionEvent.SessionLost)

        assertEquals(ReaderMessage.Pop, viewModel.messages.first())
    }

    @Test
    fun `session readiness is exposed straight from the store`() = runTest {
        // The UI gate must read the same value the store publishes.
        assertFalse(viewModel.sessionReady.value)
        store.beginOpen()
        assertTrue(store.openInFlight.value)
        assertFalse(viewModel.sessionReady.value)
        store.failOpen()
        assertFalse(viewModel.sessionReady.value)
    }

    @Test
    fun `tap invert and night light prefs persist through actions`() = runTest {
        viewModel.onAction(ReaderAction.SetInvertTaps(true))
        viewModel.onAction(ReaderAction.SetNightLight(true))
        viewModel.onAction(ReaderAction.SetNightLightIntensity(0.6f))

        val prefs = preferences.readerPreferences.first()
        assertTrue(prefs.invertTaps)
        assertTrue(prefs.nightLight)
        assertEquals(0.6f, prefs.nightLightIntensity, 0.0001f)
    }

    @Test
    fun `night light intensity clamps to the 0 to 1 range`() = runTest {
        viewModel.onAction(ReaderAction.SetNightLightIntensity(99f))
        assertEquals(1f, preferences.readerPreferences.first().nightLightIntensity, 0.0001f)
        viewModel.onAction(ReaderAction.SetNightLightIntensity(-99f))
        assertEquals(0f, preferences.readerPreferences.first().nightLightIntensity, 0.0001f)
    }

    @Test
    fun `rtl pref persists through action`() = runTest {
        viewModel.onAction(ReaderAction.SetRtl(true))
        assertTrue(preferences.readerPreferences.first().rtl)
        viewModel.onAction(ReaderAction.SetRtl(false))
        assertFalse(preferences.readerPreferences.first().rtl)
    }

    @Test
    fun `turn requests at boundaries emit zero page turns in ltr and rtl`() = runTest {
        val emitted = mutableListOf<Int>()
        val collectJob = kotlinx.coroutines.CoroutineScope(Dispatchers.Unconfined).launch {
            viewModel.pageTurns.collect { emitted.add(it) }
        }
        try {
            val trackerField = ReaderViewModel::class.java.getDeclaredField("positions")
            trackerField.isAccessible = true
            val tracker = trackerField.get(viewModel) as ReaderPositionTracker
            tracker.replaceAll(
                listOf(
                    testLocator("ch1.xhtml", 0.0, 1),
                    testLocator("ch1.xhtml", 0.5, 2),
                    testLocator("ch1.xhtml", 1.0, 3),
                ),
            )

            for (rtl in listOf(false, true)) {
                for (invertTaps in listOf(false, true)) {
                    viewModel.onAction(ReaderAction.SetRtl(rtl))
                    viewModel.onAction(ReaderAction.SetInvertTaps(invertTaps))
                    dispatcherRule.runCurrent()

                    // Page 0: backward must not emit.
                    clock.advanceUptimeBy(1_000L)
                    store.onLocator(testLocator("ch1.xhtml", 0.0, 1))
                    emitted.clear()
                    viewModel.onAction(ReaderAction.GoBackward())
                    dispatcherRule.runCurrent()
                    assertTrue("rtl=$rtl invert=$invertTaps page=0 backward", emitted.isEmpty())

                    // Page 1 (middle): forward emits +1.
                    clock.advanceUptimeBy(1_000L)
                    store.onLocator(testLocator("ch1.xhtml", 0.5, 2))
                    emitted.clear()
                    viewModel.onAction(ReaderAction.GoForward())
                    dispatcherRule.runCurrent()
                    assertEquals(listOf(1), emitted)

                    // Last page: forward must not emit.
                    clock.advanceUptimeBy(1_000L)
                    store.onLocator(testLocator("ch1.xhtml", 1.0, 3))
                    emitted.clear()
                    viewModel.onAction(ReaderAction.GoForward())
                    dispatcherRule.runCurrent()
                    assertTrue("rtl=$rtl invert=$invertTaps page=last forward", emitted.isEmpty())
                }
            }
        } finally {
            collectJob.cancel()
        }
    }

    private fun testLocator(href: String, progression: Double, position: Int): org.readium.r2.shared.publication.Locator =
        org.readium.r2.shared.publication.Locator(
            href = org.readium.r2.shared.util.Url(href)!!,
            mediaType = org.readium.r2.shared.util.mediatype.MediaType.XHTML,
            locations = org.readium.r2.shared.publication.Locator.Locations(
                progression = progression,
                position = position,
                totalProgression = progression,
            ),
        )
}
