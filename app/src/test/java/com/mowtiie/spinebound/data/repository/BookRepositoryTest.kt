package com.mowtiie.spinebound.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.data.db.DatabaseTest
import com.mowtiie.spinebound.data.db.entity.BookEntity
import com.mowtiie.spinebound.data.db.entity.BookmarkEntity
import com.mowtiie.spinebound.data.db.entity.WatchedFolderEntity
import com.mowtiie.spinebound.data.importer.COVER_PENDING
import com.mowtiie.spinebound.data.importer.LibraryLock
import com.mowtiie.spinebound.data.importer.PendingImports
import com.mowtiie.spinebound.data.importer.PermissionResult
import com.mowtiie.spinebound.data.network.FetchedCover
import com.mowtiie.spinebound.data.readium.ReaderSessionStore
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.CoverChange
import com.mowtiie.spinebound.domain.model.CoverProvider
import com.mowtiie.spinebound.domain.model.CoverQuery
import com.mowtiie.spinebound.domain.model.OnlineCoverResult
import com.mowtiie.spinebound.fake.FakeCoverExporter
import com.mowtiie.spinebound.fake.FakeCoverImageReader
import com.mowtiie.spinebound.fake.FakeCoverStore
import com.mowtiie.spinebound.fake.FakeDocumentSource
import com.mowtiie.spinebound.fake.FakeMetadataReader
import com.mowtiie.spinebound.fake.FakeOnlineCoverFinder
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BookRepositoryTest : DatabaseTest() {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val pending by lazy {
        PendingImports(
            PreferenceDataStoreFactory.create(
                produceFile = { File(temporaryFolder.root, "pending.preferences_pb") }
            )
        )
    }
    private val sessions = ReaderSessionStore(CoroutineScope(Dispatchers.Unconfined))

    private val documents = FakeDocumentSource()
    private val metadata = FakeMetadataReader()
    private val covers = FakeCoverStore()
    private val coverImages = FakeCoverImageReader()
    private val coverExporter = FakeCoverExporter()
    private val onlineCovers = FakeOnlineCoverFinder()

    private val repository
        get() = DefaultBookRepository(
            database.bookDao(),
            database.bookEditsDao(),
            database.watchedFolderDao(),
            LibraryLock(),
            documents,
            metadata,
            covers,
            coverImages,
            coverExporter,
            onlineCovers,
            pending,
            sessions,
            Clock(),
            Dispatchers.Unconfined
        )

    @Test
    fun `emptying forgets every book and folder, and gives up what was held for them`() = runTest {
        val folder = database.watchedFolderDao().insert(WatchedFolderEntity(treeUri = "tree:a", displayName = "a"))
        val id = database.bookDao().insert(book(uri = "picker:a").copy(coverPath = "covers/a.jpg"))
        database.bookDao().insert(book(uri = "picker:b").copy(folderId = folder, isRemoved = true))
        database.bookmarkDao().insert(BookmarkEntity(bookId = id, locatorJson = "{}", progression = 0f, createdAt = 1))
        pending.add(listOf("picker:waiting"))
        documents.held += listOf("picker:a", "picker:waiting")

        repository.emptyLibrary()

        assertEquals(emptyList<BookEntity>(), database.bookDao().getAll())
        assertEquals(emptyList<WatchedFolderEntity>(), database.watchedFolderDao().getAll())
        assertEquals(emptyList<BookmarkEntity>(), database.bookmarkDao().getAll())
        assertEquals(listOf("covers/a.jpg"), covers.deleted)
        assertEquals(emptySet<String>(), documents.held)
        assertEquals(emptyList<String>(), pending.read())
    }

    @Test
    fun `emptying keeps the folder of automatic backups`() = runTest {
        documents.takeWritePermission("tree:backups")

        repository.emptyLibrary()

        assertEquals(setOf("tree:backups"), documents.held)
    }

    @Test
    fun `purging deletes picked books when no folder is watched`() = runTest {
        val removed = database.bookDao().insert(book(uri = "picker:a").copy(coverPath = "covers/a.jpg"))
        val kept = database.bookDao().insert(book(uri = "picker:b"))
        repository.remove(setOf(removed))

        repository.purgeRemoved()

        assertEquals(listOf(kept), database.bookDao().getAll().map { it.id })
        assertEquals(listOf("covers/a.jpg"), covers.deleted)
        assertEquals(listOf("picker:a"), documents.released)
    }

    @Test
    fun `with a watched folder, purging keeps the records so scans cannot bring books back`() = runTest {
        val folderId = database.watchedFolderDao().insert(folder())
        val picked = database.bookDao().insert(book(uri = "picker:a").copy(coverPath = "covers/a.jpg"))
        val inFolder = database.bookDao().insert(book(uri = "tree:b", folderId = folderId))
        repository.remove(setOf(picked, inFolder))

        repository.purgeRemoved()

        assertEquals(setOf(picked, inFolder), database.bookDao().getAll().map { it.id }.toSet())
        assertEquals(emptyList<String>(), covers.deleted)
        assertEquals(listOf("picker:a"), documents.released)
    }

    @Test
    fun `reading status sets the flags, and undoing a reset puts the place back unless the book was read since`() =
        runTest {
            val dao = database.bookDao()
            val a = dao.insert(book(uri = "picker:a"))
            val b = dao.insert(book(uri = "picker:b"))
            for (id in listOf(a, b)) dao.updatePosition(id, locator(0.4f), 0.4f, openedAt = 9)

            val before = repository.setReadingStatus(setOf(a, b), BookStatus.NOT_STARTED)

            assertEquals(setOf(a, b), before.map { it.bookId }.toSet())
            assertEquals(null, dao.getById(a)?.lastOpenedAt)
            assertEquals(null, dao.getById(a)?.locator)
            // Read again before Undo.
            dao.updatePosition(b, locator(0.9f), 0.9f, openedAt = 20)

            repository.restoreReadingStates(before)

            assertEquals(0.4f, dao.getById(a)?.progression)
            assertEquals(9L, dao.getById(a)?.lastOpenedAt)
            assertEquals(0.9f, dao.getById(b)?.progression)

            repository.setReadingStatus(setOf(a), BookStatus.FINISHED)
            assertEquals(true, dao.getById(a)?.isFinished)
            repository.setReadingStatus(setOf(a), BookStatus.READING)
            assertEquals(false, dao.getById(a)?.isFinished)
            assertEquals(9L, dao.getById(a)?.lastOpenedAt)
            // Missing is not a status to set.
            repository.setReadingStatus(setOf(a), BookStatus.MISSING)
            assertEquals(false, dao.getById(a)?.isMissing)
        }

    @Test
    fun `auto status follows progress and leaves the place alone`() = runTest {
        val dao = database.bookDao()
        val untouched = dao.insert(book(uri = "picker:a"))
        val partly = dao.insert(book(uri = "picker:b"))
        val done = dao.insert(book(uri = "picker:c"))
        dao.updatePosition(partly, locator(0.4f), 0.4f, openedAt = 9)
        dao.updatePosition(done, locator(1f), 1f, openedAt = 9)
        // Marked by hand, against what the progress says.
        dao.setFinished(listOf(untouched, partly), true)

        repository.setReadingStatusAuto(setOf(untouched, partly, done))

        assertEquals(false, dao.getById(untouched)?.isFinished)
        assertEquals(null, dao.getById(untouched)?.lastOpenedAt)
        assertEquals(false, dao.getById(partly)?.isFinished)
        assertEquals(9L, dao.getById(partly)?.lastOpenedAt)
        assertEquals(locator(0.4f), dao.getById(partly)?.locator)
        assertEquals(true, dao.getById(done)?.isFinished)
    }

    @Test
    fun `relocating can take the file of a removed book`() = runTest {
        val id = database.bookDao().insert(book(uri = "picker:lost").copy(isMissing = true))
        database.bookDao().insert(book(uri = "tree:b").copy(isRemoved = true))
        documents.file("picker:b")
        metadata.add("picker:b")

        assertEquals(RelocateResult.RELOCATED, repository.relocate(id, "picker:b"))
        assertEquals(listOf("picker:b"), database.bookDao().getAll().map { it.uri })
    }

    @Test
    fun `locating the file of an imported book reads its cover`() = runTest {
        val id = database.bookDao()
            .insert(book(uri = "picker:old").copy(isMissing = true, coverPath = COVER_PENDING))
        documents.file("picker:new")
        metadata.add("picker:new", cover = byteArrayOf(1))

        repository.relocate(id, "picker:new")

        val path = checkNotNull(database.bookDao().getById(id)?.coverPath)
        assertArrayEquals(byteArrayOf(1), covers.read(path))
    }

    @Test
    fun `relocating points the book at the new file`() = runTest {
        val id = database.bookDao().insert(book(uri = "picker:old").copy(isMissing = true))
        documents.file("picker:new", size = 55)
        metadata.add("picker:new")

        assertEquals(RelocateResult.RELOCATED, repository.relocate(id, "picker:new"))

        val book = checkNotNull(database.bookDao().getById(id))
        assertEquals("picker:new", book.uri)
        assertEquals(55L, book.fileSize)
        assertFalse(book.isMissing)
        assertEquals(listOf("picker:old"), documents.released)
    }

    @Test
    fun `relocating refuses another book's file and broken files`() = runTest {
        val id = database.bookDao().insert(book(uri = "picker:a"))
        database.bookDao().insert(book(uri = "picker:b"))

        assertEquals(RelocateResult.ALREADY_IN_LIBRARY, repository.relocate(id, "tree:b"))
        documents.file("picker:broken")
        assertEquals(RelocateResult.FAILED, repository.relocate(id, "picker:broken"))
        documents.permissionResult = PermissionResult.LIMIT_REACHED
        assertEquals(RelocateResult.LIMIT_REACHED, repository.relocate(id, "picker:c"))
        assertEquals("picker:a", database.bookDao().getById(id)?.uri)
    }

    private suspend fun editableBook(): Long = database.bookDao().insert(
        book(uri = "picker:a").copy(
            author = "George Eliot",
            publisher = "Blackwood",
            coverPath = "covers/book.jpg",
            seriesIndex = 2.0,
            publishedAt = 1_000L,
            subjects = listOf("Classic")
        )
    )

    private suspend fun fieldsOf(id: Long) = checkNotNull(database.bookDao().getById(id)).toFields()

    @Test
    fun `saving keeps only what differs from the book, and the book shows it`() = runTest {
        val id = editableBook()
        val fields = fieldsOf(id).copy(
            title = "Middlemarch: A Study",
            author = "Mary Ann Evans",
            publisher = null,
            subjects = emptyList(),
            isbn = "9780306406157"
        )

        assertTrue(repository.saveEdits(id, fields, CoverChange.Keep))

        val edits = checkNotNull(database.bookEditsDao().getByBookId(id))
        assertEquals("Middlemarch: A Study", edits.title)
        assertEquals("Mary Ann Evans", edits.author)
        assertEquals("", edits.publisher)
        assertEquals(emptyList<String>(), edits.subjects)
        assertEquals("9780306406157", edits.isbn)
        assertNull(edits.description)
        assertNull(edits.series)
        assertNull(edits.coverPath)
        // The book's own row keeps what the file says.
        assertEquals("Middlemarch", database.bookDao().getById(id)?.title)
        assertEquals("Blackwood", database.bookDao().getById(id)?.publisher)

        val book = checkNotNull(repository.observeBook(id).first())
        assertEquals("Middlemarch: A Study", book.title)
        assertEquals("Mary Ann Evans", book.author)
        assertNull(book.publisher)
        assertEquals(emptyList<String>(), book.subjects)
        assertEquals("9780306406157", book.isbn)
        assertEquals(2.0, book.seriesIndex)
        assertTrue(book.isEdited)
        assertEquals("George Eliot", book.original?.author)
        assertEquals("Blackwood", book.original?.publisher)
        assertEquals(listOf("Classic"), book.original?.subjects)
        assertEquals(book, repository.observeBooks().first().single())
    }

    @Test
    fun `a number or a date can be cleared`() = runTest {
        val id = editableBook()

        repository.saveEdits(id, fieldsOf(id).copy(seriesIndex = null, publishedAt = null), CoverChange.Keep)

        val edits = checkNotNull(database.bookEditsDao().getByBookId(id))
        assertEquals(CLEARED_SERIES_INDEX, edits.seriesIndex)
        assertEquals(CLEARED_DATE, edits.publishedAt)
        val book = checkNotNull(repository.observeBook(id).first())
        assertNull(book.seriesIndex)
        assertNull(book.publishedAt)
    }

    @Test
    fun `text is trimmed, and writing back what the book says is not an edit`() = runTest {
        val id = editableBook()

        repository.saveEdits(id, fieldsOf(id).copy(author = "  George Eliot ", publisher = "  "), CoverChange.Keep)

        val edits = checkNotNull(database.bookEditsDao().getByBookId(id))
        assertNull(edits.author)
        assertEquals("", edits.publisher)
    }

    @Test
    fun `saving what the book says again removes the edits`() = runTest {
        val id = editableBook()
        repository.saveEdits(id, fieldsOf(id).copy(title = "Changed"), CoverChange.Keep)
        assertNotNull(database.bookEditsDao().getByBookId(id))

        repository.saveEdits(id, fieldsOf(id), CoverChange.Keep)

        assertNull(database.bookEditsDao().getByBookId(id))
        val book = checkNotNull(repository.observeBook(id).first())
        assertFalse(book.isEdited)
        assertEquals("Middlemarch", book.title)
    }

    @Test
    fun `a chosen cover is saved, replaces the one before it, and restoring brings the book's back`() = runTest {
        val id = editableBook()
        coverImages.pictures["content://pictures/1"] = byteArrayOf(1)
        coverImages.pictures["content://pictures/2"] = byteArrayOf(2)

        assertTrue(repository.saveEdits(id, fieldsOf(id), CoverChange.Replace("content://pictures/1")))
        val first = checkNotNull(database.bookEditsDao().getByBookId(id)?.coverPath)
        var book = checkNotNull(repository.observeBook(id).first())
        assertEquals(first, book.coverPath)
        assertTrue(book.hasCustomCover)
        assertTrue(book.isEdited)
        assertEquals(1, repository.loadFullCover(id)?.single()?.toInt())

        assertTrue(repository.saveEdits(id, fieldsOf(id), CoverChange.Replace("content://pictures/2")))
        val second = checkNotNull(database.bookEditsDao().getByBookId(id)?.coverPath)
        assertEquals(listOf(first), covers.deleted)

        // Kept as it is while other details change.
        repository.saveEdits(id, fieldsOf(id).copy(title = "Changed"), CoverChange.Keep)
        assertEquals(second, database.bookEditsDao().getByBookId(id)?.coverPath)

        repository.saveEdits(id, fieldsOf(id).copy(title = "Changed"), CoverChange.Restore)
        assertNull(database.bookEditsDao().getByBookId(id)?.coverPath)
        assertEquals(listOf(first, second), covers.deleted)
        book = checkNotNull(repository.observeBook(id).first())
        assertEquals("covers/book.jpg", book.coverPath)
        assertFalse(book.hasCustomCover)
    }

    @Test
    fun `restoring the cover of a book with no other edits removes its edits`() = runTest {
        val id = editableBook()
        coverImages.pictures["content://pictures/1"] = byteArrayOf(1)
        repository.saveEdits(id, fieldsOf(id), CoverChange.Replace("content://pictures/1"))

        repository.saveEdits(id, fieldsOf(id), CoverChange.Restore)

        assertNull(database.bookEditsDao().getByBookId(id))
    }

    @Test
    fun `a picture that cannot be read or saved changes nothing`() = runTest {
        val id = editableBook()
        coverImages.pictures["content://pictures/1"] = byteArrayOf(1)

        assertFalse(
            repository.saveEdits(id, fieldsOf(id).copy(title = "Changed"), CoverChange.Replace("content://gone"))
        )
        covers.isFull = true
        assertFalse(
            repository.saveEdits(id, fieldsOf(id).copy(title = "Changed"), CoverChange.Replace("content://pictures/1"))
        )

        assertNull(database.bookEditsDao().getByBookId(id))
        assertFalse(repository.saveEdits(404, fieldsOf(id), CoverChange.Keep))
    }

    @Test
    fun `the full cover is the chosen one, even when the book's file is missing`() = runTest {
        val id = editableBook()
        database.bookDao().setMissing(listOf(id), true)
        coverImages.pictures["content://pictures/1"] = byteArrayOf(7)

        repository.saveEdits(id, fieldsOf(id), CoverChange.Replace("content://pictures/1"))

        assertEquals(7, repository.loadFullCover(id)?.single()?.toInt())
    }

    @Test
    fun `purging a book deletes its chosen cover along with its cover`() = runTest {
        val id = editableBook()
        coverImages.pictures["content://pictures/1"] = byteArrayOf(1)
        repository.saveEdits(id, fieldsOf(id), CoverChange.Replace("content://pictures/1"))
        val chosen = checkNotNull(database.bookEditsDao().getByBookId(id)?.coverPath)
        repository.remove(setOf(id))

        repository.purgeRemoved()

        assertEquals(listOf("covers/book.jpg", chosen), covers.deleted)
        assertNull(database.bookEditsDao().getByBookId(id))
    }

    private val dracula = CoverQuery("9780306406157", "Dracula", "Bram Stoker")

    @Test
    fun `a cover found at a provider is kept as a draft, asked for with a clean query`() = runTest {
        onlineCovers.answers[CoverProvider.APPLE_BOOKS] = FetchedCover.Found(byteArrayOf(5, 6))

        val result = repository.findOnlineCover(
            CoverProvider.APPLE_BOOKS,
            CoverQuery("978-0-306-40615-7", "  Dracula ", " Bram Stoker ")
        )

        val source = (result as OnlineCoverResult.Found).source
        assertEquals(listOf(CoverProvider.APPLE_BOOKS to dracula), onlineCovers.asked)
        assertEquals(5, covers.saved.getValue(source)[0].toInt())
    }

    @Test
    fun `a bad ISBN is dropped from the query and a blank author is none, but the title is still looked for`() =
        runTest {
            repository.findOnlineCover(CoverProvider.OPEN_LIBRARY, CoverQuery("12345", "Dracula", "  "))

            assertEquals(listOf(CoverProvider.OPEN_LIBRARY to CoverQuery(null, "Dracula", null)), onlineCovers.asked)
        }

    @Test
    fun `no cover at a provider, an unreachable one and a draft that cannot be kept are told apart`() = runTest {
        onlineCovers.answers[CoverProvider.OPEN_LIBRARY] = FetchedCover.NotFound
        assertEquals(OnlineCoverResult.NotFound, repository.findOnlineCover(CoverProvider.OPEN_LIBRARY, dracula))

        onlineCovers.answers[CoverProvider.OPEN_LIBRARY] = FetchedCover.Failed
        assertEquals(OnlineCoverResult.Failed, repository.findOnlineCover(CoverProvider.OPEN_LIBRARY, dracula))

        onlineCovers.answers[CoverProvider.OPEN_LIBRARY] = FetchedCover.Found(byteArrayOf(1))
        covers.isFull = true
        assertEquals(OnlineCoverResult.Failed, repository.findOnlineCover(CoverProvider.OPEN_LIBRARY, dracula))
    }

    @Test
    fun `nothing is asked for a book with no title`() = runTest {
        assertEquals(
            OnlineCoverResult.NotFound,
            repository.findOnlineCover(CoverProvider.OPEN_LIBRARY, CoverQuery(null, " ", null))
        )

        assertTrue(onlineCovers.asked.isEmpty())
    }

    @Test
    fun `a picture at a link is kept as a draft, and only an https link is fetched`() = runTest {
        onlineCovers.links["https://example.com/cover.jpg"] = FetchedCover.Found(byteArrayOf(8))

        val result = repository.findCoverFromLink("  https://example.com/cover.jpg ")

        assertEquals(8, covers.saved.getValue((result as OnlineCoverResult.Found).source)[0].toInt())

        assertEquals(OnlineCoverResult.Failed, repository.findCoverFromLink("http://example.com/cover.jpg"))
        assertEquals(OnlineCoverResult.Failed, repository.findCoverFromLink("file:///sdcard/cover.jpg"))
        assertEquals(listOf("https://example.com/cover.jpg"), onlineCovers.fetched)
    }

    @Test
    fun `a link with no picture, or that cannot be reached, is told apart`() = runTest {
        onlineCovers.links["https://example.com/gone.jpg"] = FetchedCover.NotFound
        onlineCovers.links["https://example.com/down.jpg"] = FetchedCover.Failed

        assertEquals(OnlineCoverResult.NotFound, repository.findCoverFromLink("https://example.com/gone.jpg"))
        assertEquals(OnlineCoverResult.Failed, repository.findCoverFromLink("https://example.com/down.jpg"))
    }

    @Test
    fun `saving the cover as a picture uses the one in the book, named after the book`() = runTest {
        val id = editableBook()
        covers.saved["covers/book.jpg"] = byteArrayOf(3)
        metadata.add("picker:a", cover = byteArrayOf(9))

        assertTrue(repository.saveCoverImage(id))

        // The sharper copy read from the book, and not the small one kept for the library.
        assertEquals(9, coverExporter.exported.getValue("Middlemarch").single().toInt())
    }

    @Test
    fun `saving the cover uses the stored one when the book cannot be read, and the reader's title and picture`() =
        runTest {
            val id = editableBook()
            covers.saved["covers/book.jpg"] = byteArrayOf(3)

            assertTrue(repository.saveCoverImage(id))
            assertEquals(3, coverExporter.exported.getValue("Middlemarch").single().toInt())

            coverImages.pictures["content://pictures/1"] = byteArrayOf(7)
            repository.saveEdits(
                id,
                fieldsOf(id).copy(title = "Middlemarch: A Study"),
                CoverChange.Replace("content://pictures/1")
            )
            assertTrue(repository.saveCoverImage(id))
            assertEquals(7, coverExporter.exported.getValue("Middlemarch: A Study").single().toInt())
        }

    @Test
    fun `a cover that is not there or cannot be written is not saved`() = runTest {
        val bare = database.bookDao().insert(book(uri = "picker:bare"))
        assertFalse(repository.saveCoverImage(bare))
        assertFalse(repository.saveCoverImage(404))

        val id = editableBook()
        covers.saved["covers/book.jpg"] = byteArrayOf(3)
        coverExporter.canWrite = false
        assertFalse(repository.saveCoverImage(id))
    }
}
