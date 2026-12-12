package com.mowtiie.spinebound.ui.bookmarks

import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.Bookmark
import com.mowtiie.spinebound.domain.model.Highlight

// How the books are ordered on the list.
enum class BookmarkBookSort { RECENT, TITLE, AUTHOR, MOST }

// How the bookmarks of one book are ordered.
enum class BookmarkSort { READING_ORDER, NEWEST, OLDEST }

// What the chips narrow the page to. Bookmarks and highlights choose the kinds (none chosen is both), and notes
// keeps only what has one.
enum class MarkFilter { BOOKMARKS, HIGHLIGHTS, NOTES }

// A book and what is marked in it, narrowed by the search. The totals count them all, whatever the search.
data class BookBookmarks(
    val book: Book,
    val bookmarks: List<Bookmark>,
    val highlights: List<Highlight> = emptyList(),
    val total: Int = bookmarks.size,
    val totalHighlights: Int = highlights.size,
    // When the last bookmark or highlight was made.
    val newestAt: Long = maxOf(
        bookmarks.maxOfOrNull { it.createdAt } ?: 0,
        highlights.maxOfOrNull { it.createdAt } ?: 0
    )
)

// What was just deleted and can still be put back.
data class RemovedMarks(val bookmarks: List<Bookmark> = emptyList(), val highlights: List<Highlight> = emptyList()) {
    val count: Int get() = bookmarks.size + highlights.size
}

data class BookmarksUiState(
    val isLoading: Boolean = true,
    // The books that are left by the search, in the order chosen, each with the bookmarks that match.
    val books: List<BookBookmarks> = emptyList(),
    // Whether anything is marked at all, however it is searched.
    val hasBookmarks: Boolean = false,
    // The book whose bookmarks are listed, with those that match the search, in the order chosen.
    val selectedBook: Book? = null,
    val selectedBookmarks: List<Bookmark> = emptyList(),
    val selectedHighlights: List<Highlight> = emptyList(),
    val query: String = "",
    val bookSort: BookmarkBookSort = BookmarkBookSort.RECENT,
    val bookmarkSort: BookmarkSort = BookmarkSort.READING_ORDER,
    val filters: Set<MarkFilter> = emptySet(),
    // Just deleted and still undoable.
    val removed: RemovedMarks = RemovedMarks(),
    // How the last save of notes went, until it has been said.
    val areNotesSaved: Boolean? = null
) {
    // What an export of the open book holds: what the page shows, leaving out bookmarks with nothing written.
    val exportedBookmarks: List<Bookmark> get() = selectedBookmarks.filter { it.note != null }
    val hasNotesToExport: Boolean get() = exportedBookmarks.isNotEmpty() || selectedHighlights.isNotEmpty()

    val isEmpty: Boolean get() = !isLoading && !hasBookmarks
}
