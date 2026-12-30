package com.iridium.feature.reader.impl

import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The store is the single source of truth for "safe to attach the navigator
 * host". These tests pin the flag machine; the `publish` transition itself is
 * exercised by the ViewModel tests, which drive a real open.
 */
class ReaderSessionStoreTest {

    private val store = ReaderSessionStore()

    @Test
    fun `a fresh store is not ready and nothing is in flight`() {
        assertFalse(store.sessionReady.value)
        assertFalse(store.openInFlight.value)
        assertNull(store.navigatorFactory)
    }

    @Test
    fun `starting an open blocks attachment until it publishes`() {
        store.beginOpen()

        assertFalse("no factory exists yet, so the host must not attach", store.sessionReady.value)
        assertTrue("a slow open must not look like a lost session", store.openInFlight.value)
        assertNull(store.navigatorFactory)
    }

    @Test
    fun `a failed open leaves nothing in flight and nothing ready`() {
        store.beginOpen()
        store.failOpen()

        assertFalse(store.sessionReady.value)
        assertFalse(store.openInFlight.value)
        assertNull(store.navigatorFactory)
    }

    @Test
    fun `clearing resets both flags`() {
        store.beginOpen()
        store.clear()

        assertFalse(store.sessionReady.value)
        assertFalse(store.openInFlight.value)
    }

    @Test
    fun `beginning a new open cannot leave the previous session attachable`() {
        store.beginOpen()
        // Whatever happened before, a new open must not be attachable until
        // it publishes: otherwise the host could bind to a stale factory.
        store.beginOpen()

        assertFalse(store.sessionReady.value)
        assertTrue(store.openInFlight.value)
    }

    @Test
    fun `restore wait fails when no open ever begins`() = runTest {
        val ready = MutableStateFlow(false)
        val inFlight = MutableStateFlow(false)

        val deferred = async { awaitSessionAfterRestore(ready, inFlight, graceMs = 1_000) }
        advanceTimeBy(1_001)
        runCurrent()

        assertFalse("a fragment restored with no reopening ViewModel is truly lost", deferred.await())
    }

    @Test
    fun `restore wait succeeds when an open begins in grace and publishes late`() = runTest {
        val ready = MutableStateFlow(false)
        val inFlight = MutableStateFlow(false)

        val deferred = async { awaitSessionAfterRestore(ready, inFlight, graceMs = 1_000) }
        // The restored ViewModel begins reopening inside the grace window;
        // the publish then takes far longer than the grace itself.
        advanceTimeBy(500)
        inFlight.value = true
        runCurrent()
        advanceTimeBy(60_000)
        ready.value = true
        runCurrent()

        assertTrue("an in-flight open must not expire with the grace window", deferred.await())
    }

    @Test
    fun `restore wait fails when an open ends unpublished`() = runTest {
        val ready = MutableStateFlow(false)
        val inFlight = MutableStateFlow(false)

        val deferred = async { awaitSessionAfterRestore(ready, inFlight, graceMs = 1_000) }
        inFlight.value = true
        runCurrent()
        inFlight.value = false
        runCurrent()

        assertFalse(deferred.await())
    }

    @Test
    fun `events are delivered as a stream`() = runTest {
        val deferred = backgroundScope.async { store.events.first() }
        // Let the collector attach before emitting: SharedFlow (replay=0)
        // only delivers to active collectors, unlike the old Channel.
        runCurrent()
        store.emit(ReaderSessionEvent.NavigatorAttached)
        assertEquals(ReaderSessionEvent.NavigatorAttached, deferred.await())
    }
}
