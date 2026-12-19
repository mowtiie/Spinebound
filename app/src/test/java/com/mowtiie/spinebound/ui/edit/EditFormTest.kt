package com.mowtiie.spinebound.ui.edit

import com.mowtiie.spinebound.domain.model.BookFields
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditFormTest {
    private val fields = BookFields(
        title = "Middlemarch",
        subtitle = "A Study of Provincial Life",
        author = "George Eliot,  Mary Ann Evans",
        publisher = "Blackwood",
        language = "en",
        isbn = "9780306406157",
        publishedAt = 1_000L,
        series = "The Saga",
        seriesIndex = 2.0,
        subjects = listOf("Classic", "Fiction")
    )
    private val form = fields.toForm()

    @Test
    fun `a form made from a book's fields gives the same fields back`() {
        assertEquals(fields, form.toFields(fields))
        assertEquals("2", form.seriesNumber)
        assertEquals("Classic, Fiction", form.tags)
    }

    @Test
    fun `a fraction in a series number is kept`() {
        val halfway = fields.copy(seriesIndex = 2.5)

        assertEquals("2.5", halfway.toForm().seriesNumber)
        assertEquals(halfway, halfway.toForm().toFields(halfway))
    }

    @Test
    fun `names that were not touched keep their exact text, however they were spaced`() {
        val respaced = form.copy(authors = "George Eliot,Mary Ann Evans")

        assertEquals("George Eliot,  Mary Ann Evans", respaced.toFields(fields).author)
    }

    @Test
    fun `names that were edited are tidied`() {
        val edited = form.copy(authors = " Ada ,, Bob ", tags = "Gothic,  Horror,Gothic")

        val result = edited.toFields(fields)

        assertEquals("Ada, Bob", result.author)
        assertEquals(listOf("Gothic", "Horror"), result.subjects)
    }

    @Test
    fun `a cleared field is nothing, and a cleared list of tags is none`() {
        val cleared = form.copy(subtitle = "  ", authors = "", tags = "", publisher = "")

        val result = cleared.toFields(fields)

        assertNull(result.subtitle)
        assertNull(result.author)
        assertNull(result.publisher)
        assertEquals(emptyList<String>(), result.subjects)
    }

    @Test
    fun `a series number may use a comma, and is nothing without a series`() {
        assertEquals(2.5, form.copy(seriesNumber = "2,5").toFields(fields).seriesIndex)
        assertEquals(0.0, form.copy(seriesNumber = "0").toFields(fields).seriesIndex)
        assertNull(form.copy(seriesNumber = "").toFields(fields).seriesIndex)
        assertNull(form.copy(series = " ", seriesNumber = "3").toFields(fields).seriesIndex)
    }

    @Test
    fun `a number that is not one is an error`() {
        assertFalse(form.copy(seriesNumber = "2").hasNumberError)
        assertFalse(form.copy(seriesNumber = "").hasNumberError)
        assertTrue(form.copy(seriesNumber = "two").hasNumberError)
        assertTrue(form.copy(seriesNumber = "-1").hasNumberError)
        assertTrue(form.copy(seriesNumber = "NaN").hasNumberError)
    }

    @Test
    fun `an ISBN is kept without its hyphens, and one that is not valid is an error`() {
        assertEquals("9780306406157", form.copy(isbn = "978-0-306-40615-7").toFields(fields).isbn)
        assertFalse(form.copy(isbn = "").hasIsbnError)
        assertNull(form.copy(isbn = "").toFields(fields).isbn)
        assertTrue(form.copy(isbn = "12345").hasIsbnError)
        assertFalse(form.copy(isbn = "978-0-306-40615-7").hasIsbnError)
    }

    @Test
    fun `a title is needed`() {
        assertTrue(form.copy(title = "  ").hasTitleError)
        assertFalse(form.copy(title = "Emma").hasTitleError)
        assertEquals("Emma", form.copy(title = " Emma ").toFields(fields).title)
        assertTrue(form.copy(title = "").isValid.not())
        assertTrue(form.isValid)
    }

    @Test
    fun `forms are compared as they would be saved`() {
        val spaced = form.copy(
            title = " Middlemarch ",
            authors = "George Eliot,Mary Ann Evans",
            isbn = "978-0-306-40615-7",
            tags = "Classic,Fiction"
        )

        assertEquals(
            fields.copy(author = "George Eliot, Mary Ann Evans").toForm().normalized(),
            spaced.normalized()
        )
        assertFalse(form.copy(subtitle = "Another").normalized() == form.normalized())
    }
}
