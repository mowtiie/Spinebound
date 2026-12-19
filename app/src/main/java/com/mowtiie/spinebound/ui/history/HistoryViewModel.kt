package com.mowtiie.spinebound.ui.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.core.DefaultDispatcher
import com.mowtiie.spinebound.core.STOP_TIMEOUT_MILLIS
import com.mowtiie.spinebound.data.preferences.AppPreferencesRepository
import com.mowtiie.spinebound.data.repository.BookRepository
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.HistorySort
import com.mowtiie.spinebound.domain.model.SortDirection
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val DAYS_IN_WEEK = 7L
private const val KEY_QUERY = "query"

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    bookRepository: BookRepository,
    private val appPreferencesRepository: AppPreferencesRepository,
    private val clock: Clock,
    @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher
) : ViewModel() {
    val uiState: StateFlow<HistoryUiState> = combine(
        bookRepository.observeBooks(),
        savedState.getStateFlow(KEY_QUERY, ""),
        appPreferencesRepository.settings
    ) { books, query, settings ->
        val read = books.filter { it.lastOpenedAt != null }
        val sort = settings.historySort
        val direction = settings.historySortDirection
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(clock.now()).atZone(zone).toLocalDate()
        val sorted = read.sortedFor(sort, direction)
        HistoryUiState(
            isLoading = false,
            sort = sort,
            sortDirection = direction,
            groups = if (sort == HistorySort.LAST_READ) sorted.groupedByPeriod(zone, today) else emptyList(),
            entries = if (sort == HistorySort.LAST_READ) {
                emptyList()
            } else {
                sorted.map { HistoryEntry(it, it.periodOf(zone, today)) }
            },
            hasHistory = read.isNotEmpty(),
            query = query,
            searchResults = if (query.isBlank()) {
                emptyList()
            } else {
                read.matching(query).sortedByDescending {
                    it.lastOpenedAt
                }
            }
        )
    }.flowOn(dispatcher).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), HistoryUiState())

    fun onQueryChanged(query: String) {
        savedState[KEY_QUERY] = query
    }

    fun onSortSelected(sort: HistorySort) {
        viewModelScope.launch { appPreferencesRepository.setHistorySort(sort) }
    }

    fun onSortDirectionSelected(direction: SortDirection) {
        viewModelScope.launch { appPreferencesRepository.setHistorySortDirection(direction) }
    }

    // By title or author, ignoring case.
    private fun List<Book>.matching(query: String): List<Book> {
        val text = query.trim()
        if (text.isEmpty()) return this
        return filter {
            it.title.contains(text, ignoreCase = true) ||
                it.author?.contains(text, ignoreCase = true) == true
        }
    }

    // Books that were opened, already in the order of their last reading, in the day-based periods they were read in.
    private fun List<Book>.groupedByPeriod(zone: ZoneId, today: LocalDate): List<HistoryGroup> =
        groupBy { it.periodOf(zone, today) }.map { (period, books) -> HistoryGroup(period, books) }

    private fun Book.periodOf(zone: ZoneId, today: LocalDate): HistoryPeriod =
        periodOf(Instant.ofEpochMilli(checkNotNull(lastOpenedAt)).atZone(zone).toLocalDate(), today)

    private fun periodOf(day: LocalDate, today: LocalDate): HistoryPeriod = when {
        // A clock set back since the book was read counts as today.
        !day.isBefore(today) -> HistoryPeriod.Today

        day == today.minusDays(1) -> HistoryPeriod.Yesterday

        day.isAfter(today.minusDays(DAYS_IN_WEEK)) -> HistoryPeriod.ThisWeek

        else -> HistoryPeriod.Month(YearMonth.from(day))
    }
}
