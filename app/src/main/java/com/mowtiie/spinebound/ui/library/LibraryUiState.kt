package com.mowtiie.spinebound.ui.library

import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.ImportState
import com.mowtiie.spinebound.domain.model.LibraryLayout

data class LibraryUiState(
    val isLoading: Boolean = true,
    val books: List<Book> = emptyList(),
    val continueReading: List<Book> = emptyList(),
    val sort: BookSort = BookSort.RECENTLY_READ,
    val layout: LibraryLayout = LibraryLayout.GRID,
    val searchResults: List<Book> = emptyList(),
    // Statuses the search is narrowed to; none means all books.
    val searchFilters: Set<BookStatus> = emptySet(),
    val availableFilters: List<BookStatus> = BookStatus.entries,
    val selectedIds: Set<Long> = emptySet(),
    // Just removed and still undoable.
    val removedIds: Set<Long> = emptySet(),
    val importState: ImportState = ImportState()
) {
    val isEmpty: Boolean get() = !isLoading && books.isEmpty()
    val isSelecting: Boolean get() = selectedIds.isNotEmpty()
}
