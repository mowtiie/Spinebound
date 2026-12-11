package com.mowtiie.spinebound.ui.library

import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.ImportState
import com.mowtiie.spinebound.domain.model.LibraryLayout
import com.mowtiie.spinebound.domain.model.SearchField

data class LibraryUiState(
    val isLoading: Boolean = true,
    // What the shelf shows: the library after its filters.
    val books: List<Book> = emptyList(),
    val isLibraryEmpty: Boolean = false,
    // Statuses the shelf is narrowed to; none means all books.
    val libraryFilters: Set<BookStatus> = emptySet(),
    val sort: BookSort = BookSort.RECENTLY_READ,
    val layout: LibraryLayout = LibraryLayout.GRID,
    val searchResults: List<Book> = emptyList(),
    // Where the search looks; none means the title and the author.
    val searchFields: Set<SearchField> = emptySet(),
    val availableFilters: List<BookStatus> = BookStatus.entries,
    val selectedIds: Set<Long> = emptySet(),
    // Just removed and still undoable.
    val removedIds: Set<Long> = emptySet(),
    val importState: ImportState = ImportState()
) {
    val isEmpty: Boolean get() = !isLoading && isLibraryEmpty

    // There are books, but the filters leave none of them.
    val isFilteredOut: Boolean get() = !isLoading && !isLibraryEmpty && books.isEmpty()
    val isSelecting: Boolean get() = selectedIds.isNotEmpty()
}
