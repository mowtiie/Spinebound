package com.mowtiie.spinebound.ui.library

import com.mowtiie.spinebound.MainDispatcherRule
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.GroupField
import com.mowtiie.spinebound.domain.model.GroupLevel
import com.mowtiie.spinebound.domain.model.ImportProgress
import com.mowtiie.spinebound.domain.model.ImportState
import com.mowtiie.spinebound.domain.model.ImportSummary
import com.mowtiie.spinebound.domain.model.LibraryLayout
import com.mowtiie.spinebound.domain.model.MissingBooksBehavior
import com.mowtiie.spinebound.domain.model.ProgressStyle
import com.mowtiie.spinebound.domain.model.ReadingSnapshot
import com.mowtiie.spinebound.domain.model.SortDirection
import com.mowtiie.spinebound.fake.FakeAppPreferencesRepository
import com.mowtiie.spinebound.fake.FakeBookRepository
import com.mowtiie.spinebound.fake.FakeImportRepository
import com.mowtiie.spinebound.fake.testBook
import kotlinx.coroutines.Dispatchers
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

    private val books = FakeBookRepository()
    private val imports = FakeImportRepository()
    private val preferences = FakeAppPreferencesRepository()

    private val dracula = testBook(id = 1, title = "Dracula", author = "Bram Stoker")
    private val emma = testBook(id = 2, title = "Emma", author = "Jane Austen")

    private suspend fun TestScope.loadedViewModel(): LibraryViewModel {
        val viewModel = LibraryViewModel(books, imports, preferences, Dispatchers.Unconfined)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        preferences.emit(AppSettings())
        books.emit(listOf(dracula, emma))
        return viewModel
    }

    private fun readingBook(id: Long, openedAt: Long, isFinished: Boolean = false, isMissing: Boolean = false) =
        testBook(id = id, title = "Book $id", lastOpenedAt = openedAt, isFinished = isFinished)
            .copy(isMissing = isMissing)

    @Test
    fun `progress is a bar until another style is chosen`() = runTest {
        val viewModel = loadedViewModel()
        assertEquals(ProgressStyle.BAR, viewModel.uiState.value.progressStyle)

        viewModel.onProgressStyleSelected(ProgressStyle.PERCENTAGE)
        viewModel.onProgressOnlyReadingChanged(true)

        assertEquals(ProgressStyle.PERCENTAGE, viewModel.uiState.value.progressStyle)
        assertTrue(viewModel.uiState.value.progressOnlyReading)
    }

    @Test
    fun `the continue reading shelf is empty until it is switched on`() = runTest {
        val viewModel = loadedViewModel()
        books.emit(listOf(readingBook(1, 10)))

        assertTrue(viewModel.uiState.value.continueReading.isEmpty())

        preferences.emit(AppSettings(continueReadingCarousel = true))

        assertEquals(listOf(1L), viewModel.uiState.value.continueReading.map { it.id })
    }

    @Test
    fun `the continue reading shelf has the books being read, latest first, up to the limit`() = runTest {
        val viewModel = loadedViewModel()
        preferences.emit(AppSettings(continueReadingCarousel = true))
        val reading = (1L..(CONTINUE_READING_LIMIT + 2)).map { readingBook(it, openedAt = it * 10) }
        books.emit(
            reading + listOf(
                readingBook(100, 1000, isFinished = true),
                readingBook(101, 1001, isMissing = true),
                testBook(id = 102, title = "Unopened")
            )
        )

        val shelf = viewModel.uiState.value.continueReading

        assertEquals(CONTINUE_READING_LIMIT, shelf.size)
        assertEquals(((CONTINUE_READING_LIMIT + 2L) downTo 3L).toList(), shelf.map { it.id })
        assertTrue(shelf.none { it.id >= 100 })
    }

    @Test
    fun `the continue reading shelf steps aside for a filter, grouping, a search or a selection`() = runTest {
        val viewModel = loadedViewModel()
        preferences.emit(AppSettings(continueReadingCarousel = true))
        books.emit(listOf(readingBook(1, 10), readingBook(2, 20)))
        assertEquals(2, viewModel.uiState.value.continueReading.size)

        preferences.emit(AppSettings(continueReadingCarousel = true, libraryFavoritesOnly = true))
        assertTrue(viewModel.uiState.value.continueReading.isEmpty())

        preferences.emit(AppSettings(continueReadingCarousel = true, libraryFilters = setOf(BookStatus.READING)))
        assertTrue(viewModel.uiState.value.continueReading.isEmpty())

        preferences.emit(AppSettings(continueReadingCarousel = true, libraryGroup = GroupLevel(GroupField.AUTHOR)))
        assertTrue(viewModel.uiState.value.continueReading.isEmpty())

        preferences.emit(AppSettings(continueReadingCarousel = true))
        viewModel.onQueryChanged("book")
        assertTrue(viewModel.uiState.value.continueReading.isEmpty())

        viewModel.onQueryChanged("")
        assertEquals(2, viewModel.uiState.value.continueReading.size)

        viewModel.onSelectionToggled(1)
        assertTrue(viewModel.uiState.value.continueReading.isEmpty())
    }

    @Test
    fun `pulling down scans the folders and says when nothing was found`() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onRefresh()

        assertTrue(viewModel.uiState.value.isRefreshing)
        assertFalse(viewModel.uiState.value.isUpToDate)

        imports.scan.complete(Unit)

        assertFalse(viewModel.uiState.value.isRefreshing)
        assertTrue(viewModel.uiState.value.isUpToDate)

        viewModel.onUpToDateShown()

        assertFalse(viewModel.uiState.value.isUpToDate)
    }

    @Test
    fun `a scan that found books leaves them to the import summary`() = runTest {
        val viewModel = loadedViewModel()
        viewModel.onRefresh()

        imports.state.value = ImportState(summary = ImportSummary(added = 2))
        imports.scan.complete(Unit)

        assertFalse(viewModel.uiState.value.isRefreshing)
        assertFalse(viewModel.uiState.value.isUpToDate)
        assertEquals(2, viewModel.uiState.value.importState.summary?.added)
    }

    @Test
    fun `is loading, not empty, before the books arrive`() = runTest {
        val state = LibraryViewModel(books, imports, preferences, Dispatchers.Unconfined).uiState.value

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
    fun `the direction turns the shelf round, and is back to the usual one with another field`() = runTest {
        val viewModel = loadedViewModel()
        viewModel.onSortSelected(BookSort.TITLE)
        assertEquals(SortDirection.ASCENDING, viewModel.uiState.value.sortDirection)
        assertEquals(listOf(dracula, emma), viewModel.uiState.value.books)

        viewModel.onSortDirectionSelected(SortDirection.DESCENDING)

        assertEquals(SortDirection.DESCENDING, viewModel.uiState.value.sortDirection)
        assertEquals(listOf(emma, dracula), viewModel.uiState.value.books)

        viewModel.onSortSelected(BookSort.DATE_ADDED)
        assertEquals(SortDirection.DESCENDING, viewModel.uiState.value.sortDirection)
        viewModel.onSortSelected(BookSort.AUTHOR)
        assertEquals(SortDirection.ASCENDING, viewModel.uiState.value.sortDirection)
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
    fun `select all takes every book the shelf shows, not the hidden ones`() = runTest {
        val viewModel = loadedViewModel()
        val reading = testBook(id = 3, title = "Walden", lastOpenedAt = 10)
        books.emit(listOf(dracula, emma, reading))
        viewModel.onFilterToggled(BookStatus.READING)

        viewModel.onSelectAll()

        assertEquals(setOf(3L), viewModel.uiState.value.selectedIds)
        assertTrue(viewModel.uiState.value.isAllSelected)
    }

    @Test
    fun `favorite makes all selected books favorites, and takes it away once they all are`() = runTest {
        val viewModel = loadedViewModel()
        books.emit(listOf(dracula, emma.copy(isFavorite = true)))
        viewModel.onSelectAll()

        viewModel.onFavoriteSelectedToggled()
        books.emit(listOf(dracula.copy(isFavorite = true), emma.copy(isFavorite = true)))
        assertTrue(viewModel.uiState.value.isSelectionFavorite)
        viewModel.onFavoriteSelectedToggled()

        assertEquals(listOf("favorite [2, 1] true", "favorite [2, 1] false"), books.calls)
        assertTrue(viewModel.uiState.value.isSelecting)
    }

    @Test
    fun `rating applies to the selection, and null clears it`() = runTest {
        val viewModel = loadedViewModel()
        viewModel.onSelectionToggled(1)

        viewModel.onRateSelected(4)
        viewModel.onRateSelected(null)

        assertEquals(listOf("rating [1] 4", "rating [1] null"), books.calls)
    }

    @Test
    fun `a status is set on the selection, and only not started can be undone`() = runTest {
        val viewModel = loadedViewModel()
        books.snapshots = listOf(ReadingSnapshot(2, false, 5, 0.4f, null))
        viewModel.onSelectionToggled(2)

        viewModel.onStatusSelected(StatusChoice.FINISHED)
        assertTrue(viewModel.uiState.value.resetStates.isEmpty())

        viewModel.onStatusSelected(StatusChoice.NOT_STARTED)
        val states = viewModel.uiState.value.resetStates
        assertEquals(1, states.size)

        viewModel.onUndoReset(states)

        assertEquals(
            listOf("status [2] FINISHED", "status [2] NOT_STARTED", "restore states [2]"),
            books.calls
        )
        assertTrue(viewModel.uiState.value.resetStates.isEmpty())
        // The selection is kept, so another action can follow.
        assertTrue(viewModel.uiState.value.isSelecting)
    }

    @Test
    fun `auto status is worked out by the repository and offers no undo`() = runTest {
        val viewModel = loadedViewModel()
        viewModel.onSelectionToggled(2)

        viewModel.onStatusSelected(StatusChoice.AUTO)

        assertEquals(listOf("status auto [2]"), books.calls)
        assertTrue(viewModel.uiState.value.resetStates.isEmpty())
    }

    @Test
    fun `the favorites filter narrows the shelf, clears with the others, and rating sorts`() = runTest {
        val viewModel = loadedViewModel()
        val loved = testBook(id = 3, title = "Walden", isFavorite = true, rating = 5)
        val liked = testBook(id = 4, title = "Persuasion", rating = 3)
        books.emit(listOf(dracula, loved, liked))

        viewModel.onFavoritesFilterToggled()
        assertEquals(listOf(loved), viewModel.uiState.value.books)
        assertTrue(viewModel.uiState.value.isAnyFilterOn)

        viewModel.onFiltersCleared()
        viewModel.onSortSelected(BookSort.RATING)

        assertEquals(listOf(loved, liked, dracula), viewModel.uiState.value.books)
        assertFalse(viewModel.uiState.value.isAnyFilterOn)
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
    fun `nothing is searched until there is a query`() = runTest {
        val viewModel = loadedViewModel()

        assertTrue(viewModel.uiState.value.searchResults.isEmpty())
        viewModel.onQueryChanged("   ")
        assertTrue(viewModel.uiState.value.searchResults.isEmpty())
    }

    @Test
    fun `search looks in the title and author, and leaves the shelf as it was`() = runTest {
        val viewModel = loadedViewModel()
        val walden = testBook(id = 3, title = "Walden", publisher = "Ticknor", language = "en")
        books.emit(listOf(dracula, emma, walden))

        viewModel.onQueryChanged("austen")
        assertEquals(listOf(emma), viewModel.uiState.value.searchResults)
        viewModel.onQueryChanged("walden")
        assertEquals(listOf(walden), viewModel.uiState.value.searchResults)

        // Not in the publisher or the language.
        viewModel.onQueryChanged("ticknor")
        assertTrue(viewModel.uiState.value.searchResults.isEmpty())
        assertEquals(3, viewModel.uiState.value.books.size)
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
        viewModel.onQueryChanged("e")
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

    @Test
    fun `grouping puts headings in the shelf, and a pinned value narrows the books`() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onGroupFieldSelected(GroupField.AUTHOR)
        assertEquals(listOf("Bram Stoker", "Jane Austen"), viewModel.uiState.value.shelf.headerNames())
        assertEquals(listOf(emma, dracula), viewModel.uiState.value.books)
        assertEquals(listOf("Bram Stoker", "Jane Austen"), viewModel.uiState.value.groupValues[GroupField.AUTHOR])
        assertFalse(viewModel.uiState.value.isAnyFilterOn)

        viewModel.onGroupValueSelected("Jane Austen")
        assertEquals(listOf(emma), viewModel.uiState.value.books)
        assertTrue(viewModel.uiState.value.shelf.none { it is ShelfEntry.Header })
        assertTrue(viewModel.uiState.value.isAnyFilterOn)
    }

    @Test
    fun `a field can be changed, which starts at all its values, and cleared`() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onGroupFieldSelected(GroupField.AUTHOR)
        viewModel.onGroupValueSelected("Jane Austen")
        assertEquals(GroupLevel(GroupField.AUTHOR, "Jane Austen"), viewModel.uiState.value.groupLevel)

        viewModel.onGroupFieldSelected(GroupField.PUBLISHER)
        assertEquals(GroupLevel(GroupField.PUBLISHER), viewModel.uiState.value.groupLevel)

        viewModel.onGroupFieldSelected(null)
        assertEquals(null, viewModel.uiState.value.groupLevel)
    }

    @Test
    fun `a value cannot be chosen without a field`() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onGroupValueSelected("Jane Austen")

        assertEquals(null, viewModel.uiState.value.groupLevel)
    }

    @Test
    fun `clearing filters drops the chosen value but keeps the grouping`() = runTest {
        val viewModel = loadedViewModel()
        viewModel.onGroupFieldSelected(GroupField.AUTHOR)
        viewModel.onGroupValueSelected("Bram Stoker")

        viewModel.onFiltersCleared()

        assertEquals(GroupLevel(GroupField.AUTHOR), viewModel.uiState.value.groupLevel)
        assertEquals(listOf(emma, dracula), viewModel.uiState.value.books)
    }

    @Test
    fun `a book in two groups is selected once, and select all counts it once`() = runTest {
        val together = testBook(id = 3, title = "Good Omens", author = "Neil Gaiman, Terry Pratchett")
        val viewModel = loadedViewModel()
        books.emit(listOf(together))
        viewModel.onGroupFieldSelected(GroupField.AUTHOR)

        viewModel.onSelectAll()

        assertEquals(setOf(3L), viewModel.uiState.value.selectedIds)
        assertEquals(2, viewModel.uiState.value.shelf.filterIsInstance<ShelfEntry.Item>().size)
    }

    private fun List<ShelfEntry>.headerNames() = filterIsInstance<ShelfEntry.Header>().map { it.name }
}
