package com.iridium.feature.reader.impl

import com.iridium.core.common.AppClock
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.readium.r2.shared.publication.Locator

/**
 * Fixed page counting for the reader, backed by Readium's publication
 * position table (`publication.positions()`).
 *
 * Every EPUB gets a deterministic, fixed total page count (`positions.size`)
 * independent of typography, viewport size, or visited chapters. The current
 * page index updates from the live [Locator] as the user turns pages, scrolls,
 * jumps via the TOC, or scrubs the slider.
 */
internal class ReaderPositionTracker(
    private val store: ReaderSessionStore,
    private val clock: AppClock,
) {

    /** Last programmatic jump (open/seek/TOC): locator ticks inside the grace window are its own echo. */
    private var lastProgrammaticNavMs: Long = 0L

    private var positionsCache: List<Locator> = emptyList()
    private var indicesByChapter: Map<String, List<Int>> = emptyMap()
    private val _positionsVersion = MutableStateFlow(0)
    val positionsVersion: StateFlow<Int> = _positionsVersion.asStateFlow()

    /** Sticky chapter title: locators between TOC anchors keep the last one. */
    private var lastChapterTitle: String? = null

    /** True once the fixed position table is loaded. */
    val hasPagination: Boolean get() = positionsCache.isNotEmpty()

    fun replaceAll(positions: List<Locator>) {
        positionsCache = positions
        val byChapter = HashMap<String, MutableList<Int>>()
        positions.forEachIndexed { index, locator ->
            val key = normalizeHref(locator.href.toString())
            byChapter.getOrPut(key) { mutableListOf() }.add(index)
        }
        indicesByChapter = byChapter
        _positionsVersion.value += 1
    }

    /**
     * Current chapter title for [toc], resolved from the live locator. Sticky
     * between anchors so the label never blanks out mid-chapter.
     */
    fun chapterTitle(toc: List<com.iridium.core.model.TocEntry>): String? {
        val href = store.latestLocator.value?.href?.toString()
        if (href != null) {
            val file = href.substringBefore('#').substringAfterLast('/')
            // Last match wins: subsections in the same file resolve deep.
            val match = toc.lastOrNull {
                it.href.substringBefore('#').substringAfterLast('/') == file
            }
            if (match != null && match.title.isNotBlank()) lastChapterTitle = match.title
        }
        return lastChapterTitle
    }

    fun markProgrammaticNav() {
        lastProgrammaticNavMs = clock.uptimeNow()
    }

    fun withinNavGrace(windowMs: Long): Boolean =
        clock.uptimeNow() - lastProgrammaticNavMs <= windowMs

    /**
     * 0-based page index and fixed book-wide page total for the counter.
     *
     * Resolves the current page from the live [Locator] against the fixed
     * position table:
     * 1. Explicit 1-based `locations.position` if present.
     * 2. Matching chapter `href` + in-chapter `locations.progression`.
     * 3. Book-wide `locations.totalProgression`.
     */
    fun indexAndCount(): Pair<Int, Int> {
        val total = positionsCache.size
        if (total <= 0) return 0 to 0
        val locator = store.latestLocator.value ?: return 0 to total

        val explicitPosition = locator.locations.position
        if (explicitPosition != null) {
            return (explicitPosition - 1).coerceIn(0, total - 1) to total
        }

        val chapterIndices = indicesByChapter[normalizeHref(locator.href.toString())]
        if (!chapterIndices.isNullOrEmpty()) {
            val progression = locator.locations.progression?.takeIf { it.isFinite() }
            if (progression != null) {
                var matched = chapterIndices.first()
                for (index in chapterIndices) {
                    val posProg = positionsCache[index].locations.progression
                    if (posProg != null && posProg <= progression + PROGRESSION_EPSILON) {
                        matched = index
                    } else if (posProg != null && posProg > progression + PROGRESSION_EPSILON) {
                        break
                    }
                }
                return matched to total
            }
            return chapterIndices.first() to total
        }

        val totalProgression = locator.locations.totalProgression?.takeIf { it.isFinite() }
        if (totalProgression != null) {
            val index = (totalProgression * (total - 1)).roundToInt().coerceIn(0, total - 1)
            return index to total
        }

        return 0 to total
    }

    /**
     * Continuous reading position for persistence, derived from the fixed
     * position index. Used only when the locator itself carries no
     * `totalProgression`.
     */
    fun currentProgress(): Float? {
        val (index, total) = indexAndCount()
        if (total <= 1) return null
        return (index.toFloat() / (total - 1)).coerceIn(0f, 1f)
    }

    /** Slider seek: jumps the navigator to the fixed position table entry. */
    fun seekTo(progression: Float) {
        val nav = store.navigator ?: return
        val positions = positionsCache
        if (positions.isEmpty()) return
        markProgrammaticNav()
        val index = (progression.coerceIn(0f, 1f) * (positions.size - 1)).roundToInt()
            .coerceIn(0, positions.size - 1)
        nav.go(positions[index])
    }

    /**
     * Performs one page step. The slide itself is drawn by the UI (it needs a
     * snapshot of the outgoing page); this only advances the navigator.
     */
    fun completeTurn(forward: Boolean): Boolean {
        val nav = store.navigator ?: return false
        markProgrammaticNav()
        return if (forward) nav.goForward(false) else nav.goBackward(false)
    }

    private companion object {
        const val PROGRESSION_EPSILON = 1e-6

        fun normalizeHref(href: String): String = href.substringBefore('#')
    }
}
