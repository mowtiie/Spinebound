package com.mowtiie.spinebound.ui.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.core.DefaultDispatcher
import com.mowtiie.spinebound.core.STOP_TIMEOUT_MILLIS
import com.mowtiie.spinebound.data.repository.BookRepository
import com.mowtiie.spinebound.domain.model.Book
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

private const val DAYS_IN_WEEK = 7L
private const val KEY_QUERY = "query"

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    bookRepository: BookRepository,
    private val clock: Clock,
    @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher
) : ViewModel() {
    val uiState: StateFlow<HistoryUiState> = combine(
        bookRepository.observeBooks(),
        savedState.getStateFlow(KEY_QUERY, "")
    ) { books, query ->
        val read = books.filter { it.lastOpenedAt != null }
        HistoryUiState(
            isLoading = false,
            groups = read.groupedByPeriod(),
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

    // By title or author, ignoring case.
    private fun List<Book>.matching(query: String): List<Book> {
        val text = query.trim()
        if (text.isEmpty()) return this
        return filter {
            it.title.contains(text, ignoreCase = true) ||
                it.author?.contains(text, ignoreCase = true) == true
        }
    }

    // Books that were opened, newest first, in the day-based periods they were last read in.
    private fun List<Book>.groupedByPeriod(): List<HistoryGroup> {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(clock.now()).atZone(zone).toLocalDate()
        return sortedByDescending { it.lastOpenedAt }
            .groupBy { periodOf(Instant.ofEpochMilli(checkNotNull(it.lastOpenedAt)).atZone(zone).toLocalDate(), today) }
            .map { (period, books) -> HistoryGroup(period, books) }
    }

    private fun periodOf(day: LocalDate, today: LocalDate): HistoryPeriod = when {
        // A clock set back since the book was read counts as today.
        !day.isBefore(today) -> HistoryPeriod.Today

        day == today.minusDays(1) -> HistoryPeriod.Yesterday

        day.isAfter(today.minusDays(DAYS_IN_WEEK)) -> HistoryPeriod.ThisWeek

        else -> HistoryPeriod.Month(YearMonth.from(day))
    }
}
