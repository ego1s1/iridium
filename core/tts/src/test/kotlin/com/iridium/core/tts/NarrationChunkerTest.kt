package com.iridium.core.tts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NarrationChunkerTest {

    private fun chapter(plainText: String) = NarrationChapter(
        href = "chapter-1.xhtml",
        title = null,
        plainText = plainText,
    )

    private fun texts(plainText: String): List<String> =
        NarrationChunker.chunk(chapter(plainText)).map { it.text }

    @Test
    fun `paragraphs split and empties are dropped`() {
        val plainText = "\n\nFirst paragraph here.\n\n\n   \nSecond paragraph here.\n"
        assertEquals(
            listOf("First paragraph here.", "Second paragraph here."),
            texts(plainText),
        )
    }

    @Test
    fun `segments do not cross paragraph boundaries`() {
        assertEquals(
            listOf("Short one.", "Short two."),
            texts("Short one.\nShort two."),
        )
    }

    @Test
    fun `blank chapter yields no segments`() {
        assertEquals(emptyList<String>(), texts("\n\n   \n"))
    }

    @Test
    fun `short sentences merge into one segment`() {
        assertEquals(
            listOf("One. Two! Three? Four"),
            texts("One. Two! Three? Four"),
        )
    }

    @Test
    fun `sentence split keeps terminators attached`() {
        val first = "alpha ".repeat(90).trim() + "."
        val second = "beta ".repeat(90).trim() + "!"
        assertEquals(listOf(first, second), texts("$first $second"))
    }

    @Test
    fun `abbreviations and decimals do not end a segment`() {
        val sentence = "Mr. Smith met Dr. Lee on St. Paul Street and paid 3.14 dollars, " +
            "e.g. in coins, for " + "shiny red apples ".repeat(40) + "today."
        val segments = texts(sentence)
        assertTrue(segments.first().startsWith("Mr. Smith met Dr. Lee"))
        assertTrue(segments.first().length > 300)
        assertTrue(segments.none { it == "Mr." || it == "Dr." })
        assertTrue(segments.none { it.endsWith("3.") })
        assertEquals(sentence, segments.joinToString(" "))
    }

    @Test
    fun `long sentence splits under the cap`() {
        val sentence = "word ".repeat(200).trim() + "."
        val segments = texts(sentence)
        assertTrue(segments.size > 1)
        assertTrue(segments.all { it.length <= 600 })
        assertEquals(sentence, segments.joinToString(" "))
    }

    @Test
    fun `long sentence without spaces hard splits at the limit`() {
        val sentence = "a".repeat(1300)
        val segments = texts(sentence)
        assertEquals(listOf(600, 600, 100), segments.map { it.length })
        assertEquals(sentence, segments.joinToString(""))
    }

    @Test
    fun `joining segments reproduces the normalized input`() {
        val plainText = "Mr. Smith paid 3.14 dollars.\n\n" +
            "He said, e.g. quietly, that it was done! Was it? Yes.\n\n\n" +
            "Final   line\twith    spaces and no terminator"
        val expected = "Mr. Smith paid 3.14 dollars. " +
            "He said, e.g. quietly, that it was done! Was it? Yes. " +
            "Final line with spaces and no terminator"
        assertEquals(expected, texts(plainText).joinToString(" "))
    }

    @Test
    fun `word offsets tile a mixed multi-paragraph chapter exactly once`() {
        val longParagraph = "word ".repeat(200).trim() + "."
        val plainText = "Alpha beta gamma. Delta epsilon.\n\n$longParagraph\n\n\nFinal short paragraph here."
        val segments = NarrationChunker.chunk(chapter(plainText))

        assertTrue(segments.size > 2)
        val totalWords = plainText.split(Regex("\\s+")).count { it.isNotEmpty() }
        assertEquals(totalWords, segments.sumOf { it.wordCount })

        var expectedStart = 0
        for (segment in segments) {
            assertEquals(expectedStart, segment.startWordIndex)
            assertEquals(
                segment.text.split(Regex("\\s+")).count { it.isNotEmpty() },
                segment.wordCount,
            )
            expectedStart += segment.wordCount
        }
        assertEquals(totalWords, expectedStart)

        val expected = "Alpha beta gamma. Delta epsilon. $longParagraph Final short paragraph here."
        assertEquals(expected, segments.joinToString(" ") { it.text })
    }

    @Test
    fun `word offsets are cumulative across paragraphs`() {
        val segments = NarrationChunker.chunk(
            chapter("One two three. Four five.\nSix seven.\n\nEight nine ten eleven."),
        )
        assertEquals(
            listOf(0 to 5, 5 to 2, 7 to 4),
            segments.map { it.startWordIndex to it.wordCount },
        )
    }

    @Test
    fun `segment indices are sequential and chapter segments match the chunker`() {
        val chapter = chapter("First one.\nSecond one.\nThird one.")
        val segments = chapter.segments
        assertEquals(listOf(0, 1, 2), segments.map { it.indexInChapter })
        assertEquals(
            listOf("chapter-1.xhtml", "chapter-1.xhtml", "chapter-1.xhtml"),
            segments.map { it.chapterHref },
        )
        assertEquals(NarrationChunker.chunk(chapter), segments)
    }
}
