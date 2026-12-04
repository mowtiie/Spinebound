package com.mowtiie.spinebound.data.readium

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.mowtiie.spinebound.fake.writeTestEpub
import java.io.File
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
        val provider = PublicationProvider(assetRetriever, opener, Dispatchers.Unconfined)
        ReadiumMetadataReader(provider, CoverExtractor(), Dispatchers.Unconfined)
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

    private fun epub(): File = writeTestEpub(temporaryFolder.newFile("book.epub"))
}
