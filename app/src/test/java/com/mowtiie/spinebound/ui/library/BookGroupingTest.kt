package com.mowtiie.spinebound.ui.library

import com.mowtiie.spinebound.domain.model.GroupField
import com.mowtiie.spinebound.domain.model.GroupLevel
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

    private fun List<ShelfEntry>.headings() = filterIsInstance<ShelfEntry.Header>().map { it.depth to it.name }

    private fun List<ShelfEntry>.titles() = filterIsInstance<ShelfEntry.Item>().map { it.book.title }

    @Test
    fun `without grouping the books are listed as they are`() {
        val shelf = shelfOf(listOf(emma, dracula), emptyList())

        assertEquals(listOf("Emma", "Dracula"), shelf.titles())
        assertTrue(shelf.none { it is ShelfEntry.Header })
    }

    @Test
    fun `a level with every value gets a heading for each, in order, with those without one last`() {
        val shelf = shelfOf(listOf(emma, dracula, persuasion, anonymous), listOf(GroupLevel(GroupField.AUTHOR)))

        assertEquals(
            listOf(0 to "Bram Stoker", 0 to "Jane Austen", 0 to null),
            shelf.headings()
        )
        assertEquals(listOf("Dracula", "Emma", "Persuasion", "Beowulf"), shelf.titles())
        assertEquals(listOf(1, 2, 1), shelf.filterIsInstance<ShelfEntry.Header>().map { it.count })
    }

    @Test
    fun `a book with several authors is listed under each, and its cover is shared once`() {
        val together = testBook(id = 5, title = "Good Omens", author = "Neil Gaiman, Terry Pratchett")

        val shelf = shelfOf(listOf(together), listOf(GroupLevel(GroupField.AUTHOR)))
        val items = shelf.filterIsInstance<ShelfEntry.Item>()

        assertEquals(listOf(0 to "Neil Gaiman", 0 to "Terry Pratchett"), shelf.headings())
        assertEquals(listOf(true, false), items.map { it.isFirst })
        // Both rows need their own keys.
        assertEquals(2, shelf.map { it.key }.toSet().size - 2)
    }

    @Test
    fun `two levels nest the second inside the first`() {
        val shelf = shelfOf(
            listOf(emma, persuasion, dracula),
            listOf(GroupLevel(GroupField.AUTHOR), GroupLevel(GroupField.PUBLISHER))
        )

        assertEquals(
            listOf(
                0 to "Bram Stoker",
                1 to "Penguin",
                0 to "Jane Austen",
                1 to "Oxford",
                1 to "Penguin"
            ),
            shelf.headings()
        )
        assertEquals(listOf("Dracula", "Persuasion", "Emma"), shelf.titles())
    }

    @Test
    fun `a level with a value narrows the books and adds no heading`() {
        val levels = listOf(GroupLevel(GroupField.AUTHOR, "Jane Austen"), GroupLevel(GroupField.PUBLISHER))
        val books = listOf(emma, persuasion, dracula).pinnedBy(levels)
        val shelf = shelfOf(books, levels)

        assertEquals(listOf("Emma", "Persuasion"), books.map { it.title })
        assertEquals(listOf(0 to "Oxford", 0 to "Penguin"), shelf.headings())
    }

    @Test
    fun `the first level can be pinned while the second groups`() {
        val levels = listOf(GroupLevel(GroupField.PUBLISHER, "Penguin"), GroupLevel(GroupField.AUTHOR))

        val shelf = shelfOf(listOf(emma, persuasion, dracula).pinnedBy(levels), levels)

        assertEquals(listOf(0 to "Bram Stoker", 0 to "Jane Austen"), shelf.headings())
        assertEquals(listOf("Dracula", "Emma"), shelf.titles())
    }

    @Test
    fun `a series is read in the order of its numbers, the unnumbered last`() {
        val third = testBook(id = 6, title = "C", series = "Saga", seriesIndex = 3.0)
        val first = testBook(id = 7, title = "A", series = "Saga", seriesIndex = 1.0)
        val half = testBook(id = 8, title = "B", series = "Saga", seriesIndex = 1.5)
        val loose = testBook(id = 9, title = "D", series = "Saga")
        val other = testBook(id = 10, title = "E")

        val shelf = shelfOf(listOf(third, loose, first, other, half), listOf(GroupLevel(GroupField.SERIES)))

        assertEquals(listOf(0 to "Saga", 0 to null), shelf.headings())
        assertEquals(listOf("A", "B", "C", "D", "E"), shelf.titles())
    }

    @Test
    fun `tags are the subjects, and a book without any goes last`() {
        val gothic = testBook(id = 11, title = "Dracula", subjects = listOf("Gothic", "Vampires"))
        val plain = testBook(id = 12, title = "Walden")

        val shelf = shelfOf(listOf(plain, gothic), listOf(GroupLevel(GroupField.TAGS)))

        assertEquals(listOf(0 to "Gothic", 0 to "Vampires", 0 to null), shelf.headings())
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
        assertTrue(shelfOf(emptyList(), listOf(GroupLevel(GroupField.AUTHOR))).isEmpty())
        assertFalse(shelfOf(listOf(emma), listOf(GroupLevel(GroupField.AUTHOR))).isEmpty())
    }
}
