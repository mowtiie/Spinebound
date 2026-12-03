package com.mowtiie.spinebound.ui.library

import app.cash.turbine.test
import com.mowtiie.spinebound.MainDispatcherRule
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.fake.FakeBookRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LibraryViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeBookRepository()

    @Test
    fun `is loading, not empty, before the books arrive`() = runTest {
        LibraryViewModel(repository).uiState.test {
            val state = awaitItem()
            assertTrue(state.isLoading)
            assertFalse(state.isEmpty)
        }
    }

    @Test
    fun `is empty when there are no books`() = runTest {
        LibraryViewModel(repository).uiState.test {
            awaitItem()
            repository.emit(emptyList())
            assertTrue(awaitItem().isEmpty)
        }
    }

    @Test
    fun `follows the repository as books change`() = runTest {
        LibraryViewModel(repository).uiState.test {
            awaitItem()
            repository.emit(listOf(BOOK))
            val state = awaitItem()
            assertEquals(listOf(BOOK), state.books)
            assertFalse(state.isEmpty)

            repository.emit(emptyList())
            assertTrue(awaitItem().isEmpty)
        }
    }

    private companion object {
        val BOOK = Book(
            id = 1,
            uri = "content://books/1",
            title = "Middlemarch",
            author = "George Eliot",
            description = null,
            publisher = null,
            language = "en",
            coverPath = null,
            fileSize = 1024,
            addedAt = 1,
            lastOpenedAt = null,
            progression = 0f,
            locator = null,
            isFinished = false,
            isMissing = false,
            folderId = null
        )
    }
}
