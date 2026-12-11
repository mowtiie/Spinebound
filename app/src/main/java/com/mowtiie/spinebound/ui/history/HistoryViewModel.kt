package com.mowtiie.spinebound.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.core.STOP_TIMEOUT_MILLIS
import com.mowtiie.spinebound.data.repository.BookRepository
import com.mowtiie.spinebound.domain.model.Book
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private const val DAYS_IN_WEEK = 7L

@HiltViewModel
class HistoryViewModel @Inject constructor(bookRepository: BookRepository, private val clock: Clock) : ViewModel() {
    val uiState: StateFlow<HistoryUiState> = bookRepository.observeBooks().map { books ->
        HistoryUiState(isLoading = false, groups = books.groupedByPeriod())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), HistoryUiState())

    // Books that were opened, newest first, in the day-based periods they were last read in.
    private fun List<Book>.groupedByPeriod(): List<HistoryGroup> {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(clock.now()).atZone(zone).toLocalDate()
        return filter { it.lastOpenedAt != null }
            .sortedByDescending { it.lastOpenedAt }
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
