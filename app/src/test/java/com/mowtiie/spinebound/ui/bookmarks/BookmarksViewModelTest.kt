package com.mowtiie.spinebound.ui.bookmarks

import com.mowtiie.spinebound.MainDispatcherRule
import com.mowtiie.spinebound.domain.model.Bookmark
import com.mowtiie.spinebound.fake.FakeBookRepository
import com.mowtiie.spinebound.fake.FakeBookmarkRepository
import com.mowtiie.spinebound.fake.testBook
import com.mowtiie.spinebound.fake.testLocator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class BookmarksViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val books = FakeBookRepository()
    private val bookmarks = FakeBookmarkRepository()

    private val emma = testBook(id = 1, title = "Emma")
    private val dracula = testBook(id = 2, title = "Dracula")

    private fun bookmark(id: Long, bookId: Long, progression: Double, createdAt: Long) = Bookmark(
        id = id,
        bookId = bookId,
        locator = testLocator(progression = progression),
        chapterTitle = null,
        snippet = null,
        progression = progression.toFloat(),
        createdAt = createdAt
    )

    private suspend fun TestScope.loadedViewModel(vararg all: Bookmark): BookmarksViewModel {
        bookmarks.bookmarks.value = all.toList()
        val viewModel = BookmarksViewModel(books, bookmarks)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        books.emit(listOf(emma, dracula))
        return viewModel
    }

    @Test
    fun `is empty before any bookmark, and not while loading`() = runTest {
        val viewModel = BookmarksViewModel(books, bookmarks)
        assertTrue(viewModel.uiState.value.isLoading)
        assertTrue(!viewModel.uiState.value.isEmpty)

        assertTrue(loadedViewModel().uiState.value.isEmpty)
    }

    @Test
    fun `groups bookmarks by book, the newest bookmark first, each in reading order`() = runTest {
        val viewModel = loadedViewModel(
            bookmark(1, bookId = 1, progression = 0.8, createdAt = 10),
            bookmark(2, bookId = 1, progression = 0.2, createdAt = 11),
            bookmark(3, bookId = 2, progression = 0.5, createdAt = 50)
        )

        val groups = viewModel.uiState.value.groups

        assertEquals(listOf(dracula, emma), groups.map { it.book })
        assertEquals(listOf(2L, 1L), groups[1].bookmarks.map { it.id })
    }

    @Test
    fun `leaves out bookmarks of books that are gone`() = runTest {
        val viewModel = loadedViewModel(bookmark(1, bookId = 99, progression = 0.1, createdAt = 1))

        assertTrue(viewModel.uiState.value.isEmpty)
    }

    @Test
    fun `a deleted bookmark can be undone, and expires`() = runTest {
        val first = bookmark(1, bookId = 1, progression = 0.1, createdAt = 1)
        val viewModel = loadedViewModel(first)

        viewModel.onDelete(first)
        assertEquals(listOf(first), viewModel.uiState.value.removed)
        assertTrue(viewModel.uiState.value.isEmpty)

        viewModel.onUndo(listOf(first))
        assertTrue(viewModel.uiState.value.removed.isEmpty())
        assertEquals(1, viewModel.uiState.value.groups.size)

        viewModel.onDelete(first)
        viewModel.onUndoExpired(listOf(first))
        assertTrue(viewModel.uiState.value.removed.isEmpty())
        assertTrue(viewModel.uiState.value.isEmpty)
    }
}
