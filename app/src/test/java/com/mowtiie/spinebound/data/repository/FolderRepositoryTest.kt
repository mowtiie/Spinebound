package com.mowtiie.spinebound.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.data.importer.BookImporter
import com.mowtiie.spinebound.data.importer.DocumentInfo
import com.mowtiie.spinebound.data.importer.FolderScanner
import com.mowtiie.spinebound.data.importer.ImportOutcome
import com.mowtiie.spinebound.data.importer.ImporterTest
import com.mowtiie.spinebound.data.importer.PendingImports
import com.mowtiie.spinebound.data.readium.ReaderSessionStore
import com.mowtiie.spinebound.domain.model.ImportSummary
import com.mowtiie.spinebound.fake.FakeCoverExporter
import com.mowtiie.spinebound.fake.FakeCoverImageReader
import com.mowtiie.spinebound.fake.FakeOnlineCoverFinder
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FolderRepositoryTest : ImporterTest() {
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

    private val tree = "content://docs/tree/books"
    private val repository
        get() = DefaultFolderRepository(
            database.watchedFolderDao(),
            database.bookDao(),
            documents,
            lock,
            Dispatchers.Unconfined
        )
    private val bookRepository
        get() = DefaultBookRepository(
            database.bookDao(),
            database.bookEditsDao(),
            database.watchedFolderDao(),
            lock,
            documents,
            metadata,
            covers,
            FakeCoverImageReader(),
            FakeCoverExporter(),
            FakeOnlineCoverFinder(),
            pending,
            sessions,
            Clock(),
            Dispatchers.Unconfined
        )

    private suspend fun scan(): ImportSummary =
        FolderScanner(database.watchedFolderDao(), database.bookDao(), documents, importer, Clock(), lock).scan {}

    private suspend fun addFolder(vararg files: DocumentInfo): Long {
        documents.folders[tree] = files.toList()
        repository.add(tree)
        scan()
        return database.watchedFolderDao().getAll().single().id
    }

    private fun inTree(name: String) = epub("$tree/document/$name", title = name)

    @Test
    fun `folders are listed with where they are`() = runTest {
        addFolder()

        val folder = repository.observe().first().single()

        assertEquals(documents.displayPath(tree), folder.path)
        assertNotNull(folder.lastScannedAt)
    }

    @Test
    fun `keeping the books leaves them readable until the last one is removed`() = runTest {
        val id = addFolder(inTree("emma"))

        repository.remove(id, removeBooks = false)

        val book = books().single()
        assertFalse(book.isRemoved)
        assertNull(book.folderId)
        assertTrue(tree in documents.held)

        bookRepository.remove(setOf(book.id))
        bookRepository.purgeRemoved()
        assertFalse(tree in documents.held)
    }

    @Test
    fun `a folder added again takes its kept books back`() = runTest {
        val file = inTree("emma")
        repository.remove(addFolder(file), removeBooks = false)

        val id = addFolder(file)

        assertEquals(id, books().single().folderId)
    }

    @Test
    fun `removed books are remembered through cleanup and return with the folder`() = runTest {
        val file = inTree("emma")
        val id = addFolder(file)
        database.bookDao().setFinished(books().map { it.id }, true)

        repository.remove(id, removeBooks = true)
        bookRepository.purgeRemoved()

        assertTrue(books().single().isRemoved)
        assertFalse(tree in documents.held)

        addFolder(file)

        val book = books().single()
        assertFalse(book.isRemoved)
        assertFalse(book.removedWithFolder)
        assertTrue(book.isFinished)
        assertNotNull(book.folderId)
    }

    @Test
    fun `adding the file by hand also brings it back`() = runTest {
        repository.remove(addFolder(inTree("emma")), removeBooks = true)

        val outcome = importer.import(epub("picker:copy", title = "emma"), folderId = null)

        assertEquals(ImportOutcome.RESTORED, outcome)
        assertFalse(books().single().isRemoved)
    }

    @Test
    fun `a book removed by hand does not return with its folder`() = runTest {
        val file = inTree("emma")
        val id = addFolder(file)
        bookRepository.remove(books().map { it.id }.toSet())
        // Undo is no longer offered.
        bookRepository.purgeRemoved()
        repository.remove(id, removeBooks = true)

        assertFalse(books().single().removedWithFolder)
    }

    @Test
    fun `undo after the folder is gone still finds a readable book`() = runTest {
        val id = addFolder(inTree("emma"))
        val book = books().single()
        bookRepository.remove(setOf(book.id))

        repository.remove(id, removeBooks = false)
        assertTrue(tree in documents.held)
        bookRepository.restore(setOf(book.id))

        assertFalse(books().single().isRemoved)
        assertTrue(tree in documents.held)
    }

    @Test
    fun `a removal awaiting undo goes with its folder when the books are removed`() = runTest {
        val id = addFolder(inTree("emma"))
        val bookId = books().single().id
        bookRepository.remove(setOf(bookId))

        repository.remove(id, removeBooks = true)
        assertTrue(books().single().removedWithFolder)
        bookRepository.purgeRemoved(setOf(bookId))

        assertFalse(tree in documents.held)
    }

    @Test
    fun `a book removed by hand stays removed, with its record, after its folder is added again`() = runTest {
        val file = inTree("emma")
        val id = addFolder(file)
        bookRepository.remove(books().map { it.id }.toSet())
        bookRepository.purgeRemoved()
        repository.remove(id, removeBooks = false)

        bookRepository.purgeRemoved()
        addFolder(file)

        assertTrue(books().single().isRemoved)
        assertTrue(covers.deleted.isEmpty())
    }

    @Test
    fun `a later scan of a watched folder does not revive a copy of a removed book`() = runTest {
        val removedFolder = addFolder(inTree("emma"))
        repository.remove(removedFolder, removeBooks = true)
        val other = "content://docs/tree/other"
        documents.folders[other] = emptyList()
        repository.add(other)
        scan()

        documents.folders[other] = listOf(epub("$other/document/copy", title = "emma"))
        scan()

        assertTrue(books().single().isRemoved)
    }

    @Test
    fun `a scan still running cannot add to a folder that is gone`() = runTest {
        val id = addFolder()
        repository.remove(id, removeBooks = false)

        importer.import(inTree("late"), folderId = id)

        assertTrue(books().isEmpty())
    }
}
