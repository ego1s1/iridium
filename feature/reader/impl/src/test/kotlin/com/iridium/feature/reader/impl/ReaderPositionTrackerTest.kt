package com.iridium.feature.reader.impl

import com.iridium.core.fakes.FakeClock
import com.iridium.core.model.TocEntry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.mediatype.MediaType
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Fixed page index resolution against the publication position table.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReaderPositionTrackerTest {

    private val store = ReaderSessionStore()
    private val tracker = ReaderPositionTracker(store, FakeClock())

    @Test
    fun `explicit position resolves directly to 0-based index`() {
        tracker.replaceAll(List(10) { locator(href = "ch1.xhtml", progression = it / 10.0, position = it + 1) })
        store.onLocator(locator("ch1.xhtml", 0.0, position = 1))
        assertEquals(0 to 10, tracker.indexAndCount())

        store.onLocator(locator("ch1.xhtml", 0.4, position = 5))
        assertEquals(4 to 10, tracker.indexAndCount())

        store.onLocator(locator("ch1.xhtml", 0.9, position = 10))
        assertEquals(9 to 10, tracker.indexAndCount())
    }

    @Test
    fun `locator without explicit position resolves by chapter href and progression`() {
        tracker.replaceAll(
            listOf(
                locator("ch1.xhtml", 0.0),
                locator("ch1.xhtml", 0.5),
                locator("ch2.xhtml", 0.0),
                locator("ch2.xhtml", 0.5),
                locator("ch2.xhtml", 0.9),
            ),
        )

        store.onLocator(locator("ch2.xhtml", 0.6))
        assertEquals(3 to 5, tracker.indexAndCount())

        store.onLocator(locator("ch2.xhtml#sec1", 0.95))
        assertEquals(4 to 5, tracker.indexAndCount())
    }

    @Test
    fun `a chapter without progression resolves to its first fixed page`() {
        tracker.replaceAll(
            listOf(
                locator("ch1.xhtml", null),
                locator("ch1.xhtml", null),
                locator("ch2.xhtml", 0.5),
                locator("ch2.xhtml", 0.9),
            ),
        )

        store.onLocator(locator("ch2.xhtml", null))
        assertEquals(2 to 4, tracker.indexAndCount())
    }

    @Test
    fun `unknown href falls back to totalProgression`() {
        tracker.replaceAll(List(5) { locator(href = "ch1.xhtml", progression = it / 5.0) })
        store.onLocator(locator("other.xhtml", progression = null, totalProgression = 0.5))
        assertEquals(2 to 5, tracker.indexAndCount())
    }

    @Test
    fun `an empty table resolves to zero`() {
        store.onLocator(locator(href = "ch1.xhtml", progression = 0.5))
        assertEquals(0 to 0, tracker.indexAndCount())
    }

    @Test
    fun `chapter title resolves from the toc and stays while between anchors`() {
        val toc = listOf(
            TocEntry(href = "Text/ch1.xhtml", title = "Foreword"),
            TocEntry(href = "Text/ch2.xhtml", title = "Chapter Two"),
            TocEntry(href = "Text/ch2.xhtml#part2", title = "Part Two"),
        )
        store.onLocator(locator("Text/ch2.xhtml", 0.4))
        assertEquals("Part Two", tracker.chapterTitle(toc))

        // An href the TOC does not list keeps the last known chapter.
        store.onLocator(locator("Text/ch2.xhtml?split=1", 0.5))
        assertEquals("Part Two", tracker.chapterTitle(toc))
    }

    @Test
    fun `chapter title is null before any locator`() {
        assertEquals(null, tracker.chapterTitle(listOf(TocEntry("Text/ch1.xhtml", "One"))))
    }

    @Test
    fun `isAtTurnBoundary catches index and totalProgression endpoints`() {
        tracker.replaceAll(List(5) { locator(href = "ch1.xhtml", progression = it / 4.0, position = it + 1) })

        // First page by index.
        store.onLocator(locator("ch1.xhtml", progression = 0.0, position = 1, totalProgression = 0.0))
        assertEquals(true, tracker.isAtTurnBoundary(-1))
        assertEquals(false, tracker.isAtTurnBoundary(1))

        // Middle page.
        store.onLocator(locator("ch1.xhtml", progression = 0.5, position = 3, totalProgression = 0.5))
        assertEquals(false, tracker.isAtTurnBoundary(-1))
        assertEquals(false, tracker.isAtTurnBoundary(1))

        // Last page by index.
        store.onLocator(locator("ch1.xhtml", progression = 1.0, position = 5, totalProgression = 1.0))
        assertEquals(false, tracker.isAtTurnBoundary(-1))
        assertEquals(true, tracker.isAtTurnBoundary(1))

        // Drifted index (4 of 5) but totalProgression already at the end.
        store.onLocator(locator("ch1.xhtml", progression = 1.0, position = 4, totalProgression = 0.9995))
        assertEquals(true, tracker.isAtTurnBoundary(1))
        assertEquals(false, tracker.isAtTurnBoundary(-1))

        // Drifted index (2 of 5) but totalProgression already at the start.
        store.onLocator(locator("ch1.xhtml", progression = 0.0, position = 2, totalProgression = 0.0005))
        assertEquals(true, tracker.isAtTurnBoundary(-1))
        assertEquals(false, tracker.isAtTurnBoundary(1))
    }

    @Test
    fun `chapter index range and total count resolve from the fixed table`() {
        tracker.replaceAll(
            listOf(
                locator("ch1.xhtml", 0.0),
                locator("ch1.xhtml", 0.5),
                locator("ch2.xhtml", 0.0),
                locator("ch2.xhtml", 0.5),
                locator("ch2.xhtml", 0.9),
            ),
        )

        assertEquals(0..1, tracker.chapterIndexRange("ch1.xhtml"))
        assertEquals(2..4, tracker.chapterIndexRange("ch2.xhtml#sec1"))
        assertEquals(null, tracker.chapterIndexRange("ch3.xhtml"))
        assertEquals(5, tracker.totalPositionCount())
    }

    @Test
    fun `chapter index range is null before the table loads`() {
        assertEquals(null, tracker.chapterIndexRange("ch1.xhtml"))
        assertEquals(0, tracker.totalPositionCount())
    }

    private fun locator(
        href: String,
        progression: Double?,
        position: Int? = null,
        totalProgression: Double? = progression,
    ): Locator = Locator(
        href = Url(href)!!,
        mediaType = MediaType.XHTML,
        title = null,
        locations = Locator.Locations(
            fragments = emptyList(),
            progression = progression,
            position = position,
            totalProgression = totalProgression,
        ),
        text = Locator.Text(),
    )
}
