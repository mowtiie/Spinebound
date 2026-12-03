package com.mowtiie.spinebound.ui.details

import androidx.lifecycle.SavedStateHandle
import com.mowtiie.spinebound.MainDispatcherRule
import com.mowtiie.spinebound.data.repository.RelocateResult
import com.mowtiie.spinebound.fake.FakeBookRepository
import com.mowtiie.spinebound.fake.testBook
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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
        val viewModel = BookDetailsViewModel(SavedStateHandle(mapOf(BookDetailsViewModel.KEY_BOOK_ID to 1L)), books)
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
}
