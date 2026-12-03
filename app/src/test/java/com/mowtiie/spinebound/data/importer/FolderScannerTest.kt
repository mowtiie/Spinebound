package com.mowtiie.spinebound.data.importer

import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.domain.model.ImportProgress
import com.mowtiie.spinebound.domain.model.ImportSummary
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderScannerTest : ImporterTest() {
    private val progress = mutableListOf<ImportProgress>()

    private suspend fun scan(): ImportSummary =
        FolderScanner(database.watchedFolderDao(), database.bookDao(), documents, importer, Clock(), lock)
            .scan { progress += it }

    private suspend fun watch(vararg files: DocumentInfo) {
        database.watchedFolderDao().insert(folder(treeUri = "tree:books"))
        documents.folders["tree:books"] = files.toList()
    }

    @Test
    fun `imports new files with progress and counts duplicates and failures`() = runTest {
        watch(
            epub("tree:a", title = "Emma"),
            epub("tree:b", title = "Dracula"),
            epub("tree:copy", title = "Emma"),
            documents.file("tree:broken")
        )

        val summary = scan()

        assertEquals(ImportSummary(added = 2, skipped = 1, failed = 1), summary)
        assertEquals(2, books().size)
        assertEquals(listOf(0, 1, 2, 3), progress.map { it.done })
        assertTrue(progress.all { it.total == 4 })
        assertTrue(database.watchedFolderDao().getAll().single().lastScannedAt != null)
    }

    @Test
    fun `a second scan adds nothing`() = runTest {
        watch(epub("tree:a"))
        scan()

        assertEquals(ImportSummary(), scan())
    }

    @Test
    fun `a deleted file is marked missing, and found again when it returns`() = runTest {
        val file = epub("tree:a")
        watch(file)
        scan()

        documents.folders["tree:books"] = emptyList()
        scan()
        assertTrue(books().single().isMissing)

        documents.folders["tree:books"] = listOf(file)
        scan()
        assertFalse(books().single().isMissing)
    }

    @Test
    fun `a renamed file keeps its book`() = runTest {
        watch(epub("tree:old"))
        scan()
        val id = books().single().id

        documents.folders["tree:books"] = listOf(epub("tree:new"))
        scan()

        val book = books().single()
        assertEquals(id, book.id)
        assertEquals("tree:new", book.uri)
        assertFalse(book.isMissing)
    }

    @Test
    fun `a removed book stays removed`() = runTest {
        watch(epub("tree:a"))
        scan()
        database.bookDao().setRemoved(books().map { it.id }, true)

        assertEquals(ImportSummary(), scan())
        assertTrue(books().single().isRemoved)
    }

    @Test
    fun `an unreadable folder marks its books missing and keeps them`() = runTest {
        watch(epub("tree:a"))
        scan()

        documents.folders["tree:books"] = null

        // Reported through the missing label, not a message on every rescan.
        assertEquals(ImportSummary(), scan())
        assertTrue(books().single().isMissing)
    }

    @Test
    fun `a folder that cannot be read when added is reported`() = runTest {
        watch()
        documents.folders["tree:books"] = null

        assertEquals(ImportSummary(folderFailed = true), scan())
        assertEquals(ImportSummary(), scan())
    }

    @Test
    fun `a missing picked book is relinked when a watched folder holds its file`() = runTest {
        importer.import(epub("picker:a"), folderId = null)
        val id = books().single().id
        documents.files.clear()
        watch(epub("tree:a"))

        scan()

        val book = books().single()
        assertEquals(id, book.id)
        assertEquals("tree:a", book.uri)
        assertFalse(book.isMissing)
        assertEquals(listOf("picker:a"), documents.released)
    }

    @Test
    fun `later scans report only new books and show no progress`() = runTest {
        watch(epub("tree:a", title = "Emma"))
        scan()
        progress.clear()

        documents.folders["tree:books"] = listOf(
            epub("tree:a", title = "Emma"),
            epub("tree:b", title = "Dracula"),
            epub("tree:copy", title = "Emma"),
            documents.file("tree:broken")
        )

        assertEquals(ImportSummary(added = 1), scan())
        assertTrue(progress.isEmpty())
    }

    @Test
    fun `picked files are checked one by one`() = runTest {
        importer.import(epub("picker:a"), folderId = null)

        documents.files.clear()
        scan()
        assertTrue(books().single().isMissing)

        documents.file("picker:a")
        scan()
        assertFalse(books().single().isMissing)
    }
}
