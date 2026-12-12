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
    // The books that match the search, in their periods.
    val groups: List<HistoryGroup> = emptyList(),
    // Whether any book was ever read, however it is searched.
    val hasHistory: Boolean = false,
    val query: String = ""
) {
    val isEmpty: Boolean get() = !isLoading && !hasHistory
}
