package com.iridium.feature.reader.impl

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Focused unit coverage for the [chromeZoneForTap] fixed-thirds zone map.
 * Pure function — direct assertions, no Compose runtime, plain JUnit.
 */
class ChromeTapZoneTest {

    private val third = 1f / 3f
    private val twoThirds = 2f / 3f

    @Test
    fun `zones split into prev menu next thirds`() {
        assertEquals(ChromeTapZone.PREV, chromeZoneForTap(0.1f, 0.5f))
        assertEquals(ChromeTapZone.MENU, chromeZoneForTap(0.5f, 0.5f))
        assertEquals(ChromeTapZone.NEXT, chromeZoneForTap(0.9f, 0.5f))
    }

    @Test
    fun `invert switch mirrors the thirds`() {
        assertEquals(ChromeTapZone.NEXT, chromeZoneForTap(0.1f, 0.5f, invertTaps = true))
        assertEquals(ChromeTapZone.MENU, chromeZoneForTap(0.5f, 0.5f, invertTaps = true))
        assertEquals(ChromeTapZone.PREV, chromeZoneForTap(0.9f, 0.5f, invertTaps = true))
    }

    @Test
    fun `top strip always toggles chrome`() {
        assertEquals(ChromeTapZone.MENU, chromeZoneForTap(0.1f, 0.01f))
        assertEquals(ChromeTapZone.MENU, chromeZoneForTap(0.9f, 0.049f))
        assertEquals(ChromeTapZone.MENU, chromeZoneForTap(0.1f, 0.01f, invertTaps = true))
    }

    @Test
    fun `top strip boundary is strict at five percent`() {
        // y = 0.05 escapes the strip; the thirds apply (left third = PREV).
        assertEquals(ChromeTapZone.PREV, chromeZoneForTap(0.1f, 0.05f))
        assertEquals(ChromeTapZone.MENU, chromeZoneForTap(0.1f, 0.049f))
    }

    @Test
    fun `third boundaries fall back to menu`() {
        assertEquals(ChromeTapZone.MENU, chromeZoneForTap(third, 0.5f))
        assertEquals(ChromeTapZone.MENU, chromeZoneForTap(twoThirds, 0.5f))
        // Just inside the outer thirds navigates.
        assertEquals(ChromeTapZone.PREV, chromeZoneForTap(third - 0.01f, 0.5f))
        assertEquals(ChromeTapZone.NEXT, chromeZoneForTap(twoThirds + 0.01f, 0.5f))
    }

    @Test
    fun `out-of-range fractions clamp to the surface edges`() {
        assertEquals(ChromeTapZone.PREV, chromeZoneForTap(-1f, 0.5f))
        assertEquals(ChromeTapZone.NEXT, chromeZoneForTap(2f, 0.5f))
        // Negative y clamps into the top strip.
        assertEquals(ChromeTapZone.MENU, chromeZoneForTap(0.1f, -0.5f))
        assertEquals(ChromeTapZone.MENU, chromeZoneForTap(0.1f, -0.5f, invertTaps = true))
    }

    @Test
    fun `rtl and invertTaps matrix resolves outer thirds independently`() {
        // LTR normal
        assertEquals(ChromeTapZone.PREV, chromeZoneForTap(0.1f, 0.5f, invertTaps = false, rtl = false))
        assertEquals(ChromeTapZone.NEXT, chromeZoneForTap(0.9f, 0.5f, invertTaps = false, rtl = false))
        // LTR inverted
        assertEquals(ChromeTapZone.NEXT, chromeZoneForTap(0.1f, 0.5f, invertTaps = true, rtl = false))
        assertEquals(ChromeTapZone.PREV, chromeZoneForTap(0.9f, 0.5f, invertTaps = true, rtl = false))
        // RTL normal
        assertEquals(ChromeTapZone.NEXT, chromeZoneForTap(0.1f, 0.5f, invertTaps = false, rtl = true))
        assertEquals(ChromeTapZone.PREV, chromeZoneForTap(0.9f, 0.5f, invertTaps = false, rtl = true))
        // RTL inverted (cancels back to LTR tap sides)
        assertEquals(ChromeTapZone.PREV, chromeZoneForTap(0.1f, 0.5f, invertTaps = true, rtl = true))
        assertEquals(ChromeTapZone.NEXT, chromeZoneForTap(0.9f, 0.5f, invertTaps = true, rtl = true))
    }

    @Test
    fun `rtl and invertTaps always keep center third as menu`() {
        for (rtl in listOf(false, true)) {
            for (invert in listOf(false, true)) {
                assertEquals(ChromeTapZone.MENU, chromeZoneForTap(0.5f, 0.5f, invertTaps = invert, rtl = rtl))
            }
        }
    }
}
