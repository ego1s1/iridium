package com.iridium.feature.reader.impl

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderSpeechHighlighterTest {

    @Test
    fun `wrap script guards once and numbers words in document order`() {
        val js = ReaderSpeechHighlighter.wrapScript()
        assertTrue(js.contains("__iridiumTtsWrapped"))
        assertTrue(js.contains("createTreeWalker"))
        assertTrue(js.contains("data-w"))
        assertTrue(js.contains("iridiumTtsStyle"))
    }

    @Test
    fun `wrap script skips script and style subtrees`() {
        val js = ReaderSpeechHighlighter.wrapScript()
        assertTrue(js.contains("'SCRIPT'"))
        assertTrue(js.contains("'STYLE'"))
        assertTrue(js.contains("TEXTAREA"))
    }

    @Test
    fun `set word script toggles the highlight class only, without scrolling`() {
        val js = ReaderSpeechHighlighter.setWordScript(42)
        assertTrue(js.contains("data-w=\"42\""))
        assertTrue(js.contains("classList.add('on')"))
        assertTrue(js.contains("classList.remove('on')"))
        assertFalse(js.contains("scrollIntoView"))
        assertFalse(js.contains("getBoundingClientRect"))
    }

    @Test
    fun `clear script unwraps spans and removes the style`() {
        val js = ReaderSpeechHighlighter.clearScript()
        assertTrue(js.contains("span.tts-w"))
        assertTrue(js.contains("normalize()"))
        assertTrue(js.contains("iridiumTtsStyle"))
    }
}
