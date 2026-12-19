package com.mowtiie.spinebound.ui.notebook

import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.Bookmark
import com.mowtiie.spinebound.domain.model.Highlight

// How the books are ordered on the list.
enum class BookmarkBookSort { RECENT, TITLE, AUTHOR, MOST }

// How the bookmarks of one book are ordered.
enum class BookmarkSort { READING_ORDER, NEWEST, OLDEST }

// What the page lists: bookmarks, highlights, or whatever has a note written on it, of either kind.
enum class NotebookTab { BOOKMARKS, HIGHLIGHTS, NOTES }

// Where the search looks: a bookmark's chapter and snippet, the words highlighted, or the notes written on either.
// None chosen looks everywhere, the books' titles and authors included.
enum class NotebookSearchScope { BOOKMARKS, HIGHLIGHTS, NOTES }

// A book and what is marked in it.
data class BookBookmarks(
    val book: Book,
    val bookmarks: List<Bookmark>,
    val highlights: List<Highlight> = emptyList(),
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

// A book the search found, with the marks in it that matched. The book may have matched by itself, by its title or
// author, in which case it can have no marks here.
data class NotebookSearchResult(val marks: BookBookmarks, val isBookMatch: Boolean)

data class NotebookUiState(
    val isLoading: Boolean = true,
    // The books that have something of the tab's kind, in the order chosen, each with those marks.
    val books: List<BookBookmarks> = emptyList(),
    // Whether anything is marked at all, of any kind.
    val hasBookmarks: Boolean = false,
    // The book whose marks are listed, those of the tab, in the order chosen.
    val selectedBook: Book? = null,
    val selectedBookmarks: List<Bookmark> = emptyList(),
    val selectedHighlights: List<Highlight> = emptyList(),
    val query: String = "",
    val bookSort: BookmarkBookSort = BookmarkBookSort.RECENT,
    val bookmarkSort: BookmarkSort = BookmarkSort.READING_ORDER,
    val tab: NotebookTab = NotebookTab.BOOKMARKS,
    val searchScopes: Set<NotebookSearchScope> = emptySet(),
    // What the query found, in the order the books are sorted; none until something is typed.
    val searchResults: List<NotebookSearchResult> = emptyList(),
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
