package com.mowtiie.spinebound.data.repository

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.data.db.DatabaseTest
import com.mowtiie.spinebound.data.readium.PublicationProvider
import com.mowtiie.spinebound.data.readium.ReaderSessionStore
import com.mowtiie.spinebound.fake.FakeDocumentSource
import com.mowtiie.spinebound.fake.writeTestEpub
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.http.DefaultHttpClient
import org.readium.r2.streamer.PublicationOpener
import org.readium.r2.streamer.parser.DefaultPublicationParser

class ReadingRepositoryTest : DatabaseTest() {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val documents = FakeDocumentSource()
    private val sessions = ReaderSessionStore(CoroutineScope(Dispatchers.Unconfined))

    private val repository by lazy {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val httpClient = DefaultHttpClient()
        val assetRetriever = AssetRetriever(context.contentResolver, httpClient)
        val opener = PublicationOpener(DefaultPublicationParser(context, httpClient, assetRetriever, pdfFactory = null))
        DefaultReadingRepository(
            database.bookDao(),
            documents,
            PublicationProvider(assetRetriever, opener, Dispatchers.Unconfined),
            sessions,
            Clock(),
            Dispatchers.Unconfined,
            CoroutineScope(Dispatchers.Unconfined)
        )
    }

    private suspend fun addBook(
        readable: Boolean = true,
        valid: Boolean = true,
        firstPage: String? = null,
        head: String = ""
    ): Long {
        val file = temporaryFolder.newFile()
        if (valid) writeTestEpub(file, firstPage = firstPage, head = head) else file.writeText("not a zip")
        val uri = Uri.fromFile(file).toString()
        if (readable) documents.file(uri)
        return database.bookDao().insert(book(uri = uri))
    }

    @Test
    fun `opens a book with its contents and marks it opened`() = runTest {
        val id = addBook()

        val result = repository.open(id) as OpenResult.Opened

        assertEquals(listOf("One", "Two"), result.contents.map { it.title })
        assertNull(result.position)
        assertNotNull(sessions.get(result.sessionId))
        assertNotNull(database.bookDao().getById(id)?.lastOpenedAt)

        val middle = checkNotNull(repository.locate(result.sessionId, 0.75f))
        assertTrue(middle.href.toString().endsWith("c1.xhtml"))

        repository.close(result.sessionId)
        assertNull(sessions.get(result.sessionId))
    }

    @Test
    fun `a file over the size limit marks the book as having a very long chapter`() = runTest {
        val long = addBook(firstPage = "<p>x</p>".repeat((VERY_LONG_CHAPTER_BYTES / 8).toInt() + 1))
        val ordinary = addBook()

        assertTrue((repository.open(long) as OpenResult.Opened).hasVeryLongChapter)
        assertFalse((repository.open(ordinary) as OpenResult.Opened).hasVeryLongChapter)
    }

    @Test
    fun `a book just closed is opened again without reading it again, until it is let go`() = runTest {
        val id = addBook()
        val other = addBook()
        val first = repository.open(id) as OpenResult.Opened
        val publication = checkNotNull(sessions.get(first.sessionId)).publication
        repository.close(first.sessionId)

        val again = repository.open(id) as OpenResult.Opened
        assertSame(publication, checkNotNull(sessions.get(again.sessionId)).publication)
        assertEquals(first.contents, again.contents)
        repository.close(again.sessionId)

        sessions.releaseKept()
        val later = repository.open(id) as OpenResult.Opened
        val reread = checkNotNull(sessions.get(later.sessionId)).publication
        assertNotSame(publication, reread)

        // Another book takes its place.
        repository.close(later.sessionId)
        repository.close((repository.open(other) as OpenResult.Opened).sessionId)
        val afterOther = repository.open(id) as OpenResult.Opened
        assertNotSame(reread, checkNotNull(sessions.get(afterOther.sessionId)).publication)
    }

    @Test
    fun `a page is changed for night pictures once, not once for each time the book is set up`() = runTest {
        val result = repository.open(addBook(head = "<head><title>Page</title></head>")) as OpenResult.Opened
        val publication = checkNotNull(sessions.get(result.sessionId)).publication

        val page = checkNotNull(publication.get(publication.readingOrder.first())?.read()?.getOrNull())

        assertEquals(1, page.toString(Charsets.UTF_8).split("<sb:link").size - 1)
    }

    @Test
    fun `saves the position and returns it on reopening`() = runTest {
        val id = addBook()
        val first = repository.open(id) as OpenResult.Opened
        val position = checkNotNull(repository.locate(first.sessionId, 0.75f))

        repository.savePosition(id, first.sessionId, position)
        assertEquals(position, sessions.get(first.sessionId)?.position)
        database.bookDao().observeById(id).first { it?.locator != null }

        val second = repository.open(id) as OpenResult.Opened
        assertEquals(position, second.position)
        assertTrue(database.bookDao().getById(id)!!.progression > 0.5f)
    }

    @Test
    fun `finds text a file at a time, with the words around it`() = runTest {
        val opened = repository.open(addBook()) as OpenResult.Opened
        assertTrue(opened.isSearchable)

        val batches = repository.search(opened.sessionId, "WORDS TO").toList()

        assertEquals(2, batches.size)
        assertEquals(200, batches[0].size)
        val hit = batches[1].first()
        assertTrue(hit.locator.href.toString().endsWith("c1.xhtml"))
        assertEquals("words to", hit.match)
        assertEquals("Some ", hit.before)
        assertTrue(hit.after.startsWith(" read."))
        // Longer context is cut between words. The test paragraphs have no space between them.
        val words = setOf("Some", "words", "to", "read.Some", "read.")
        val later = batches[1][100]
        assertTrue(later.before, later.before.trim().split(' ').first() in words)
        assertTrue(later.after, later.after.trim().split(' ').last() in words)
        assertEquals(emptyList<Any>(), repository.search(opened.sessionId, "zebra").toList())
        assertEquals(emptyList<Any>(), repository.search("closed", "words").toList())
    }

    @Test
    fun `search does not find the rules added for night pictures`() = runTest {
        val opened = repository.open(addBook(head = "<head><title>Page</title></head>")) as OpenResult.Opened

        assertEquals(emptyList<Any>(), repository.search(opened.sessionId, "gaiji").toList())
    }

    @Test
    fun `tells missing, broken and removed books apart`() = runTest {
        val missing = addBook(readable = false)
        val broken = addBook(valid = false)
        val removed = addBook()
        database.bookDao().setRemoved(listOf(removed), true)

        assertEquals(OpenResult.Missing, repository.open(missing))
        assertEquals(true, database.bookDao().getById(missing)?.isMissing)
        assertEquals(OpenResult.Unreadable, repository.open(broken))
        assertEquals(OpenResult.Gone, repository.open(removed))
        assertEquals(OpenResult.Gone, repository.open(999))
    }
}
