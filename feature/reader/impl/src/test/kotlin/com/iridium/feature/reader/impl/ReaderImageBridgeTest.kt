package com.iridium.feature.reader.impl

import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderImageBridgeTest {

    @Test
    fun `image tap script reports src to the bridge`() {
        val js = ReaderImageBridge.imageTapScript()
        assertTrue(js.contains("document.addEventListener('click'"))
        assertTrue(js.contains("IridiumReader.onImageTap"))
        assertTrue(js.contains("img.currentSrc || img.src"))
    }

    @Test
    fun `script binds document delegation once`() {
        val js = ReaderImageBridge.imageTapScript()
        assertTrue(js.contains("__iridiumImageDelegated"))
        // Link-wrapped images defer to normal link handling.
        assertTrue(js.contains("closest('a[href]')"))
    }
}
