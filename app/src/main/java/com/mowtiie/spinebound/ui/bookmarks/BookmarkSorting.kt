package com.mowtiie.spinebound.ui.bookmarks

import com.mowtiie.spinebound.domain.model.Bookmark
import com.mowtiie.spinebound.domain.model.Highlight
import com.mowtiie.spinebound.domain.model.READING_ORDER
import com.mowtiie.spinebound.domain.model.bookmarksMatching
import com.mowtiie.spinebound.domain.model.highlightsMatching
import java.text.Collator

// What the chips leave of a book, or null if nothing. A kind that is left out is not counted either.
fun BookBookmarks.filteredBy(filters: Set<MarkFilter>): BookBookmarks? {
    if (filters.isEmpty()) return this
    val showsBookmarks = MarkFilter.BOOKMARKS in filters || MarkFilter.HIGHLIGHTS !in filters
    val showsHighlights = MarkFilter.HIGHLIGHTS in filters || MarkFilter.BOOKMARKS !in filters
    val onlyNoted = MarkFilter.NOTES in filters
    val shownBookmarks = if (showsBookmarks) bookmarks.filter { !onlyNoted || it.note != null } else emptyList()
    val shownHighlights = if (showsHighlights) highlights.filter { !onlyNoted || it.note != null } else emptyList()
    if (shownBookmarks.isEmpty() && shownHighlights.isEmpty()) return null
    return copy(
        bookmarks = shownBookmarks,
        highlights = shownHighlights,
        total = if (shownBookmarks.isEmpty()) 0 else total,
        totalHighlights = if (shownHighlights.isEmpty()) 0 else totalHighlights
    )
}

// A book stays if its title or author says the text, and then keeps everything marked in it; otherwise it stays
// with the bookmarks and highlights that say it, if there are any.
fun BookBookmarks.narrowedTo(query: String): BookBookmarks? {
    val text = query.trim()
    if (text.isEmpty()) return this
    if (book.title.contains(text, ignoreCase = true) || book.author?.contains(text, ignoreCase = true) == true) {
        return this
    }
    val matchingBookmarks = bookmarks.bookmarksMatching(text)
    val matchingHighlights = highlights.highlightsMatching(text)
    return if (matchingBookmarks.isEmpty() && matchingHighlights.isEmpty()) {
        null
    } else {
        copy(bookmarks = matchingBookmarks, highlights = matchingHighlights)
    }
}

fun List<BookBookmarks>.sortedBy(sort: BookmarkBookSort): List<BookBookmarks> {
    // Locale-aware and case-insensitive, as the library's titles are.
    val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
    val byTitle = Comparator<BookBookmarks> { first, second -> collator.compare(first.book.title, second.book.title) }
    return when (sort) {
        BookmarkBookSort.RECENT -> sortedByDescending { it.newestAt }

        BookmarkBookSort.TITLE -> sortedWith(byTitle)

        // Books without an author go last.
        BookmarkBookSort.AUTHOR -> sortedWith(
            compareBy<BookBookmarks> { it.book.author == null }
                .thenComparator { first, second ->
                    collator.compare(first.book.author.orEmpty(), second.book.author.orEmpty())
                }
                .then(byTitle)
        )

        BookmarkBookSort.MOST -> sortedWith(
            compareByDescending<BookBookmarks> {
                it.total + it.totalHighlights
            }.then(byTitle)
        )
    }
}

fun List<Highlight>.highlightsSortedBy(sort: BookmarkSort): List<Highlight> = when (sort) {
    BookmarkSort.READING_ORDER -> sortedBy { it.progression }
    BookmarkSort.NEWEST -> sortedByDescending { it.createdAt }
    BookmarkSort.OLDEST -> sortedBy { it.createdAt }
}

fun List<Bookmark>.sortedBy(sort: BookmarkSort): List<Bookmark> = when (sort) {
    BookmarkSort.READING_ORDER -> sortedWith(READING_ORDER)
    BookmarkSort.NEWEST -> sortedByDescending { it.createdAt }
    BookmarkSort.OLDEST -> sortedBy { it.createdAt }
}
