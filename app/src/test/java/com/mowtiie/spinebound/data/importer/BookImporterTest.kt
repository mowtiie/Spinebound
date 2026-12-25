package com.mowtiie.spinebound.data.importer

import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.db.dao.BookRelink
import com.mowtiie.spinebound.data.db.entity.BookEntity
import com.mowtiie.spinebound.data.readium.PublicationMetadata
import com.mowtiie.spinebound.data.readium.PublicationMetadataReader
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookImporterTest : ImporterTest() {
    @Test
    fun `adds a book with its metadata and cover`() = runTest {
        metadata.add("picker:a", cover = byteArrayOf(1))

        assertEquals(ImportOutcome.ADDED, importer.import(documents.file("picker:a"), folderId = null))

        val book = books().single()
        assertEquals("Middlemarch", book.title)
        assertEquals("George Eliot", book.author)
        assertEquals("covers/0.jpg", book.coverPath)
    }

    @Test
    fun `uses the file name when there is no title`() = runTest {
        metadata.add("picker:a", title = null)

        importer.import(documents.file("picker:a", name = "My Book.epub"), folderId = null)

        assertEquals("My Book", books().single().title)
    }

    @Test
    fun `the same document under another uri is a duplicate`() = runTest {
        importer.import(epub("picker:a"), folderId = null)

        assertEquals(ImportOutcome.DUPLICATE, importer.import(epub("tree:a"), folderId = null))
        assertEquals(1, books().size)
    }

    @Test
    fun `the same size, title and author is a duplicate`() = runTest {
        importer.import(epub("picker:a"), folderId = null)

        assertEquals(ImportOutcome.DUPLICATE, importer.import(epub("picker:copy"), folderId = null))
        assertEquals(ImportOutcome.ADDED, importer.import(epub("picker:other-size", size = 101), folderId = null))
        assertEquals(ImportOutcome.ADDED, importer.import(epub("picker:other-title", title = "Emma"), null))
    }

    @Test
    fun `an unreadable file is reported and not added`() = runTest {
        assertEquals(ImportOutcome.FAILED, importer.import(documents.file("picker:broken"), folderId = null))
        assertTrue(books().isEmpty())
    }

    @Test
    fun `a removed book returns when picked by hand, not through a folder`() = runTest {
        importer.import(epub("picker:a"), folderId = null)
        database.bookDao().setRemoved(books().map { it.id }, true)
        val folderId = database.watchedFolderDao().insert(folder())

        assertEquals(ImportOutcome.DUPLICATE, importer.import(epub("tree:a"), folderId))
        assertTrue(books().single().isRemoved)

        assertEquals(ImportOutcome.RESTORED, importer.import(epub("picker:a"), folderId = null))
        assertFalse(books().single().isRemoved)
    }

    @Test
    fun `a matching file relinks a missing book and keeps its position`() = runTest {
        importer.import(epub("picker:old"), folderId = null)
        val original = books().single()
        database.bookDao().update(original.copy(isMissing = true, locator = locator(), progression = 0.5f))

        assertEquals(ImportOutcome.RELINKED, importer.import(epub("picker:new"), folderId = null))

        val relinked = books().single()
        assertEquals(original.id, relinked.id)
        assertEquals("picker:new", relinked.uri)
        assertEquals(locator(), relinked.locator)
        assertFalse(relinked.isMissing)
        assertEquals(listOf("picker:old"), documents.released)
    }

    @Test
    fun `relinking an imported book under a new uri reads its cover`() = runTest {
        val id = database.bookDao().insert(
            book(uri = "picker:old").copy(
                author = "George Eliot",
                fileSize = 100,
                isMissing = true,
                coverPath = COVER_PENDING
            )
        )
        metadata.add("picker:new", cover = byteArrayOf(1))

        val outcome = importer.import(documents.file("picker:new"), folderId = null)

        assertEquals(ImportOutcome.RELINKED, outcome)
        assertEquals("covers/0.jpg", database.bookDao().getById(id)?.coverPath)
    }

    @Test
    fun `identical files in one batch are added once`() = runTest {
        val outcomes = importer.importAll(
            listOf(
                epub("tree:a", title = "Emma"),
                epub("tree:copy", title = "Emma"),
                epub("tree:b", title = "Dracula")
            ),
            folderId = null
        )

        assertEquals(listOf(ImportOutcome.ADDED, ImportOutcome.DUPLICATE, ImportOutcome.ADDED), outcomes)
        assertEquals(2, books().size)
    }

    @Test
    fun `a book deleted during a batch is not relinked from the stale index`() = runTest {
        importer.import(epub("picker:old", title = "Emma"), folderId = null)
        database.bookDao().update(books().single().copy(isMissing = true))
        val documentsInBatch = listOf(epub("tree:other", title = "Dracula"), epub("picker:new", title = "Emma"))

        val outcomes = importer.importAll(documentsInBatch, folderId = null) { position ->
            if (position == 1) runBlocking { database.bookDao().delete(books().single { it.uri == "picker:old" }) }
        }

        assertEquals(listOf(ImportOutcome.ADDED, ImportOutcome.ADDED), outcomes)
        assertEquals(setOf("tree:other", "picker:new"), books().map { it.uri }.toSet())
    }

    @Test
    fun `reads of the whole library do not grow with the number of files`() = runTest {
        var reads = 0
        val real = database.bookDao()
        val countingDao = object : BookDao by real {
            override suspend fun getAll(): List<BookEntity> = real.getAll().also { reads++ }
        }
        val countingImporter =
            BookImporter(countingDao, database.watchedFolderDao(), documents, metadata, covers, Clock(), lock)

        countingImporter.importAll((1..5).map { epub("tree:a$it", title = "Book $it") }, folderId = null)
        val readsForFive = reads
        reads = 0
        countingImporter.importAll((1..60).map { epub("tree:b$it", title = "Other $it") }, folderId = null)

        assertEquals(readsForFive, reads)
        assertEquals(65, books().size)
    }

    @Test
    fun `a book that stops waiting before it is written counts as a duplicate and keeps what it had`() = runTest {
        val real = database.bookDao()
        val id = real.insert(
            BookEntity(
                uri = "tree:old",
                title = "Book",
                author = "George Eliot",
                coverPath = COVER_PENDING,
                fileSize = 100,
                addedAt = 1,
                isMissing = true
            )
        )
        // Found by someone else between being matched and being written.
        val overtaken = object : BookDao by real {
            override suspend fun relink(relinks: List<BookRelink>): Set<Long> {
                real.updateLocation(id, "tree:elsewhere", 100, null)
                return real.relink(relinks)
            }
        }
        metadata.add("tree:new", title = "Book", cover = byteArrayOf(1))
        documents.held += "tree:old"
        val overtakenImporter =
            BookImporter(overtaken, database.watchedFolderDao(), documents, metadata, covers, Clock(), lock)

        val outcomes = overtakenImporter.importAll(listOf(documents.file("tree:new")), folderId = null)

        assertEquals(listOf(ImportOutcome.DUPLICATE), outcomes)
        assertEquals("tree:elsewhere", real.getById(id)?.uri)
        assertEquals(COVER_PENDING, real.getById(id)?.coverPath)
        assertTrue("tree:old" in documents.held)
        assertFalse(covers.exists("covers/0.jpg"))
    }

    @Test
    fun `books found again are written in groups, with their covers`() = runTest {
        val groups = mutableListOf<Int>()
        val real = database.bookDao()
        val countingDao = object : BookDao by real {
            override suspend fun relink(relinks: List<BookRelink>): Set<Long> {
                groups += relinks.size
                return real.relink(relinks)
            }
        }
        (1..40).forEach {
            real.insert(
                BookEntity(
                    uri = "tree:old$it",
                    title = "Book $it",
                    author = "George Eliot",
                    coverPath = COVER_PENDING,
                    fileSize = 100,
                    addedAt = 1,
                    isMissing = true
                )
            )
        }
        val moved = (1..40).map {
            metadata.add("tree:new$it", title = "Book $it", cover = byteArrayOf(1))
            documents.file("tree:new$it")
        }
        documents.held += (1..40).map { "tree:old$it" }
        val countingImporter =
            BookImporter(countingDao, database.watchedFolderDao(), documents, metadata, covers, Clock(), lock)

        val outcomes = countingImporter.importAll(moved, folderId = null)

        assertEquals(List(40) { ImportOutcome.RELINKED }, outcomes)
        assertEquals(listOf(4, 25, 11), groups)
        assertTrue(books().all { !it.isMissing && it.uri.startsWith("tree:new") && it.coverPath != COVER_PENDING })
        assertTrue(documents.held.none { it.startsWith("tree:old") })
    }

    @Test
    fun `reads a few books at once and adds them in order`() = runTest {
        var reading = 0
        var mostAtOnce = 0
        val slowReader = object : PublicationMetadataReader by metadata {
            override suspend fun read(uri: String): PublicationMetadata? {
                mostAtOnce = maxOf(mostAtOnce, ++reading)
                // Later files finish first.
                delay(100L - uri.substringAfter("tree:").toInt())
                reading--
                return metadata.read(uri)
            }
        }
        val batch = (1..10).map { epub("tree:$it", title = "Book $it") }

        val outcomes = importerReading(slowReader).importAll(batch, folderId = null)

        assertEquals(4, mostAtOnce)
        assertEquals(List(10) { ImportOutcome.ADDED }, outcomes)
        assertEquals((1..10).map { "Book $it" }, books().sortedBy { it.id }.map { it.title })
    }

    @Test
    fun `files already in the library are not read again`() = runTest {
        val batch = (1..3).map { epub("tree:a$it", title = "Book $it") }
        importer.importAll(batch, folderId = null)
        var reads = 0
        val countingReader = object : PublicationMetadataReader by metadata {
            override suspend fun read(uri: String): PublicationMetadata? = metadata.read(uri).also { reads++ }
        }

        importerReading(countingReader).importAll(batch, folderId = null)

        assertEquals(0, reads)
    }

    @Test
    fun `the first books are written before the rest are done`() = runTest {
        val written = mutableListOf<Int>()

        importer.importAll((1..10).map { epub("tree:a$it", title = "Book $it") }, folderId = null) {
            written += runBlocking { books().size }
        }

        assertEquals(listOf(0, 0, 0, 0, 4, 4, 4, 4, 4, 4), written)
    }

    private fun importerReading(reader: PublicationMetadataReader) =
        BookImporter(database.bookDao(), database.watchedFolderDao(), documents, reader, covers, Clock(), lock)

    @Test
    fun `books waiting to be written are dropped, and reported so, when their folder is removed`() = runTest {
        val folderId = database.watchedFolderDao().insert(folder())
        val batch =
            listOf(epub("tree:a", title = "Emma"), epub("tree:b", title = "Dracula"), epub("tree:c", title = "Ulysses"))

        val outcomes = importer.importAll(batch, folderId = folderId) { position ->
            if (position == 2) runBlocking { removeFolder(folderId) }
        }

        assertEquals(List(3) { ImportOutcome.DUPLICATE }, outcomes)
        assertTrue(books().isEmpty())
    }

    @Test
    fun `a missing book is not relinked into a folder removed since the last check`() = runTest {
        importer.import(epub("picker:old", title = "Emma"), folderId = null)
        database.bookDao().update(books().single().copy(isMissing = true))
        val folderId = database.watchedFolderDao().insert(folder())
        val batch = listOf(epub("tree:other", title = "Dracula"), epub("picker:new", title = "Emma"))

        val outcomes = importer.importAll(batch, folderId = folderId) { position ->
            if (position == 1) runBlocking { removeFolder(folderId) }
        }

        assertEquals(ImportOutcome.DUPLICATE, outcomes[1])
        assertTrue(books().single { it.title == "Emma" }.isMissing)
    }

    @Test
    fun `a book another writer added during the batch is not added again`() = runTest {
        val batch = listOf(epub("tree:a", title = "Emma"), epub("tree:b", title = "Dracula"))

        val outcomes = importer.importAll(batch, folderId = null) { position ->
            if (position == 1) {
                // The same book, picked by hand from another place while the batch ran.
                runBlocking {
                    database.bookDao().insert(
                        book(uri = "other:emma-copy").copy(title = "Emma", fileSize = 100, author = "George Eliot")
                    )
                }
            }
        }

        assertEquals(listOf(ImportOutcome.DUPLICATE, ImportOutcome.ADDED), outcomes)
        assertEquals(setOf("other:emma-copy", "tree:b"), books().map { it.uri }.toSet())
    }

    private suspend fun removeFolder(id: Long) {
        val folderDao = database.watchedFolderDao()
        folderDao.delete(folderDao.getAll().first { it.id == id })
    }
}
