package com.iridium.core.tts

/** Splits chapter plain text into speakable segments of at most [MAX_SEGMENT_CHARS] characters. */
object NarrationChunker {

    const val MAX_SEGMENT_CHARS = 600

    private val WHITESPACE_RUN = Regex("\\s+")
    private val ABBREVIATIONS = listOf("Mr.", "Mrs.", "Dr.", "St.", "e.g.", "i.e.")

    fun chunk(chapter: NarrationChapter): List<NarrationSegment> {
        val texts = mutableListOf<String>()
        for (rawParagraph in chapter.plainText.split('\n')) {
            val paragraph = rawParagraph.replace(WHITESPACE_RUN, " ").trim()
            if (paragraph.isEmpty()) continue
            val pieces = mutableListOf<String>()
            for (sentence in splitSentences(paragraph)) {
                pieces.addAll(splitLong(sentence))
            }
            texts.addAll(mergeShort(pieces))
        }
        val segments = mutableListOf<NarrationSegment>()
        var nextWordIndex = 0
        texts.forEachIndexed { index, text ->
            val wordCount = countWords(text)
            segments.add(
                NarrationSegment(
                    chapterHref = chapter.href,
                    indexInChapter = index,
                    text = text,
                    startWordIndex = nextWordIndex,
                    wordCount = wordCount,
                ),
            )
            nextWordIndex += wordCount
        }
        return segments
    }

    private fun countWords(text: String): Int =
        text.split(WHITESPACE_RUN).count { it.isNotEmpty() }

    private fun splitSentences(paragraph: String): List<String> {
        val sentences = mutableListOf<String>()
        var start = 0
        for (end in sentenceEnds(paragraph)) {
            sentences.add(paragraph.substring(start, end).trim())
            start = end
        }
        if (start < paragraph.length) {
            sentences.add(paragraph.substring(start).trim())
        }
        return sentences.filter { it.isNotEmpty() }
    }

    private fun sentenceEnds(paragraph: String): List<Int> {
        val ends = mutableListOf<Int>()
        for (index in paragraph.indices) {
            if (isSentenceEnd(paragraph, index) && !isGuardedTerminator(paragraph, index)) {
                ends.add(index + 1)
            }
        }
        return ends
    }

    private fun isSentenceEnd(paragraph: String, index: Int): Boolean {
        val char = paragraph[index]
        val isTerminator = char == '.' || char == '!' || char == '?'
        val atEnd = index == paragraph.lastIndex
        val followedBySpace = index + 1 < paragraph.length && paragraph[index + 1].isWhitespace()
        return isTerminator && (atEnd || followedBySpace)
    }

    private fun isGuardedTerminator(paragraph: String, index: Int): Boolean {
        if (paragraph[index] != '.') return false
        return isDecimalPoint(paragraph, index) || isAbbreviation(paragraph, index)
    }

    private fun isDecimalPoint(paragraph: String, index: Int): Boolean {
        val digitBefore = index > 0 && paragraph[index - 1].isDigit()
        val digitAfter = index + 1 < paragraph.length && paragraph[index + 1].isDigit()
        return digitBefore && digitAfter
    }

    private fun isAbbreviation(paragraph: String, dotIndex: Int): Boolean {
        val prefix = paragraph.substring(0, dotIndex + 1)
        for (abbreviation in ABBREVIATIONS) {
            if (prefix.endsWith(abbreviation, ignoreCase = true)) {
                val before = prefix.length - abbreviation.length
                if (before == 0 || prefix[before - 1] == ' ') return true
            }
        }
        return false
    }

    private fun splitLong(sentence: String): List<String> {
        if (sentence.length <= MAX_SEGMENT_CHARS) return listOf(sentence)
        val pieces = mutableListOf<String>()
        var remainder = sentence
        while (remainder.length > MAX_SEGMENT_CHARS) {
            val window = remainder.substring(0, MAX_SEGMENT_CHARS)
            val cut = window.lastIndexOf(' ')
            if (cut > 0) {
                pieces.add(remainder.substring(0, cut))
                remainder = remainder.substring(cut + 1).trimStart()
            } else {
                pieces.add(window)
                remainder = remainder.substring(MAX_SEGMENT_CHARS).trimStart()
            }
        }
        if (remainder.isNotEmpty()) pieces.add(remainder)
        return pieces
    }

    private fun mergeShort(pieces: List<String>): List<String> {
        val merged = mutableListOf<String>()
        var current: String? = null
        for (piece in pieces) {
            val existing = current
            if (existing == null) {
                current = piece
            } else if (existing.length + 1 + piece.length <= MAX_SEGMENT_CHARS) {
                current = "$existing $piece"
            } else {
                merged.add(existing)
                current = piece
            }
        }
        if (current != null) merged.add(current)
        return merged
    }
}
