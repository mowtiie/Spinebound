package com.mowtiie.spinebound.ui.history

import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.HistorySort
import com.mowtiie.spinebound.domain.model.SortDirection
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

// A book in a list with no periods, with the one it was read in, for the way its time is shown.
data class HistoryEntry(val book: Book, val period: HistoryPeriod)

data class HistoryUiState(
    val isLoading: Boolean = true,
    val sort: HistorySort = HistorySort.LAST_READ,
    val sortDirection: SortDirection = HistorySort.LAST_READ.defaultDirection,
    // Every book that was read, in its period; only when sorted by the last read.
    val groups: List<HistoryGroup> = emptyList(),
    // Every book that was read, in the order chosen; for the other sorts.
    val entries: List<HistoryEntry> = emptyList(),
    val hasHistory: Boolean = false,
    val query: String = "",
    // The books that were read and match the query, the latest first; none until something is typed.
    val searchResults: List<Book> = emptyList()
) {
    val isEmpty: Boolean get() = !isLoading && !hasHistory

    val bookCount: Int get() = if (entries.isNotEmpty()) entries.size else groups.sumOf { it.books.size }
}
