package com.mowtiie.spinebound.data.repository

import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.data.db.DatabaseTest
import com.mowtiie.spinebound.data.db.entity.HighlightEntity
import com.mowtiie.spinebound.domain.model.HighlightColor
import com.mowtiie.spinebound.domain.model.HighlightStyle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HighlightRepositoryTest : DatabaseTest() {
    private val repository get() = DefaultHighlightRepository(database.highlightDao(), Clock())

    @Test
    fun `an added highlight keeps its place, words, color and note`() = runTest {
        val bookId = database.bookDao().insert(book())

        repository.add(bookId, locator(0.25f), "Some words", HighlightColor.GREEN, "A note")

        val highlight = repository.observe(bookId).first().single()
        assertEquals(locator(0.25f), highlight.locator)
        assertEquals("Some words", highlight.text)
        assertEquals(HighlightColor.GREEN, highlight.color)
        assertEquals("A note", highlight.note)
        assertEquals(0.25f, highlight.progression)
    }

    @Test
    fun `the same passage is not marked twice`() = runTest {
        val bookId = database.bookDao().insert(book())

        val first = repository.add(bookId, locator(0.25f), "Some words", HighlightColor.YELLOW)
        val again = repository.add(bookId, locator(0.25f), "Some words", HighlightColor.PINK)

        assertEquals(true, first.isNew)
        assertEquals(false, again.isNew)
        assertEquals(first.id, again.id)
        assertEquals(1, repository.observe(bookId).first().size)
        // What was already there is left as it was.
        assertEquals(HighlightColor.YELLOW, repository.observe(bookId).first().single().color)
    }

    @Test
    fun `color and note can change, and a blank note takes it away`() = runTest {
        val bookId = database.bookDao().insert(book())
        val id = repository.add(bookId, locator(0.25f), "Some words", HighlightColor.YELLOW).id

        repository.setColor(id, HighlightColor.BLUE)
        repository.setNote(id, "  Remember  ")
        assertEquals(HighlightColor.BLUE, repository.observe(bookId).first().single().color)
        assertEquals("Remember", repository.observe(bookId).first().single().note)

        repository.setNote(id, "   ")
        assertNull(repository.observe(bookId).first().single().note)
    }

    @Test
    fun `highlights come in reading order, and restoring puts deleted ones back as they were`() = runTest {
        val bookId = database.bookDao().insert(book())
        repository.add(bookId, locator(0.75f), "Late", HighlightColor.YELLOW, "n")
        repository.add(bookId, locator(0.25f), "Early", HighlightColor.GREEN)
        val before = repository.observe(bookId).first()
        assertEquals(listOf("Early", "Late"), before.map { it.text })

        repository.delete(before)
        assertEquals(0, repository.observe(bookId).first().size)
        repository.restore(before)

        assertEquals(before, repository.observe(bookId).first())
    }

    @Test
    fun `one with an unreadable position, or an unknown color, is handled`() = runTest {
        val bookId = database.bookDao().insert(book())
        val entity = HighlightEntity(
            bookId = bookId,
            locatorJson = "not json",
            text = "x",
            color = "YELLOW",
            progression = 0f,
            createdAt = 1
        )
        database.highlightDao().insert(entity)
        database.highlightDao().insert(
            entity.copy(locatorJson = locator(0.5f).toJSON().toString(), color = "PURPLE", style = "DOUBLE")
        )

        val shown = repository.observe(bookId).first()

        assertEquals(1, shown.size)
        assertEquals(HighlightColor.YELLOW, shown.single().color)
        assertEquals(HighlightStyle.HIGHLIGHT, shown.single().style)
    }

    @Test
    fun `a book's highlights go with it`() = runTest {
        val bookId = database.bookDao().insert(book())
        repository.add(bookId, locator(0.25f), "Some words", HighlightColor.YELLOW)

        database.bookDao().delete(checkNotNull(database.bookDao().getById(bookId)))

        assertEquals(0, repository.observeAll().first().size)
    }
}
