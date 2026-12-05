package com.mowtiie.spinebound.ui.library

import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.fake.testBook
import org.junit.Assert.assertEquals
import org.junit.Test

class BookSortingTest {
    private val anonymous = testBook(id = 1, title = "beowulf", author = null, addedAt = 3)
    private val emma = testBook(id = 2, title = "Emma", author = "Jane Austen", addedAt = 1, lastOpenedAt = 9)
    private val dracula = testBook(id = 3, title = "Dracula", author = "bram Stoker", addedAt = 2)
    private val books = listOf(emma, dracula, anonymous)

    @Test
    fun `sorts every way, ignoring case`() {
        assertEquals(listOf(anonymous, dracula, emma), books.sortedFor(BookSort.TITLE))
        assertEquals(listOf(dracula, emma, anonymous), books.sortedFor(BookSort.AUTHOR))
        assertEquals(listOf(emma, anonymous, dracula), books.sortedFor(BookSort.RECENTLY_READ))
        assertEquals(listOf(anonymous, dracula, emma), books.sortedFor(BookSort.DATE_ADDED))
    }

    @Test
    fun `continue reading lists up to ten opened books, newest first`() {
        val opened = (1..12L).map { testBook(id = it, lastOpenedAt = it) }
        val excluded = listOf(
            testBook(id = 20),
            testBook(id = 21, lastOpenedAt = 99, isFinished = true),
            testBook(id = 22, lastOpenedAt = 99).copy(isMissing = true)
        )

        val row = (opened + excluded).continueReading()

        assertEquals((12 downTo 3).map { it.toLong() }, row.map { it.id })
    }

    @Test
    fun `matches title or author`() {
        assertEquals(listOf(emma), books.matching(" AUSTEN "))
        assertEquals(listOf(dracula), books.matching("drac"))
        assertEquals(books, books.matching("  "))
        assertEquals(emptyList<Any>(), books.matching("ulysses"))
    }

    @Test
    fun `every book has one status, with missing and finished ahead of reading`() {
        assertEquals(BookStatus.NOT_STARTED, testBook().status)
        assertEquals(BookStatus.READING, testBook(lastOpenedAt = 1).status)
        assertEquals(BookStatus.FINISHED, testBook(lastOpenedAt = 1, isFinished = true).status)
        assertEquals(BookStatus.MISSING, testBook(isFinished = true).copy(isMissing = true).status)
    }
}
