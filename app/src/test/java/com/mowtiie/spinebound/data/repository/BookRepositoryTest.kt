package com.mowtiie.spinebound.data.repository

import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.data.db.DatabaseTest
import com.mowtiie.spinebound.data.importer.LibraryLock
import com.mowtiie.spinebound.data.importer.PermissionResult
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.fake.FakeCoverStore
import com.mowtiie.spinebound.fake.FakeDocumentSource
import com.mowtiie.spinebound.fake.FakeMetadataReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class BookRepositoryTest : DatabaseTest() {
    private val documents = FakeDocumentSource()
    private val metadata = FakeMetadataReader()
    private val covers = FakeCoverStore()

    private val repository
        get() = DefaultBookRepository(
            database.bookDao(),
            database.watchedFolderDao(),
            LibraryLock(),
            documents,
            metadata,
            covers,
            Clock(),
            Dispatchers.Unconfined
        )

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
}
