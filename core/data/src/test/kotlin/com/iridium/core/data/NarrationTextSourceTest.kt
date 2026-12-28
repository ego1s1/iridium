package com.iridium.core.data

import androidx.test.core.app.ApplicationProvider
import com.iridium.epub.engine.IridiumEpubEngine
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Exercises the narration chapter source against a real EPUB on disk, the
 * same way [ChapterIndexerTest] drives the indexing pipeline.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NarrationTextSourceTest {

    private lateinit var source: NarrationTextSource
    private lateinit var tempDir: File

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        source = NarrationTextSource(EpubSourceFactory(context), IridiumEpubEngine(), Dispatchers.Unconfined)
        tempDir = File(context.cacheDir, "narration-text-source-test").apply { mkdirs() }
    }

    @Test
    fun `missing file yields empty hrefs and a null chapter`() = runTest {
        assertTrue(source.chapterHrefs("/does/not/exist.epub", "missing.epub").isEmpty())
        assertNull(source.chapter("/does/not/exist.epub", "missing.epub", "OEBPS/ch1.xhtml"))
    }

    @Test
    fun `tiny epub yields spine hrefs and chapter text with paragraph breaks`() = runTest {
        val file = writeEpub()

        assertEquals(
            listOf("OEBPS/ch1.xhtml", "OEBPS/ch2.xhtml"),
            source.chapterHrefs(file.absolutePath, "test.epub"),
        )

        val chapter = source.chapter(file.absolutePath, "test.epub", "OEBPS/ch1.xhtml")
        assertNotNull(chapter)
        assertEquals("OEBPS/ch1.xhtml", chapter!!.href)
        assertNull(chapter.title)
        assertTrue(chapter.plainText.isNotBlank())
        assertTrue(chapter.plainText.contains("The Hispaniola was rolling"))
        assertTrue(chapter.plainText.contains("Second paragraph for narration."))
        assertTrue(
            "paragraphs stay on separate lines",
            chapter.plainText.lines().any { it.contains("Second paragraph for narration.") } &&
                chapter.plainText.contains("\n"),
        )
        assertTrue("markup must be stripped", !chapter.plainText.contains("<"))
    }

    @Test
    fun `unknown href yields a null chapter`() = runTest {
        val file = writeEpub()
        assertNull(source.chapter(file.absolutePath, "test.epub", "OEBPS/missing.xhtml"))
    }

    private fun writeEpub(): File {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zip ->
            fun put(name: String, data: String) {
                zip.putNextEntry(ZipEntry(name)); zip.write(data.toByteArray()); zip.closeEntry()
            }
            put("mimetype", "application/epub+zip")
            put(
                "META-INF/container.xml",
                """<?xml version="1.0"?><container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles></container>""",
            )
            put(
                "OEBPS/content.opf",
                """<?xml version="1.0"?>
<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id">
  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>Test</dc:title></metadata>
  <manifest>
    <item id="ch1" href="ch1.xhtml" media-type="application/xhtml+xml"/>
    <item id="ch2" href="ch2.xhtml" media-type="application/xhtml+xml"/>
  </manifest>
  <spine><itemref idref="ch1"/><itemref idref="ch2"/></spine>
</package>""",
            )
            put(
                "OEBPS/ch1.xhtml",
                "<html><head><title>One</title></head><body><h1>Chapter One</h1>" +
                    "<p>The Hispaniola was rolling scuppers under in the ocean swell.</p>" +
                    "<p>Second paragraph for narration.</p></body></html>",
            )
            put(
                "OEBPS/ch2.xhtml",
                "<html><body><h1>Chapter Two</h1><p>Wild stone spires stood above the grey woods.</p></body></html>",
            )
        }
        return File(tempDir, "test-${System.nanoTime()}.epub").apply { writeBytes(bos.toByteArray()) }
    }
}
