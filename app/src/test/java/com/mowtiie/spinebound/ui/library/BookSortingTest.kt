package com.mowtiie.spinebound.ui.library

import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.SearchField
import com.mowtiie.spinebound.fake.testBook
import java.util.Locale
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
    fun `matches title or author`() {
        assertEquals(listOf(emma), books.matching(" AUSTEN "))
        assertEquals(listOf(dracula), books.matching("drac"))
        assertEquals(books, books.matching("  "))
        assertEquals(emptyList<Any>(), books.matching("ulysses"))
    }

    @Test
    fun `matches the chosen fields, and language by code or name`() {
        val walden = testBook(
            id = 4,
            title = "Walden",
            publisher = "Ticknor and Fields",
            language = "de",
            description = "Two years in the woods"
        )
        val all = books + walden

        assertEquals(listOf(walden), all.matching("ticknor", setOf(SearchField.PUBLISHER)))
        assertEquals(emptyList<Any>(), all.matching("ticknor"))
        assertEquals(listOf(walden), all.matching("woods", setOf(SearchField.DESCRIPTION)))
        assertEquals(listOf(walden), all.matching("de", setOf(SearchField.LANGUAGE)))
        assertEquals(
            listOf(walden),
            all.matching(Locale.forLanguageTag("de").displayName, setOf(SearchField.LANGUAGE))
        )
    }

    @Test
    fun `every book has one status, with missing and finished ahead of reading`() {
        assertEquals(BookStatus.NOT_STARTED, testBook().status)
        assertEquals(BookStatus.READING, testBook(lastOpenedAt = 1).status)
        assertEquals(BookStatus.FINISHED, testBook(lastOpenedAt = 1, isFinished = true).status)
        assertEquals(BookStatus.MISSING, testBook(isFinished = true).copy(isMissing = true).status)
    }
}
