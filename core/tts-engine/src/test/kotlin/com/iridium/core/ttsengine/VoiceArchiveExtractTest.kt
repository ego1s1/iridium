package com.iridium.core.ttsengine

import com.iridium.core.tts.VoicePacks
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * The network download path itself is not exercised here. These tests cover
 * the parts that run on a plain JVM: archive extraction through the same
 * internal function the downloader calls, and the pinned pack constants.
 */
class VoiceArchiveExtractTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `tar bz2 round trip extracts entries`() {
        val archive = tarBz2Of(
            "kokoro-int8-en-v0_19/" to null,
            "kokoro-int8-en-v0_19/model.int8.onnx" to byteArrayOf(1, 2, 3),
            "kokoro-int8-en-v0_19/espeak-ng-data/phontab" to "phontab".toByteArray(),
        )
        val destDir = tempFolder.newFolder("dest")

        extractTarBz2(archive.inputStream(), destDir)

        val modelDir = File(destDir, "kokoro-int8-en-v0_19")
        assertTrue(File(modelDir, "model.int8.onnx").readBytes().contentEquals(byteArrayOf(1, 2, 3)))
        assertEquals("phontab", File(modelDir, "espeak-ng-data/phontab").readText())
    }

    @Test
    fun `path traversal entry is rejected`() {
        val archive = tarBz2Of("../evil.txt" to "evil".toByteArray())
        val destDir = tempFolder.newFolder("dest")

        assertThrows(IOException::class.java) {
            extractTarBz2(archive.inputStream(), destDir)
        }
        assertFalse(File(tempFolder.root, "evil.txt").exists())
    }

    @Test
    fun `pinned download constants match the voice pack registry`() {
        val pack = VoicePacks.byId(VoiceDownloader.KOKORO_EN_VOICE_ID)
        assertTrue(Regex("[0-9a-f]{64}").matches(VoiceDownloader.KOKORO_EN_SHA256))
        assertEquals(VoiceDownloader.KOKORO_EN_SHA256, pack?.sha256)
        assertEquals(VoiceDownloader.KOKORO_EN_DOWNLOAD_SIZE_BYTES, pack?.downloadSizeBytes)
        assertTrue(VoiceDownloader.KOKORO_EN_DOWNLOAD_URL.endsWith("/kokoro-int8-en-v0_19.tar.bz2"))
    }

    private fun tarBz2Of(vararg entries: Pair<String, ByteArray?>): ByteArray {
        val bytes = ByteArrayOutputStream()
        TarArchiveOutputStream(BZip2CompressorOutputStream(bytes)).use { tar ->
            for ((name, content) in entries) {
                val entry = TarArchiveEntry(name)
                if (content != null) {
                    entry.size = content.size.toLong()
                }
                tar.putArchiveEntry(entry)
                if (content != null) {
                    tar.write(content)
                }
                tar.closeArchiveEntry()
            }
        }
        return bytes.toByteArray()
    }
}
