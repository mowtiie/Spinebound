package com.mowtiie.spinebound.data.db

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class BookmarkDaoTest : DatabaseTest() {
    private val dao get() = database.bookmarkDao()

    @Test
    fun `bookmarks are listed per book in reading order`() = runTest {
        val first = database.bookDao().insert(book(uri = "content://books/1"))
        val second = database.bookDao().insert(book(uri = "content://books/2"))
        dao.insert(bookmark(first, progression = 0.8f))
        dao.insert(bookmark(first, progression = 0.2f))
        dao.insert(bookmark(second))

        val bookmarks = dao.observeForBook(first).first()

        assertEquals(listOf(0.2f, 0.8f), bookmarks.map { it.progression })
        assertEquals(locator(0.2f), Converters().jsonToLocator(bookmarks.first().locatorJson))
    }

    @Test
    fun `an unreadable position does not break the list`() = runTest {
        val bookId = database.bookDao().insert(book())
        dao.insert(bookmark(bookId, progression = 0.2f).copy(locatorJson = "not json"))
        dao.insert(bookmark(bookId, progression = 0.8f))

        assertEquals(2, dao.observeForBook(bookId).first().size)
    }

    @Test
    fun `delete removes the bookmark`() = runTest {
        val bookId = database.bookDao().insert(book())
        dao.insert(bookmark(bookId))

        dao.delete(dao.observeForBook(bookId).first().single())

        assertEquals(0, dao.observeForBook(bookId).first().size)
    }

    @Test
    fun `deleting a book deletes its bookmarks`() = runTest {
        val bookId = database.bookDao().insert(book())
        dao.insert(bookmark(bookId))

        database.bookDao().delete(checkNotNull(database.bookDao().observeById(bookId).first()))

        assertEquals(0, dao.observeForBook(bookId).first().size)
    }
}
