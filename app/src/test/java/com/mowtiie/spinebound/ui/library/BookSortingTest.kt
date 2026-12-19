package com.mowtiie.spinebound.ui.library

import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.SearchField
import com.mowtiie.spinebound.domain.model.SortDirection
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

    // Four books that differ in every way, and two of them are missing something in each.
    private val alpha = testBook(id = 10, title = "Alpha", author = "Zed", rating = 5, lastOpenedAt = 5, addedAt = 1)
    private val beta = testBook(id = 11, title = "Beta", author = "Amy", rating = 3, lastOpenedAt = 9, addedAt = 2)
    private val gamma =
        testBook(id = 12, title = "Gamma", author = null, rating = null, lastOpenedAt = null, addedAt = 3)
    private val delta = testBook(id = 13, title = "Delta", author = "Amy", rating = 3, lastOpenedAt = null, addedAt = 4)
    private val mixed = listOf(gamma, alpha, delta, beta)

    private fun List<Book>.titles(sort: BookSort, direction: SortDirection) =
        sortedFor(sort, direction).map { it.title }

    @Test
    fun `every field sorts both ways, with the books that have no value last either way`() {
        val up = SortDirection.ASCENDING
        val down = SortDirection.DESCENDING

        assertEquals(listOf("Alpha", "Beta", "Delta", "Gamma"), mixed.titles(BookSort.TITLE, up))
        assertEquals(listOf("Gamma", "Delta", "Beta", "Alpha"), mixed.titles(BookSort.TITLE, down))

        // Books with no author last, and the same author's books by title, both ways.
        assertEquals(listOf("Beta", "Delta", "Alpha", "Gamma"), mixed.titles(BookSort.AUTHOR, up))
        assertEquals(listOf("Alpha", "Beta", "Delta", "Gamma"), mixed.titles(BookSort.AUTHOR, down))

        // Never opened last, the newest added of them first.
        assertEquals(listOf("Alpha", "Beta", "Delta", "Gamma"), mixed.titles(BookSort.RECENTLY_READ, up))
        assertEquals(listOf("Beta", "Alpha", "Delta", "Gamma"), mixed.titles(BookSort.RECENTLY_READ, down))

        assertEquals(listOf("Alpha", "Beta", "Gamma", "Delta"), mixed.titles(BookSort.DATE_ADDED, up))
        assertEquals(listOf("Delta", "Gamma", "Beta", "Alpha"), mixed.titles(BookSort.DATE_ADDED, down))

        // Unrated last, and the same rating by title.
        assertEquals(listOf("Beta", "Delta", "Alpha", "Gamma"), mixed.titles(BookSort.RATING, up))
        assertEquals(listOf("Alpha", "Beta", "Delta", "Gamma"), mixed.titles(BookSort.RATING, down))
    }

    @Test
    fun `without a direction, a field goes the way it is usually read`() {
        assertEquals(SortDirection.ASCENDING, BookSort.TITLE.defaultDirection)
        assertEquals(SortDirection.ASCENDING, BookSort.AUTHOR.defaultDirection)
        assertEquals(SortDirection.DESCENDING, BookSort.RECENTLY_READ.defaultDirection)
        assertEquals(SortDirection.DESCENDING, BookSort.DATE_ADDED.defaultDirection)
        assertEquals(SortDirection.DESCENDING, BookSort.RATING.defaultDirection)
        BookSort.entries.forEach {
            assertEquals(mixed.sortedFor(it, it.defaultDirection), mixed.sortedFor(it))
        }
    }
}
