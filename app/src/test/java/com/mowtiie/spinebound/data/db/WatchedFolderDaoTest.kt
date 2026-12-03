package com.mowtiie.spinebound.data.db

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WatchedFolderDaoTest : DatabaseTest() {
    private val dao get() = database.watchedFolderDao()

    @Test
    fun `folders are listed by name and updates are stored`() = runTest {
        dao.insert(folder(treeUri = "content://tree/z", name = "Zines"))
        dao.insert(folder(treeUri = "content://tree/a", name = "Archive"))

        val archive = dao.observeAll().first().first()
        dao.update(archive.copy(lastScannedAt = 9))

        val folders = dao.observeAll().first()
        assertEquals(listOf("Archive", "Zines"), folders.map { it.displayName })
        assertEquals(9L, folders.first().lastScannedAt)
    }

    @Test
    fun `the same tree uri is only watched once`() = runTest {
        dao.insert(folder())

        assertEquals(-1L, dao.insert(folder()))
        assertEquals(1, dao.observeAll().first().size)
    }

    @Test
    fun `removing a folder keeps its books`() = runTest {
        val folderId = dao.insert(folder())
        val bookId = database.bookDao().insert(book(folderId = folderId))

        dao.delete(dao.observeAll().first().single())

        val book = checkNotNull(database.bookDao().observeById(bookId).first())
        assertNull(book.folderId)
    }
}
