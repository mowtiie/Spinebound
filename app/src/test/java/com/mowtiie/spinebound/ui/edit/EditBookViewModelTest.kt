package com.mowtiie.spinebound.ui.edit

import com.mowtiie.spinebound.MainDispatcherRule
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.CoverChange
import com.mowtiie.spinebound.domain.model.OnlineCoverResult
import com.mowtiie.spinebound.domain.model.fields
import com.mowtiie.spinebound.fake.FakeBookRepository
import com.mowtiie.spinebound.fake.testBook
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EditBookViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val books = FakeBookRepository()
    private val book = testBook(id = 1, title = "Middlemarch", author = "George Eliot", publisher = "Blackwood")

    private suspend fun viewModel(shown: Book = book): EditBookViewModel {
        books.emit(listOf(shown))
        return EditBookViewModel(shown.id, books)
    }

    // A book the reader has already changed: its title and a picture of their own.
    private val editedBook = book.copy(
        title = "Middlemarch, Revised",
        original = book.fields,
        hasCustomCover = true,
        coverPath = "covers/chosen.jpg",
        bookCoverPath = "covers/book.jpg"
    )

    @Test
    fun `opens with what the book shows, and nothing to save yet`() = runTest {
        val state = viewModel().uiState.value

        assertFalse(state.isLoading)
        assertEquals("Middlemarch", state.form.title)
        assertEquals("George Eliot", state.form.authors)
        assertEquals(state.form, state.original)
        assertFalse(state.hasChanges)
        assertFalse(state.canSave)
        assertFalse(state.canRestoreAll)
    }

    @Test
    fun `a book already edited opens with the edit, and restores to what the book says`() = runTest {
        val viewModel = viewModel(editedBook)

        val state = viewModel.uiState.value
        assertEquals("Middlemarch, Revised", state.form.title)
        assertEquals("Middlemarch", state.original.title)
        assertFalse(state.hasChanges)
        assertTrue(state.canRestoreAll)
        assertTrue(state.isCoverEdited)
        assertEquals("covers/chosen.jpg", state.coverPath)

        viewModel.onRestoreAll()

        val restored = viewModel.uiState.value
        assertEquals("Middlemarch", restored.form.title)
        assertEquals(CoverChange.Restore, restored.coverChange)
        assertEquals("covers/book.jpg", restored.coverPath)
        assertTrue(restored.hasChanges)
        assertFalse(restored.isCoverEdited)
    }

    @Test
    fun `is gone when the book is not there`() = runTest {
        books.emit(emptyList())

        assertTrue(EditBookViewModel(1, books).uiState.value.isGone)
    }

    @Test
    fun `changing a field allows saving, until it is invalid`() = runTest {
        val viewModel = viewModel()

        viewModel.onFormChange(viewModel.uiState.value.form.copy(subtitle = "A Study"))
        assertTrue(viewModel.uiState.value.canSave)

        viewModel.onFormChange(viewModel.uiState.value.form.copy(title = " "))
        assertFalse(viewModel.uiState.value.canSave)

        viewModel.onFormChange(viewModel.uiState.value.form.copy(title = "Middlemarch", subtitle = ""))
        assertFalse(viewModel.uiState.value.hasChanges)
    }

    @Test
    fun `saving hands over the fields and the cover change`() = runTest {
        val viewModel = viewModel()
        viewModel.onFormChange(viewModel.uiState.value.form.copy(authors = "Mary Ann Evans"))
        viewModel.onCoverPicked("content://pictures/1")

        viewModel.onSaveClick()

        val (id, fields, cover) = books.savedEdits.single()
        assertEquals(1L, id)
        assertEquals("Mary Ann Evans", fields.author)
        assertEquals("Blackwood", fields.publisher)
        assertEquals(CoverChange.Replace("content://pictures/1"), cover)
        assertTrue(viewModel.uiState.value.isSaved)
        assertFalse(viewModel.uiState.value.isSaving)
    }

    @Test
    fun `nothing is saved when nothing changed or a field is invalid`() = runTest {
        val viewModel = viewModel()
        viewModel.onSaveClick()
        viewModel.onFormChange(viewModel.uiState.value.form.copy(isbn = "12345"))
        viewModel.onSaveClick()

        assertTrue(books.savedEdits.isEmpty())
    }

    @Test
    fun `a failed save says why, once, and the form stays`() = runTest {
        val viewModel = viewModel()
        books.saveResult = false
        viewModel.onFormChange(viewModel.uiState.value.form.copy(subtitle = "A Study"))

        viewModel.onSaveClick()

        assertEquals(SaveFailure.OTHER, viewModel.uiState.value.saveFailure)
        assertFalse(viewModel.uiState.value.isSaved)
        assertEquals("A Study", viewModel.uiState.value.form.subtitle)
        viewModel.onSaveFailureShown()
        assertNull(viewModel.uiState.value.saveFailure)

        viewModel.onCoverPicked("content://pictures/1")
        viewModel.onSaveClick()
        assertEquals(SaveFailure.COVER, viewModel.uiState.value.saveFailure)
    }

    @Test
    fun `a picture just chosen is dropped on restoring, with nothing of the reader's own to put back`() = runTest {
        val viewModel = viewModel()
        viewModel.onCoverPicked("content://pictures/1")
        assertEquals("content://pictures/1", viewModel.uiState.value.pickedCover)
        assertTrue(viewModel.uiState.value.isCoverEdited)

        viewModel.onCoverRestored()

        assertEquals(CoverChange.Keep, viewModel.uiState.value.coverChange)
        assertNull(viewModel.uiState.value.pickedCover)
        assertFalse(viewModel.uiState.value.hasChanges)
    }

    @Test
    fun `restoring the cover of an edited book puts back the book's own on saving`() = runTest {
        val viewModel = viewModel(editedBook)
        viewModel.onCoverPicked("content://pictures/2")

        viewModel.onCoverRestored()

        assertEquals(CoverChange.Restore, viewModel.uiState.value.coverChange)
        assertTrue(viewModel.uiState.value.hasChanges)
    }

    @Test
    fun `asks before discarding, and can be told to keep editing`() = runTest {
        val viewModel = viewModel()

        viewModel.onDiscardRequested()
        assertTrue(viewModel.uiState.value.isConfirmingDiscard)

        viewModel.onDiscardDismissed()
        assertFalse(viewModel.uiState.value.isConfirmingDiscard)
    }

    @Test
    fun `a cover can be looked for only with a valid ISBN in the form`() = runTest {
        val viewModel = viewModel()
        assertFalse(viewModel.uiState.value.canFindCover)

        viewModel.onFormChange(viewModel.uiState.value.form.copy(isbn = "12345"))
        assertFalse(viewModel.uiState.value.canFindCover)
        viewModel.onFindCoverClick()
        assertTrue(books.calls.none { it.startsWith("find cover") })

        viewModel.onFormChange(viewModel.uiState.value.form.copy(isbn = "978-0-306-40615-7"))
        assertTrue(viewModel.uiState.value.canFindCover)
    }

    @Test
    fun `a cover found online becomes the new cover, to be saved or not`() = runTest {
        val viewModel = viewModel()
        books.onlineCover = OnlineCoverResult.Found("file:///drafts/0.jpg")
        viewModel.onFormChange(viewModel.uiState.value.form.copy(isbn = "9780306406157"))

        viewModel.onFindCoverClick()

        assertEquals(listOf("find cover 9780306406157"), books.calls)
        val state = viewModel.uiState.value
        assertEquals(CoverChange.Replace("file:///drafts/0.jpg"), state.coverChange)
        assertFalse(state.isFindingCover)
        assertTrue(state.canSave)
        assertTrue(books.savedEdits.isEmpty())
    }

    @Test
    fun `no cover online and an unreachable service are told apart, once, and change nothing`() = runTest {
        val viewModel = viewModel()
        viewModel.onFormChange(viewModel.uiState.value.form.copy(isbn = "9780306406157"))

        books.onlineCover = OnlineCoverResult.NotFound
        viewModel.onFindCoverClick()
        assertEquals(FindFailure.NOT_FOUND, viewModel.uiState.value.findFailure)
        viewModel.onFindFailureShown()
        assertNull(viewModel.uiState.value.findFailure)

        books.onlineCover = OnlineCoverResult.Failed
        viewModel.onFindCoverClick()
        assertEquals(FindFailure.UNREACHABLE, viewModel.uiState.value.findFailure)
        assertEquals(CoverChange.Keep, viewModel.uiState.value.coverChange)
        assertFalse(viewModel.uiState.value.isFindingCover)
    }
}
