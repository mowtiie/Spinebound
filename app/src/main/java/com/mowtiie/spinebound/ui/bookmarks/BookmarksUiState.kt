package com.mowtiie.spinebound.ui.bookmarks

import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.Bookmark

// How the books are ordered on the list.
enum class BookmarkBookSort { RECENT, TITLE, AUTHOR, MOST }

// How the bookmarks of one book are ordered.
enum class BookmarkSort { READING_ORDER, NEWEST, OLDEST }

// A book and its bookmarks, narrowed by the search. total counts them all, whatever the search.
data class BookBookmarks(
    val book: Book,
    val bookmarks: List<Bookmark>,
    val total: Int = bookmarks.size,
    // When its latest bookmark was made.
    val newestAt: Long = bookmarks.maxOfOrNull { it.createdAt } ?: 0
)

data class BookmarksUiState(
    val isLoading: Boolean = true,
    // The books that are left by the search, in the order chosen, each with the bookmarks that match.
    val books: List<BookBookmarks> = emptyList(),
    // Whether there are any bookmarks at all, however they are searched.
    val hasBookmarks: Boolean = false,
    // The book whose bookmarks are listed, with those that match the search, in the order chosen.
    val selectedBook: Book? = null,
    val selectedBookmarks: List<Bookmark> = emptyList(),
    val query: String = "",
    val bookSort: BookmarkBookSort = BookmarkBookSort.RECENT,
    val bookmarkSort: BookmarkSort = BookmarkSort.READING_ORDER,
    // Just deleted and still undoable.
    val removed: List<Bookmark> = emptyList()
) {
    val isEmpty: Boolean get() = !isLoading && !hasBookmarks
}
