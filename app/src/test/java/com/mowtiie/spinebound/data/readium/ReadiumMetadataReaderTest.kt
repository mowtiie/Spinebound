package com.mowtiie.spinebound.data.readium

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.mowtiie.spinebound.fake.writeTestEpub
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
        ReadiumMetadataReader(provider, CoverExtractor(), AuthorRoles(), Dispatchers.Unconfined)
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

    @Test
    fun `lists only declared authors, not illustrators or translators`() = runBlocking {
        val creators = """<dc:creator id="a">Nem</dc:creator><dc:creator id="b">Andria McKnight</dc:creator>""" +
            """<dc:creator id="c">Kenichi</dc:creator>""" +
            """<meta refines="#a" property="role" scheme="marc:relators">ill</meta>""" +
            """<meta refines="#b" property="role" scheme="marc:relators">trl</meta>""" +
            """<meta refines="#c" property="role" scheme="marc:relators">aut</meta>"""

        assertEquals("Kenichi", read(creators = creators).author)
    }

    @Test
    fun `without a declared author, lists those with no role`() = runBlocking {
        val creators = """<dc:creator id="a">Nokito</dc:creator><dc:creator>Tadashi Kubou</dc:creator>""" +
            """<meta refines="#a" property="role">ill</meta>"""

        assertEquals("Tadashi Kubou", read(creators = creators).author)
    }

    @Test
    fun `finds a cover that is only named like one`() = runBlocking {
        val metadata = read(images = mapOf("images/art.png" to png(10, 10), "images/Cover.png" to png(800, 1200)))

        val cover = checkNotNull(metadata.cover)
        val decoded = BitmapFactory.decodeByteArray(cover, 0, cover.size)
        assertEquals(400 to 600, decoded.width to decoded.height)
    }

    @Test
    fun `takes the picture on an image-only first page, but not one from a page of text`() = runBlocking {
        val images = mapOf("images/p1.png" to png(100, 150))

        assertNotNull(read(images = images, firstPage = """<div><img src="images/p1.png" alt=""/></div>""").cover)
        val text = "Words before the picture. ".repeat(20)
        assertNull(read(images = images, firstPage = """<p>$text</p><img src="images/p1.png"/>""").cover)
        assertNull(read().cover)
    }

    @Test
    fun `reads the series with its number, and the subjects`() = runBlocking {
        val extra =
            """<dc:subject>Gothic</dc:subject><dc:subject> Horror </dc:subject><dc:subject>Gothic</dc:subject>""" +
                """<meta property="belongs-to-collection" id="s1">The Saga</meta>""" +
                """<meta refines="#s1" property="collection-type">series</meta>""" +
                """<meta refines="#s1" property="group-position">2.5</meta>"""

        val metadata = read(extraMetadata = extra)

        assertEquals("The Saga", metadata.series)
        assertEquals(2.5, metadata.seriesIndex)
        assertEquals(listOf("Gothic", "Horror"), metadata.subjects)
    }

    @Test
    fun `a book without a series or subjects has none`() = runBlocking {
        val metadata = read()

        assertNull(metadata.series)
        assertNull(metadata.seriesIndex)
        assertEquals(emptyList<String>(), metadata.subjects)
    }

    @Test
    fun `reads the ISBN, the publication date, the subtitle and the other contributors`() = runBlocking {
        val extra =
            """<dc:title id="sub">A Study of Provincial Life</dc:title>""" +
                """<meta refines="#sub" property="title-type">subtitle</meta>""" +
                """<dc:date>2019-05-02T00:00:00Z</dc:date>""" +
                """<dc:contributor id="t1">Ada Translator</dc:contributor>""" +
                """<meta refines="#t1" property="role" scheme="marc:relators">trl</meta>""" +
                """<dc:contributor id="e1">Ed Editor</dc:contributor>""" +
                """<meta refines="#e1" property="role" scheme="marc:relators">edt</meta>""" +
                """<dc:contributor id="i1">Ivy Illustrator</dc:contributor>""" +
                """<meta refines="#i1" property="role" scheme="marc:relators">ill</meta>"""

        val metadata = read(extraMetadata = extra, identifier = "urn:isbn:978-0-306-40615-7")

        assertEquals("9780306406157", metadata.isbn)
        assertEquals(1_556_755_200_000L, metadata.publishedAt)
        assertEquals("A Study of Provincial Life", metadata.subtitle)
        assertEquals("Ada Translator", metadata.translator)
        assertEquals("Ed Editor", metadata.editor)
        assertEquals("Ivy Illustrator", metadata.illustrator)
    }

    @Test
    fun `an identifier that is not an ISBN is not kept, and a book without the rest has none of it`() = runBlocking {
        val metadata = read(identifier = "urn:uuid:4f8a1b7c-0000-4000-8000-123456789abc")

        assertNull(metadata.isbn)
        assertNull(metadata.publishedAt)
        assertNull(metadata.subtitle)
        assertNull(metadata.translator)
        assertNull(metadata.editor)
        assertNull(metadata.illustrator)
    }

    private suspend fun read(
        creators: String = "<dc:creator>George Eliot</dc:creator>",
        extraMetadata: String = "",
        identifier: String = "urn:test",
        images: Map<String, ByteArray> = emptyMap(),
        firstPage: String? = null
    ): PublicationMetadata {
        val file = writeTestEpub(
            temporaryFolder.newFile(),
            creators = creators,
            extraMetadata = extraMetadata,
            identifier = identifier,
            images = images,
            firstPage = firstPage
        )
        return checkNotNull(reader.read(Uri.fromFile(file).toString()))
    }

    private fun png(width: Int, height: Int): ByteArray = ByteArrayOutputStream().use { output ->
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, output)
        output.toByteArray()
    }

    private fun epub(): File = writeTestEpub(temporaryFolder.newFile("book.epub"))
}
