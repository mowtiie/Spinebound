package com.mowtiie.spinebound.ui.history

import androidx.lifecycle.SavedStateHandle
import com.mowtiie.spinebound.MainDispatcherRule
import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.domain.model.Book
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
    private val zone = ZoneId.systemDefault()

    // Early in the afternoon of a Wednesday.
    private val now = LocalDateTime.of(2026, 12, 9, 14, 0)

    private val clock = object : Clock() {
        override fun now(): Long = now.atZone(zone).toInstant().toEpochMilli()
    }

    private fun readAt(id: Long, time: LocalDateTime?) =
        testBook(id = id, lastOpenedAt = time?.atZone(zone)?.toInstant()?.toEpochMilli())

    private suspend fun TestScope.loadedViewModel(vararg all: Book): HistoryViewModel {
        val viewModel = HistoryViewModel(savedState, books, clock, Dispatchers.Unconfined)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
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
}
