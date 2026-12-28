package com.iridium.core.tts

/**
 * Estimates which word of a segment is being spoken at a given playback time.
 *
 * Words are weighted by character length plus one, so longer words occupy
 * proportionally more of the segment duration. The estimate is pure and
 * best-effort, for highlight display rather than exact synchronization.
 */
object WordTiming {

    private val WHITESPACE_RUN = Regex("\\s+")

    /**
     * Returns the zero-based index of the word in [text] spoken at [elapsedMs]
     * into a segment of [durationMs]. Elapsed time is clamped into the
     * segment, so the end of the segment returns the last word. A
     * non-positive duration or empty text returns zero.
     */
    fun wordOffsetAt(text: String, elapsedMs: Long, durationMs: Long): Int {
        if (durationMs <= 0) return 0
        val words = text.split(WHITESPACE_RUN).filter { it.isNotEmpty() }
        if (words.isEmpty()) return 0
        val clampedElapsedMs = elapsedMs.coerceIn(0, durationMs)
        if (clampedElapsedMs == 0L) return 0
        if (clampedElapsedMs == durationMs) return words.lastIndex

        val weights = words.map { it.length + 1L }
        val totalWeight = weights.sum()
        val target = clampedElapsedMs * totalWeight / durationMs
        var cumulative = 0L
        for ((index, weight) in weights.withIndex()) {
            cumulative += weight
            if (cumulative > target) return index
        }
        return words.lastIndex
    }
}
