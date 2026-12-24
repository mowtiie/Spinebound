package com.mowtiie.spinebound.ui.library

import com.mowtiie.spinebound.domain.model.GroupField
import com.mowtiie.spinebound.domain.model.GroupLevel
import com.mowtiie.spinebound.domain.pinnedBy
import com.mowtiie.spinebound.fake.testBook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookGroupingTest {
    private val emma = testBook(id = 1, title = "Emma", author = "Jane Austen", publisher = "Penguin")
    private val persuasion = testBook(id = 2, title = "Persuasion", author = "Jane Austen", publisher = "Oxford")
    private val dracula = testBook(id = 3, title = "Dracula", author = "Bram Stoker", publisher = "Penguin")
    private val anonymous = testBook(id = 4, title = "Beowulf", author = null, publisher = null)

    private fun List<ShelfEntry>.headings() = filterIsInstance<ShelfEntry.Header>().map { it.name }

    private fun List<ShelfEntry>.titles() = filterIsInstance<ShelfEntry.Item>().map { it.book.title }

    @Test
    fun `without grouping the books are listed as they are`() {
        val shelf = shelfOf(listOf(emma, dracula), null)

        assertEquals(listOf("Emma", "Dracula"), shelf.titles())
        assertTrue(shelf.none { it is ShelfEntry.Header })
    }

    @Test
    fun `every value gets a heading, in order, with those without one last`() {
        val shelf = shelfOf(listOf(emma, dracula, persuasion, anonymous), GroupLevel(GroupField.AUTHOR))

        assertEquals(listOf("Bram Stoker", "Jane Austen", null), shelf.headings())
        assertEquals(listOf("Dracula", "Emma", "Persuasion", "Beowulf"), shelf.titles())
        assertEquals(listOf(1, 2, 1), shelf.filterIsInstance<ShelfEntry.Header>().map { it.count })
    }

    @Test
    fun `a book with several authors is listed under each, and its cover is shared once`() {
        val together = testBook(id = 5, title = "Good Omens", author = "Neil Gaiman, Terry Pratchett")

        val shelf = shelfOf(listOf(together), GroupLevel(GroupField.AUTHOR))
        val items = shelf.filterIsInstance<ShelfEntry.Item>()

        assertEquals(listOf("Neil Gaiman", "Terry Pratchett"), shelf.headings())
        assertEquals(listOf(true, false), items.map { it.isFirst })
        // Every row needs its own key.
        assertEquals(4, shelf.map { it.key }.toSet().size)
    }

    @Test
    fun `a chosen value narrows the books and adds no heading`() {
        val level = GroupLevel(GroupField.AUTHOR, "Jane Austen")
        val books = listOf(emma, persuasion, dracula).pinnedBy(level)
        val shelf = shelfOf(books, level)

        assertEquals(listOf("Emma", "Persuasion"), books.map { it.title })
        assertEquals(listOf("Emma", "Persuasion"), shelf.titles())
        assertTrue(shelf.none { it is ShelfEntry.Header })
    }

    @Test
    fun `a series is read in the order of its numbers, the unnumbered last`() {
        val third = testBook(id = 6, title = "C", series = "Saga", seriesIndex = 3.0)
        val first = testBook(id = 7, title = "A", series = "Saga", seriesIndex = 1.0)
        val half = testBook(id = 8, title = "B", series = "Saga", seriesIndex = 1.5)
        val loose = testBook(id = 9, title = "D", series = "Saga")
        val other = testBook(id = 10, title = "E")

        val shelf = shelfOf(listOf(third, loose, first, other, half), GroupLevel(GroupField.SERIES))

        assertEquals(listOf("Saga", null), shelf.headings())
        assertEquals(listOf("A", "B", "C", "D", "E"), shelf.titles())
    }

    @Test
    fun `a chosen series is read in the order of its numbers too`() {
        val second = testBook(id = 6, title = "B", series = "Saga", seriesIndex = 2.0)
        val first = testBook(id = 7, title = "A", series = "Saga", seriesIndex = 1.0)
        val level = GroupLevel(GroupField.SERIES, "Saga")

        assertEquals(listOf("A", "B"), shelfOf(listOf(second, first).pinnedBy(level), level).titles())
    }

    @Test
    fun `tags are the subjects, and a book without any goes last`() {
        val gothic = testBook(id = 11, title = "Dracula", subjects = listOf("Gothic", "Vampires"))
        val plain = testBook(id = 12, title = "Walden")

        val shelf = shelfOf(listOf(plain, gothic), GroupLevel(GroupField.TAGS))

        assertEquals(listOf("Gothic", "Vampires", null), shelf.headings())
        assertEquals(listOf("Dracula", "Dracula", "Walden"), shelf.titles())
    }

    @Test
    fun `the values to choose from are every one the books have, once, in order`() {
        val values = listOf(emma, persuasion, dracula, anonymous).valuesFor(GroupField.AUTHOR)

        assertEquals(listOf("Bram Stoker", "Jane Austen"), values)
        assertEquals(listOf("Oxford", "Penguin"), listOf(emma, persuasion, dracula).valuesFor(GroupField.PUBLISHER))
    }

    @Test
    fun `no books make no headings`() {
        assertTrue(shelfOf(emptyList(), GroupLevel(GroupField.AUTHOR)).isEmpty())
        assertFalse(shelfOf(listOf(emma), GroupLevel(GroupField.AUTHOR)).isEmpty())
    }
}
