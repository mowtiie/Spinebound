package com.mowtiie.spinebound.data.repository

import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.data.db.DatabaseTest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkRepositoryTest : DatabaseTest() {
    private val repository get() = DefaultBookmarkRepository(database.bookmarkDao(), Clock())

    @Test
    fun `an added bookmark keeps its place and text`() = runTest {
        val bookId = database.bookDao().insert(book())

        repository.add(bookId, locator(0.25f), "Chapter 2", "Some words")

        val bookmark = repository.observe(bookId).first().single()
        assertEquals(locator(0.25f), bookmark.locator)
        assertEquals("Chapter 2", bookmark.chapterTitle)
        assertEquals("Some words", bookmark.snippet)
        assertEquals(0.25f, bookmark.progression)
        assertTrue(bookmark.createdAt > 0)
    }

    @Test
    fun `restoring puts deleted bookmarks back as they were`() = runTest {
        val bookId = database.bookDao().insert(book())
        repository.add(bookId, locator(0.25f), "One", null)
        repository.add(bookId, locator(0.75f), null, null)
        val before = repository.observe(bookId).first()

        repository.delete(before)
        assertEquals(0, repository.observe(bookId).first().size)
        repository.restore(before)

        assertEquals(before, repository.observe(bookId).first())
    }

    @Test
    fun `pages sharing a whole-book progression are ordered by their place in the file`() = runTest {
        val bookId = database.bookDao().insert(book())
        listOf(0.6, 0.4).forEach { within ->
            val locator = locator(0.5f).copyWithLocations(progression = within, totalProgression = 0.5)
            repository.add(bookId, locator, null, null)
        }

        val order = repository.observe(bookId).first().map { it.locator.locations.progression }

        assertEquals(listOf(0.4, 0.6), order)
    }

    @Test
    fun `a bookmark with an unreadable position is left out`() = runTest {
        val bookId = database.bookDao().insert(book())
        database.bookmarkDao().insert(bookmark(bookId).copy(locatorJson = "not json"))

        assertEquals(emptyList<Any>(), repository.observe(bookId).first())
    }
}
