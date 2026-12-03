package com.mowtiie.spinebound.data.readium

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.http.DefaultHttpClient
import org.readium.r2.streamer.PublicationOpener
import org.readium.r2.streamer.parser.DefaultPublicationParser
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ReadiumMetadataReaderTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val reader: ReadiumMetadataReader by lazy {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val httpClient = DefaultHttpClient()
        val assetRetriever = AssetRetriever(context.contentResolver, httpClient)
        val opener = PublicationOpener(DefaultPublicationParser(context, httpClient, assetRetriever, pdfFactory = null))
        ReadiumMetadataReader(assetRetriever, opener, CoverExtractor(), Dispatchers.Unconfined)
    }

    @Test
    fun `reads the metadata of an epub`() = runBlocking {
        val metadata = checkNotNull(reader.read(Uri.fromFile(epub()).toString()))

        assertEquals("Middlemarch", metadata.title)
        assertEquals("George Eliot", metadata.author)
        assertEquals("Blackwood", metadata.publisher)
        assertEquals("en", metadata.language)
        assertEquals("A study of provincial life.", metadata.description)
    }

    @Test
    fun `gives null for broken and absent files`() = runBlocking {
        val broken = temporaryFolder.newFile("broken.epub").apply { writeText("not a zip") }

        assertNull(reader.read(Uri.fromFile(broken).toString()))
        assertNull(reader.read(Uri.fromFile(File(temporaryFolder.root, "absent.epub")).toString()))
        assertNull(reader.read("not a uri"))
    }

    private fun epub(): File = temporaryFolder.newFile("book.epub").also { file ->
        ZipOutputStream(file.outputStream()).use { zip ->
            // The mimetype entry has to come first and be stored uncompressed.
            val mimeType = "application/epub+zip".toByteArray()
            zip.putNextEntry(
                ZipEntry("mimetype").apply {
                    method = ZipEntry.STORED
                    size = mimeType.size.toLong()
                    crc = CRC32().apply { update(mimeType) }.value
                }
            )
            zip.write(mimeType)
            fun entry(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray())
            }
            entry(
                "META-INF/container.xml",
                """<?xml version="1.0"?><container version="1.0" """ +
                    """xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles>""" +
                    """<rootfile full-path="content.opf" media-type="application/oebps-package+xml"/>""" +
                    """</rootfiles></container>"""
            )
            entry(
                "content.opf",
                """<?xml version="1.0"?><package xmlns="http://www.idpf.org/2007/opf" version="3.0" """ +
                    """unique-identifier="id"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/">""" +
                    """<dc:identifier id="id">urn:test</dc:identifier><dc:title>Middlemarch</dc:title>""" +
                    """<dc:creator>George Eliot</dc:creator><dc:publisher>Blackwood</dc:publisher>""" +
                    """<dc:language>en</dc:language>""" +
                    """<dc:description>&lt;p&gt;A study of provincial life.&lt;/p&gt;</dc:description>""" +
                    """</metadata><manifest><item id="c" href="c.xhtml" media-type="application/xhtml+xml"/>""" +
                    """</manifest><spine><itemref idref="c"/></spine></package>"""
            )
            entry("c.xhtml", """<html xmlns="http://www.w3.org/1999/xhtml"><body><p>Text</p></body></html>""")
        }
    }
}
