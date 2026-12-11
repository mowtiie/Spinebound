package com.mowtiie.spinebound.ui.library

import androidx.lifecycle.SavedStateHandle
import com.mowtiie.spinebound.MainDispatcherRule
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.ImportProgress
import com.mowtiie.spinebound.domain.model.ImportState
import com.mowtiie.spinebound.domain.model.LibraryLayout
import com.mowtiie.spinebound.domain.model.MissingBooksBehavior
import com.mowtiie.spinebound.fake.FakeAppPreferencesRepository
import com.mowtiie.spinebound.fake.FakeBookRepository
import com.mowtiie.spinebound.fake.FakeImportRepository
import com.mowtiie.spinebound.fake.testBook
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val savedState = SavedStateHandle()
    private val books = FakeBookRepository()
    private val imports = FakeImportRepository()
    private val preferences = FakeAppPreferencesRepository()

    private val dracula = testBook(id = 1, title = "Dracula", author = "Bram Stoker")
    private val emma = testBook(id = 2, title = "Emma", author = "Jane Austen")

    private suspend fun TestScope.loadedViewModel(): LibraryViewModel {
        val viewModel = LibraryViewModel(savedState, books, imports, preferences)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        preferences.emit(AppSettings())
        books.emit(listOf(dracula, emma))
        return viewModel
    }

    @Test
    fun `is loading, not empty, before the books arrive`() = runTest {
        val state = LibraryViewModel(savedState, books, imports, preferences).uiState.value

        assertTrue(state.isLoading)
        assertFalse(state.isEmpty)
    }

    @Test
    fun `is empty when there are no books`() = runTest {
        val viewModel = loadedViewModel()

        books.emit(emptyList())

        assertTrue(viewModel.uiState.value.isEmpty)
    }

    @Test
    fun `sort and layout are saved and applied`() = runTest {
        val viewModel = loadedViewModel()
        // Neither was ever opened, so the newest comes first.
        assertEquals(listOf(emma, dracula), viewModel.uiState.value.books)

        viewModel.onSortSelected(BookSort.TITLE)
        viewModel.onLayoutSelected(LibraryLayout.LIST)

        assertEquals(listOf(dracula, emma), viewModel.uiState.value.books)
        assertEquals(BookSort.TITLE, viewModel.uiState.value.sort)
        assertEquals(LibraryLayout.LIST, viewModel.uiState.value.layout)
    }

    @Test
    fun `a sort is always chosen, recently read until another is picked`() = runTest {
        val viewModel = loadedViewModel()

        assertEquals(BookSort.RECENTLY_READ, viewModel.uiState.value.sort)
    }

    @Test
    fun `missing books are left out only when set to be hidden`() = runTest {
        val viewModel = loadedViewModel()
        books.emit(listOf(dracula.copy(isMissing = true), emma))
        assertEquals(2, viewModel.uiState.value.books.size)

        preferences.emit(AppSettings(missingBooksBehavior = MissingBooksBehavior.REMOVE))
        viewModel.onQueryChanged("dracula")

        assertEquals(listOf(emma), viewModel.uiState.value.books)
        assertTrue(viewModel.uiState.value.searchResults.isEmpty())

        books.emit(listOf(dracula, emma))
        assertEquals(2, viewModel.uiState.value.books.size)
    }

    @Test
    fun `a query narrows the search results but not the library`() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onQueryChanged("austen")

        assertEquals(listOf(emma), viewModel.uiState.value.searchResults)
        assertEquals(2, viewModel.uiState.value.books.size)
    }

    @Test
    fun `selection toggles, clears and forgets vanished books`() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onSelectionToggled(1)
        viewModel.onSelectionToggled(2)
        viewModel.onSelectionToggled(1)
        assertEquals(setOf(2L), viewModel.uiState.value.selectedIds)

        books.emit(listOf(dracula))
        assertFalse(viewModel.uiState.value.isSelecting)

        viewModel.onSelectionToggled(1)
        viewModel.onSelectionCleared()
        assertFalse(viewModel.uiState.value.isSelecting)
    }

    @Test
    fun `removing offers undo, and undo restores`() = runTest {
        val viewModel = loadedViewModel()
        viewModel.onSelectionToggled(1)

        viewModel.onRemoveSelected()
        assertEquals(setOf(1L), viewModel.uiState.value.removedIds)
        assertFalse(viewModel.uiState.value.isSelecting)

        viewModel.onUndoRemove(setOf(1))
        assertTrue(viewModel.uiState.value.removedIds.isEmpty())
        assertEquals(listOf("remove [1]", "restore [1]"), books.calls)
    }

    @Test
    fun `an expired or replaced undo purges the removal`() = runTest {
        val viewModel = loadedViewModel()
        viewModel.onSelectionToggled(1)
        viewModel.onRemoveSelected()
        viewModel.onSelectionToggled(2)
        viewModel.onRemoveSelected()

        viewModel.onUndoExpired(setOf(2))

        assertEquals(listOf("remove [1]", "purge [1]", "remove [2]", "purge [2]"), books.calls)
        assertTrue(viewModel.uiState.value.removedIds.isEmpty())
    }

    @Test
    fun `marks the selection as finished`() = runTest {
        val viewModel = loadedViewModel()
        viewModel.onSelectionToggled(2)

        viewModel.onMarkSelectedFinished()

        assertEquals(listOf("finished [2] true"), books.calls)
        assertFalse(viewModel.uiState.value.isSelecting)
    }

    @Test
    fun `passes picks to the importer and shows its progress`() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onFilesPicked(listOf("a", "b"))
        viewModel.onFolderPicked("tree")
        viewModel.onImportSummaryShown()
        imports.state.value = ImportState(progress = ImportProgress(1, 2))

        assertEquals(listOf("files [a, b]", "folder tree", "consume"), imports.calls)
        assertEquals(ImportProgress(1, 2), viewModel.uiState.value.importState.progress)
    }

    @Test
    fun `search filters narrow the results, and combine`() = runTest {
        val viewModel = loadedViewModel()
        val reading = testBook(id = 3, title = "Walden", lastOpenedAt = 10)
        val finished = testBook(id = 4, title = "Persuasion", isFinished = true)
        books.emit(listOf(dracula, reading, finished))

        viewModel.onSearchFilterToggled(BookStatus.READING)
        assertEquals(listOf(reading), viewModel.uiState.value.searchResults)

        viewModel.onSearchFilterToggled(BookStatus.FINISHED)
        assertEquals(setOf(reading, finished), viewModel.uiState.value.searchResults.toSet())

        viewModel.onQueryChanged("pers")
        assertEquals(listOf(finished), viewModel.uiState.value.searchResults)

        viewModel.onSearchFilterToggled(BookStatus.READING)
        viewModel.onSearchFilterToggled(BookStatus.FINISHED)
        assertEquals(emptySet<BookStatus>(), viewModel.uiState.value.searchFilters)
        // Filtering the search leaves the shelf as it was.
        assertEquals(3, viewModel.uiState.value.books.size)
    }

    @Test
    fun `hidden missing books cannot be filtered for`() = runTest {
        val viewModel = loadedViewModel()
        viewModel.onSearchFilterToggled(BookStatus.MISSING)

        preferences.emit(AppSettings(missingBooksBehavior = MissingBooksBehavior.REMOVE))

        assertFalse(BookStatus.MISSING in viewModel.uiState.value.availableFilters)
        assertEquals(emptySet<BookStatus>(), viewModel.uiState.value.searchFilters)
        assertEquals(2, viewModel.uiState.value.searchResults.size)
    }

    @Test
    fun `search filters are restored from saved state`() = runTest {
        loadedViewModel().onSearchFilterToggled(BookStatus.FINISHED)

        // As after the process was ended: a new model over the same saved state.
        val restored = loadedViewModel()

        assertEquals(setOf(BookStatus.FINISHED), restored.uiState.value.searchFilters)
    }

    @Test
    fun `library filters narrow the shelf, are saved, and keep the sort`() = runTest {
        val viewModel = loadedViewModel()
        val reading = testBook(id = 3, title = "Walden", lastOpenedAt = 10)
        val finished = testBook(id = 4, title = "Persuasion", isFinished = true)
        books.emit(listOf(dracula, reading, finished))
        viewModel.onSortSelected(BookSort.TITLE)

        viewModel.onFilterToggled(BookStatus.READING)
        viewModel.onFilterToggled(BookStatus.FINISHED)

        assertEquals(listOf(finished, reading), viewModel.uiState.value.books)
        assertEquals(setOf(BookStatus.READING, BookStatus.FINISHED), viewModel.uiState.value.libraryFilters)
        // The search still looks through every book.
        assertEquals(3, viewModel.uiState.value.searchResults.size)

        viewModel.onFiltersCleared()
        assertEquals(3, viewModel.uiState.value.books.size)
    }

    @Test
    fun `filters that leave nothing are told apart from an empty library`() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onFilterToggled(BookStatus.FINISHED)

        assertTrue(viewModel.uiState.value.isFilteredOut)
        assertFalse(viewModel.uiState.value.isEmpty)
    }

    @Test
    fun `a selected book hidden by a filter is no longer selected`() = runTest {
        val viewModel = loadedViewModel()
        viewModel.onSelectionToggled(dracula.id)
        books.emit(listOf(dracula.copy(isFinished = true), emma))

        viewModel.onFilterToggled(BookStatus.NOT_STARTED)

        assertEquals(emptySet<Long>(), viewModel.uiState.value.selectedIds)
    }

    @Test
    fun `a missing filter is ignored while missing books are hidden`() = runTest {
        val viewModel = loadedViewModel()
        books.emit(listOf(dracula.copy(isMissing = true), emma))
        viewModel.onFilterToggled(BookStatus.MISSING)

        preferences.emit(
            AppSettings(missingBooksBehavior = MissingBooksBehavior.REMOVE, libraryFilters = setOf(BookStatus.MISSING))
        )

        assertEquals(emptySet<BookStatus>(), viewModel.uiState.value.libraryFilters)
        assertEquals(listOf(emma), viewModel.uiState.value.books)
    }

    @Test
    fun `two quick filter taps both count`() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onFilterToggled(BookStatus.READING)
        viewModel.onFilterToggled(BookStatus.FINISHED)

        assertEquals(setOf(BookStatus.READING, BookStatus.FINISHED), viewModel.uiState.value.libraryFilters)
    }

    @Test
    fun `every layout can be chosen, and the choice is kept`() = runTest {
        val viewModel = loadedViewModel()

        LibraryLayout.entries.forEach { layout ->
            viewModel.onLayoutSelected(layout)
            assertEquals(layout, viewModel.uiState.value.layout)
        }
        assertTrue(LibraryLayout.COVERS.isGrid)
        assertFalse(LibraryLayout.DETAILS.isGrid)
    }
}
