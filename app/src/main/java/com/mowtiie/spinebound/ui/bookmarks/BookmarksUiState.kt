package com.mowtiie.spinebound.ui.bookmarks

import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.Bookmark

// One book and its bookmarks, in reading order.
data class BookBookmarks(val book: Book, val bookmarks: List<Bookmark>)

data class BookmarksUiState(
    val isLoading: Boolean = true,
    // The books with the newest bookmark first.
    val groups: List<BookBookmarks> = emptyList(),
    // Just deleted and still undoable.
    val removed: List<Bookmark> = emptyList()
) {
    val isEmpty: Boolean get() = !isLoading && groups.isEmpty()
}
