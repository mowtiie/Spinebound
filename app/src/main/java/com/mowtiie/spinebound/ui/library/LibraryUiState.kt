package com.mowtiie.spinebound.ui.library

import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.GroupField
import com.mowtiie.spinebound.domain.model.GroupLevel
import com.mowtiie.spinebound.domain.model.ImportState
import com.mowtiie.spinebound.domain.model.LibraryLayout
import com.mowtiie.spinebound.domain.model.ProgressStyle
import com.mowtiie.spinebound.domain.model.ReadingSnapshot
import com.mowtiie.spinebound.domain.model.SortDirection

data class LibraryUiState(
    val isLoading: Boolean = true,
    // What the shelf shows: the library after its filters.
    val books: List<Book> = emptyList(),
    // The same books as entries, under headings when the library is grouped.
    val shelf: List<ShelfEntry> = shelfOf(books, null),
    // Null when the books are not grouped.
    val groupLevel: GroupLevel? = null,
    // Every value the library has for each field, for choosing one.
    val groupValues: Map<GroupField, List<String>> = emptyMap(),
    val isLibraryEmpty: Boolean = false,
    // Statuses the shelf is narrowed to; none means all books.
    val libraryFilters: Set<BookStatus> = emptySet(),
    val libraryFavoritesOnly: Boolean = false,
    val sort: BookSort = BookSort.RECENTLY_READ,
    val sortDirection: SortDirection = BookSort.RECENTLY_READ.defaultDirection,
    val layout: LibraryLayout = LibraryLayout.GRID,
    val progressStyle: ProgressStyle = ProgressStyle.BAR,
    val progressOnlyReading: Boolean = false,
    val searchResults: List<Book> = emptyList(),
    // Where the search looks; none means the title and the author.
    val availableFilters: List<BookStatus> = BookStatus.entries,
    val selectedIds: Set<Long> = emptySet(),
    // Just removed and still undoable.
    val removedIds: Set<Long> = emptySet(),
    // Just reset to not started, and still undoable.
    val resetStates: List<ReadingSnapshot> = emptyList(),
    val importState: ImportState = ImportState(),
    val isRefreshing: Boolean = false,
    val isUpToDate: Boolean = false,
    // The books being read, latest first; empty unless the shelf is whole and the reader has asked for them.
    val continueReading: List<Book> = emptyList()
) {
    val isEmpty: Boolean get() = !isLoading && isLibraryEmpty

    // There are books, but the filters leave none of them.
    val isFilteredOut: Boolean get() = !isLoading && !isLibraryEmpty && books.isEmpty()
    val isSelecting: Boolean get() = selectedIds.isNotEmpty()

    val isAnyFilterOn: Boolean
        get() = libraryFilters.isNotEmpty() || libraryFavoritesOnly || groupLevel?.value != null

    // Every selected book is a favorite already, so the action takes the heart away.
    val isSelectionFavorite: Boolean
        get() = selectedIds.isNotEmpty() && books.filter { it.id in selectedIds }.all { it.isFavorite }

    // Every book on the shelf is selected.
    val isAllSelected: Boolean get() = books.isNotEmpty() && selectedIds.size == books.size
}
