package com.mowtiie.spinebound.ui.history

import com.mowtiie.spinebound.domain.model.Book
import java.time.YearMonth

// How long ago a group of books was last read.
sealed interface HistoryPeriod {
    data object Today : HistoryPeriod

    data object Yesterday : HistoryPeriod

    data object ThisWeek : HistoryPeriod

    // Anything older, by the month it was read in.
    data class Month(val month: YearMonth) : HistoryPeriod
}

data class HistoryGroup(val period: HistoryPeriod, val books: List<Book>)

data class HistoryUiState(
    val isLoading: Boolean = true,
    // Every book that was read, in its period.
    val groups: List<HistoryGroup> = emptyList(),
    val hasHistory: Boolean = false,
    val query: String = "",
    // The books that were read and match the query, the latest first; none until something is typed.
    val searchResults: List<Book> = emptyList()
) {
    val isEmpty: Boolean get() = !isLoading && !hasHistory
}
