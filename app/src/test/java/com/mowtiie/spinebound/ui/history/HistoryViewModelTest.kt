package com.mowtiie.spinebound.ui.history

import androidx.lifecycle.SavedStateHandle
import com.mowtiie.spinebound.MainDispatcherRule
import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.HistorySort
import com.mowtiie.spinebound.domain.model.SortDirection
import com.mowtiie.spinebound.fake.FakeAppPreferencesRepository
import com.mowtiie.spinebound.fake.FakeBookRepository
import com.mowtiie.spinebound.fake.testBook
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val books = FakeBookRepository()
    private val savedState = SavedStateHandle()
    private val preferences = FakeAppPreferencesRepository()
    private val zone = ZoneId.systemDefault()

    // Early in the afternoon of a Wednesday.
    private val now = LocalDateTime.of(2026, 12, 9, 14, 0)

    private val clock = object : Clock() {
        override fun now(): Long = now.atZone(zone).toInstant().toEpochMilli()
    }

    private fun readAt(id: Long, time: LocalDateTime?) =
        testBook(id = id, lastOpenedAt = time?.atZone(zone)?.toInstant()?.toEpochMilli())

    private suspend fun TestScope.loadedViewModel(vararg all: Book): HistoryViewModel {
        val viewModel = HistoryViewModel(savedState, books, preferences, clock, Dispatchers.Unconfined)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        preferences.emit(AppSettings())
        books.emit(all.toList())
        return viewModel
    }

    @Test
    fun `groups by day and leaves out books never opened`() = runTest {
        val today = readAt(1, now.minusHours(1))
        // Just after midnight is still today; the evening before is yesterday.
        val earlyToday = readAt(2, LocalDate.of(2026, 12, 9).atTime(0, 5))
        val yesterday = readAt(3, LocalDate.of(2026, 12, 8).atTime(23, 55))
        val thisWeek = readAt(4, now.minusDays(5))
        val november = readAt(5, LocalDateTime.of(2026, 11, 20, 10, 0))
        val never = readAt(6, null)

        val groups = loadedViewModel(never, november, thisWeek, yesterday, earlyToday, today).uiState.value.groups

        assertEquals(
            listOf(
                HistoryPeriod.Today,
                HistoryPeriod.Yesterday,
                HistoryPeriod.ThisWeek,
                HistoryPeriod.Month(YearMonth.of(2026, 11))
            ),
            groups.map { it.period }
        )
        assertEquals(
            listOf(listOf(1L, 2L), listOf(3L), listOf(4L), listOf(5L)),
            groups.map { g ->
                g.books.map { it.id }
            }
        )
    }

    @Test
    fun `a week ago is no longer this week, and missing books are kept`() = runTest {
        val weekAgo = readAt(1, now.minusDays(7))
        val missing = readAt(2, now.minusHours(2)).copy(isMissing = true)

        val groups = loadedViewModel(weekAgo, missing).uiState.value.groups

        assertEquals(HistoryPeriod.Today, groups[0].period)
        assertEquals(listOf(2L), groups[0].books.map { it.id })
        assertEquals(HistoryPeriod.Month(YearMonth.of(2026, 12)), groups[1].period)
    }

    @Test
    fun `a search finds the books whose title or author says it, the latest read first, and leaves the list`() =
        runTest {
            val emma = readAt(1, now.minusDays(1)).copy(title = "Emma", author = "Jane Austen")
            val dracula = readAt(2, now.minusHours(1)).copy(title = "Dracula", author = "Bram Stoker")
            val persuasion = readAt(3, now.minusHours(2)).copy(title = "Persuasion", author = "Jane Austen")
            val viewModel = loadedViewModel(emma, dracula, persuasion)

            // Nothing is looked for until something is typed.
            assertTrue(viewModel.uiState.value.searchResults.isEmpty())

            viewModel.onQueryChanged("austen")
            assertEquals(listOf(3L, 1L), viewModel.uiState.value.searchResults.map { it.id })

            viewModel.onQueryChanged("DRAC")
            assertEquals(listOf(2L), viewModel.uiState.value.searchResults.map { it.id })

            viewModel.onQueryChanged("nothing")
            assertTrue(viewModel.uiState.value.searchResults.isEmpty())
            // The list keeps every book, searched or not, and nothing found is not the same as nothing read.
            assertEquals(3, viewModel.uiState.value.groups.sumOf { it.books.size })
            assertTrue(viewModel.uiState.value.hasHistory)
            assertTrue(!viewModel.uiState.value.isEmpty)
        }

    @Test
    fun `the search is restored from saved state`() = runTest {
        loadedViewModel(readAt(1, now.minusHours(1))).onQueryChanged("middle")

        assertEquals("middle", loadedViewModel(readAt(1, now.minusHours(1))).uiState.value.query)
    }

    @Test
    fun `is empty when nothing was read`() = runTest {
        assertTrue(loadedViewModel(readAt(1, null)).uiState.value.isEmpty)
    }

    private val emma = readAt(1, now.minusDays(1)).copy(title = "Emma", author = "Jane Austen", progression = 0.9f)
    private val dracula = readAt(
        2,
        now.minusHours(1)
    ).copy(title = "Dracula", author = "Bram Stoker", progression = 0.2f)
    private val anonymous = readAt(3, now.minusDays(30)).copy(title = "Beowulf", author = null, progression = 0.5f)

    private fun HistoryUiState.titles() = entries.map { it.book.title }

    @Test
    fun `the last read goes in periods, newest first, and oldest first turns the whole list round`() = runTest {
        val viewModel = loadedViewModel(emma, dracula, anonymous)
        assertEquals(HistorySort.LAST_READ, viewModel.uiState.value.sort)
        assertEquals(SortDirection.DESCENDING, viewModel.uiState.value.sortDirection)
        assertEquals(
            listOf("Dracula", "Emma", "Beowulf"),
            viewModel.uiState.value.groups.flatMap { g ->
                g.books.map { it.title }
            }
        )
        assertTrue(viewModel.uiState.value.entries.isEmpty())

        viewModel.onSortDirectionSelected(SortDirection.ASCENDING)

        val groups = viewModel.uiState.value.groups
        // The oldest period first, and the oldest book first.
        assertEquals(listOf("Beowulf", "Emma", "Dracula"), groups.flatMap { g -> g.books.map { it.title } })
        assertEquals(HistoryPeriod.Month(YearMonth.of(2026, 11)), groups.first().period)
        assertEquals(HistoryPeriod.Today, groups.last().period)
    }

    @Test
    fun `every other sort is one list with no periods, each book with the period it was read in`() = runTest {
        val viewModel = loadedViewModel(emma, dracula, anonymous)

        viewModel.onSortSelected(HistorySort.TITLE)

        val state = viewModel.uiState.value
        assertTrue(state.groups.isEmpty())
        assertEquals(listOf("Beowulf", "Dracula", "Emma"), state.titles())
        assertEquals(
            listOf(HistoryPeriod.Month(YearMonth.of(2026, 11)), HistoryPeriod.Today, HistoryPeriod.Yesterday),
            state.entries.map { it.period }
        )
    }

    @Test
    fun `title, author and progress sort both ways, with no author always last`() = runTest {
        val viewModel = loadedViewModel(emma, dracula, anonymous)

        viewModel.onSortSelected(HistorySort.TITLE)
        viewModel.onSortDirectionSelected(SortDirection.DESCENDING)
        assertEquals(listOf("Emma", "Dracula", "Beowulf"), viewModel.uiState.value.titles())

        viewModel.onSortSelected(HistorySort.AUTHOR)
        assertEquals(listOf("Dracula", "Emma", "Beowulf"), viewModel.uiState.value.titles())
        viewModel.onSortDirectionSelected(SortDirection.DESCENDING)
        assertEquals(listOf("Emma", "Dracula", "Beowulf"), viewModel.uiState.value.titles())

        // The most read first, and the least read first.
        viewModel.onSortSelected(HistorySort.PROGRESS)
        assertEquals(SortDirection.DESCENDING, viewModel.uiState.value.sortDirection)
        assertEquals(listOf("Emma", "Beowulf", "Dracula"), viewModel.uiState.value.titles())
        viewModel.onSortDirectionSelected(SortDirection.ASCENDING)
        assertEquals(listOf("Dracula", "Beowulf", "Emma"), viewModel.uiState.value.titles())
    }

    @Test
    fun `another field goes back to its usual direction, and the one chosen again changes nothing`() = runTest {
        val viewModel = loadedViewModel(emma, dracula)
        viewModel.onSortSelected(HistorySort.TITLE)
        assertEquals(SortDirection.ASCENDING, viewModel.uiState.value.sortDirection)
        viewModel.onSortDirectionSelected(SortDirection.DESCENDING)

        viewModel.onSortSelected(HistorySort.TITLE)
        assertEquals(SortDirection.DESCENDING, viewModel.uiState.value.sortDirection)

        viewModel.onSortSelected(HistorySort.LAST_READ)
        assertEquals(SortDirection.DESCENDING, viewModel.uiState.value.sortDirection)
        viewModel.onSortSelected(HistorySort.AUTHOR)
        assertEquals(SortDirection.ASCENDING, viewModel.uiState.value.sortDirection)
    }

    @Test
    fun `the search keeps its own order, whatever the sort`() = runTest {
        val persuasion = readAt(4, now.minusHours(2)).copy(title = "Persuasion", author = "Jane Austen")
        val viewModel = loadedViewModel(emma, persuasion, dracula)
        viewModel.onSortSelected(HistorySort.TITLE)

        viewModel.onQueryChanged("austen")

        // The latest read first, though the list is by title.
        assertEquals(listOf("Persuasion", "Emma"), viewModel.uiState.value.searchResults.map { it.title })
    }
}
