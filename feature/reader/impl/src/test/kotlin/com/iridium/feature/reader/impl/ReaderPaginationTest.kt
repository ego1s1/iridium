package com.iridium.feature.reader.impl

import com.iridium.core.fakes.FakeClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.mediatype.MediaType
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Fixed book-wide page totals: total page count equals the publication's
 * position table size and never changes across chapters or locator updates.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReaderPaginationTest {

    private val store = ReaderSessionStore()
    private val tracker = ReaderPositionTracker(store, FakeClock())

    @Test
    fun `position table provides fixed total immediately`() {
        assertFalse(tracker.hasPagination)
        tracker.replaceAll(List(692) { locator("ch1.xhtml", it / 692.0, position = it + 1) })
        assertTrue(tracker.hasPagination)
        assertEquals(0 to 692, tracker.indexAndCount())
    }

    @Test
    fun `total stays fixed across chapter transitions`() {
        tracker.replaceAll(
            listOf(
                locator("cover.xhtml", 0.0, position = 1),
                locator("ch1.xhtml", 0.0, position = 2),
                locator("ch1.xhtml", 0.5, position = 3),
                locator("ch2.xhtml", 0.0, position = 4),
            ),
        )

        store.onLocator(locator("cover.xhtml", 0.0, position = 1))
        assertEquals(0 to 4, tracker.indexAndCount())

        store.onLocator(locator("ch1.xhtml", 0.5, position = 3))
        assertEquals(2 to 4, tracker.indexAndCount())

        store.onLocator(locator("ch2.xhtml", 0.0, position = 4))
        assertEquals(3 to 4, tracker.indexAndCount())
    }

    @Test
    fun `currentProgress tracks fixed position index`() {
        tracker.replaceAll(List(5) { locator("ch1.xhtml", it / 4.0, position = it + 1) })
        store.onLocator(locator("ch1.xhtml", 0.5, position = 3))
        assertEquals(0.5f, tracker.currentProgress() ?: -1f, 0.001f)
    }

    private fun locator(
        href: String,
        progression: Double?,
        position: Int? = null,
    ): Locator = Locator(
        href = Url(href)!!,
        mediaType = MediaType.XHTML,
        title = null,
        locations = Locator.Locations(
            fragments = emptyList(),
            progression = progression,
            position = position,
            totalProgression = progression,
        ),
        text = Locator.Text(),
    )
}
