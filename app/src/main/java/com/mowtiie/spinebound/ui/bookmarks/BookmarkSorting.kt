package com.mowtiie.spinebound.ui.bookmarks

import com.mowtiie.spinebound.domain.model.Bookmark
import com.mowtiie.spinebound.domain.model.READING_ORDER
import com.mowtiie.spinebound.domain.model.bookmarksMatching
import java.text.Collator

// A book stays if its title or author says the text, and then keeps all its bookmarks; otherwise it stays with
// the bookmarks that say it, if there are any.
fun BookBookmarks.narrowedTo(query: String): BookBookmarks? {
    val text = query.trim()
    if (text.isEmpty()) return this
    if (book.title.contains(text, ignoreCase = true) || book.author?.contains(text, ignoreCase = true) == true) {
        return this
    }
    val matching = bookmarks.bookmarksMatching(text)
    return if (matching.isEmpty()) null else copy(bookmarks = matching)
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

        BookmarkBookSort.MOST -> sortedWith(compareByDescending<BookBookmarks> { it.total }.then(byTitle))
    }
}

fun List<Bookmark>.sortedBy(sort: BookmarkSort): List<Bookmark> = when (sort) {
    BookmarkSort.READING_ORDER -> sortedWith(READING_ORDER)
    BookmarkSort.NEWEST -> sortedByDescending { it.createdAt }
    BookmarkSort.OLDEST -> sortedBy { it.createdAt }
}
