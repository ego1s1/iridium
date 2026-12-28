package com.iridium.core.ttsengine

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VoiceModelStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val store: VoiceModelStore
        get() = VoiceModelStore(tempFolder.root)

    @Test
    fun `missing model is not installed`() {
        assertFalse(store.isInstalled(VOICE_ID))
    }

    @Test
    fun `partial model is not installed`() {
        val installDir = store.installDir(VOICE_ID)
        writeFile(File(installDir, "model.int8.onnx"))

        assertFalse(store.isInstalled(VOICE_ID))
    }

    @Test
    fun `complete model is installed and delete removes it`() {
        val installDir = store.installDir(VOICE_ID)
        for (relative in VoiceModelStore.REQUIRED_FILES) {
            writeFile(File(installDir, relative))
        }

        assertTrue(store.isInstalled(VOICE_ID))

        assertTrue(store.delete(VOICE_ID))
        assertFalse(installDir.exists())
        assertFalse(store.isInstalled(VOICE_ID))
    }

    private fun writeFile(file: File) {
        file.parentFile?.mkdirs()
        file.writeBytes(byteArrayOf(1))
    }

    private companion object {
        const val VOICE_ID = "kokoro-en-int8"
    }
}
