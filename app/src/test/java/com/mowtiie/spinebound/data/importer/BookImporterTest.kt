package com.mowtiie.spinebound.data.importer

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
}
