package com.mowtiie.spinebound.ui.details

import com.mowtiie.spinebound.MainDispatcherRule
import com.mowtiie.spinebound.core.STOP_TIMEOUT_MILLIS
import com.mowtiie.spinebound.data.repository.RelocateResult
import com.mowtiie.spinebound.fake.FakeBookRepository
import com.mowtiie.spinebound.fake.testBook
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BookDetailsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val books = FakeBookRepository()

    private suspend fun TestScope.loadedViewModel(): BookDetailsViewModel {
        val viewModel = BookDetailsViewModel(1L, books)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        books.emit(listOf(testBook(id = 1)))
        return viewModel
    }

    @Test
    fun `shows the book and where its file is`() = runTest {
        val state = loadedViewModel().uiState.value

        assertEquals(testBook(id = 1), state.book)
        assertEquals("path of content://books/1", state.location)
    }

    @Test
    fun `is gone once the book disappears`() = runTest {
        val viewModel = loadedViewModel()

        books.emit(emptyList())

        assertTrue(viewModel.uiState.value.isGone)
    }

    @Test
    fun `toggles finished`() = runTest {
        loadedViewModel().onFinishedToggled()

        assertEquals(listOf("finished [1] true"), books.calls)
    }

    @Test
    fun `saving the cover says whether it worked, once`() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onCoverSaveClick()
        assertEquals(true, viewModel.uiState.value.coverSaveResult)
        viewModel.onCoverSaveResultShown()
        assertNull(viewModel.uiState.value.coverSaveResult)

        books.coverSaved = false
        viewModel.onCoverSaveClick()
        assertEquals(false, viewModel.uiState.value.coverSaveResult)
        assertEquals(listOf("save cover 1", "save cover 1"), books.calls)
    }

    @Test
    fun `toggles favorite and sets the rating`() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onFavoriteToggled()
        viewModel.onRatingSelected(5)
        viewModel.onRatingSelected(null)

        assertEquals(listOf("favorite [1] true", "rating [1] 5", "rating [1] null"), books.calls)
    }

    @Test
    fun `a confirmed removal is purged at once`() = runTest {
        loadedViewModel().onRemoveConfirmed()

        assertEquals(listOf("remove [1]", "purge [1]"), books.calls)
    }

    @Test
    fun `reports the result of locating a file until it is shown`() = runTest {
        val viewModel = loadedViewModel()
        books.relocateResult = RelocateResult.ALREADY_IN_LIBRARY

        viewModel.onFileLocated("content://new")
        assertEquals(RelocateResult.ALREADY_IN_LIBRARY, viewModel.uiState.value.locateResult)

        viewModel.onLocateResultShown()
        assertNull(viewModel.uiState.value.locateResult)
    }

    @Test
    fun `a removed book is not remembered as gone once it is back and looked at again`() = runTest {
        val viewModel = BookDetailsViewModel(1L, books)
        val first = launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        books.emit(emptyList())
        runCurrent()
        assertTrue(viewModel.uiState.value.isGone)

        first.cancel()
        advanceTimeBy(STOP_TIMEOUT_MILLIS + 1)

        assertFalse(viewModel.uiState.value.isGone)
    }

    @Test
    fun `opening the cover asks the book for a sharper one, and closing forgets it`() = runTest {
        val viewModel = loadedViewModel()
        books.fullCover = byteArrayOf(1, 2, 3)

        viewModel.onCoverOpened()

        assertTrue(viewModel.uiState.value.isCoverOpen)
        assertTrue(byteArrayOf(1, 2, 3).contentEquals(viewModel.uiState.value.fullCover))
        assertTrue("full cover 1" in books.calls)

        viewModel.onCoverClosed()

        assertFalse(viewModel.uiState.value.isCoverOpen)
        assertNull(viewModel.uiState.value.fullCover)
    }

    @Test
    fun `a book that has no sharper cover keeps the stored one showing`() = runTest {
        val viewModel = loadedViewModel()
        books.fullCover = null

        viewModel.onCoverOpened()

        assertTrue(viewModel.uiState.value.isCoverOpen)
        assertNull(viewModel.uiState.value.fullCover)
    }
}
