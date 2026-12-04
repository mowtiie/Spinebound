package com.mowtiie.spinebound.data.db

import app.cash.turbine.test
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookDaoTest : DatabaseTest() {
    private val dao get() = database.bookDao()

    @Test
    fun `observeAll emits newest first and updates on insert`() = runTest {
        dao.observeAll().test {
            assertEquals(emptyList<Any>(), awaitItem())

            dao.insert(book(uri = "content://books/old", addedAt = 1))
            assertEquals(1, awaitItem().size)

            dao.insert(book(uri = "content://books/new", addedAt = 2))
            assertEquals(listOf("content://books/new", "content://books/old"), awaitItem().map { it.uri })
        }
    }

    @Test
    fun `a duplicate uri is ignored`() = runTest {
        dao.insert(book())

        assertEquals(-1L, dao.insert(book()))
        assertEquals(1, dao.observeAll().first().size)
    }

    @Test
    fun `update stores the reading position`() = runTest {
        val id = dao.insert(book())
        val saved = checkNotNull(dao.observeById(id).first())

        dao.update(saved.copy(locator = locator(0.25f), progression = 0.25f, lastOpenedAt = 5))

        val updated = checkNotNull(dao.getById(id))
        assertEquals(locator(0.25f), updated.locator)
        assertEquals(0.25f, updated.progression)
        assertEquals(5L, updated.lastOpenedAt)
    }

    @Test
    fun `removed books are hidden but kept, and can come back`() = runTest {
        val id = dao.insert(book())

        dao.setRemoved(listOf(id), true)
        assertEquals(0, dao.observeAll().first().size)
        assertNull(dao.observeById(id).first())
        assertEquals(1, dao.getAll().size)

        dao.setRemoved(listOf(id), false)
        assertEquals(1, dao.observeAll().first().size)
    }

    @Test
    fun `finished and missing flags apply to the given books only`() = runTest {
        val first = dao.insert(book(uri = "content://books/1"))
        val second = dao.insert(book(uri = "content://books/2"))

        dao.setFinished(listOf(first), true)
        dao.setMissing(listOf(second), true)

        assertEquals(true, dao.getById(first)?.isFinished)
        assertEquals(false, dao.getById(first)?.isMissing)
        assertEquals(false, dao.getById(second)?.isFinished)
        assertEquals(true, dao.getById(second)?.isMissing)
    }

    @Test
    fun `updating the position changes nothing else`() = runTest {
        val id = dao.insert(book())
        dao.setFinished(listOf(id), true)

        dao.updatePosition(id, locator(0.7f), 0.7f, openedAt = 9)

        val book = checkNotNull(dao.getById(id))
        assertEquals(locator(0.7f), book.locator)
        assertEquals(0.7f, book.progression)
        assertEquals(9L, book.lastOpenedAt)
        assertEquals(true, book.isFinished)

        dao.markOpened(id, 12)
        assertEquals(12L, dao.getById(id)?.lastOpenedAt)
    }

    @Test
    fun `delete removes the book`() = runTest {
        val id = dao.insert(book())

        dao.delete(checkNotNull(dao.observeById(id).first()))

        assertNull(dao.observeById(id).first())
    }
}
