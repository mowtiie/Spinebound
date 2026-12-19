package com.mowtiie.spinebound.ui.notebook

import com.mowtiie.spinebound.domain.model.Bookmark
import com.mowtiie.spinebound.domain.model.Highlight
import com.mowtiie.spinebound.domain.model.READING_ORDER
import java.text.Collator

// What the tab leaves of a book, or null if nothing: the bookmarks, the highlights, or the notes of either kind.
fun BookBookmarks.filteredBy(tab: NotebookTab): BookBookmarks? {
    val onlyNoted = tab == NotebookTab.NOTES
    val shownBookmarks = if (tab == NotebookTab.HIGHLIGHTS) {
        emptyList()
    } else {
        bookmarks.filter { !onlyNoted || it.note != null }
    }
    val shownHighlights = if (tab == NotebookTab.BOOKMARKS) {
        emptyList()
    } else {
        highlights.filter { !onlyNoted || it.note != null }
    }
    if (shownBookmarks.isEmpty() && shownHighlights.isEmpty()) return null
    return copy(bookmarks = shownBookmarks, highlights = shownHighlights)
}

// What the text is found in, or null if nowhere. The scopes say where to look; none looks everywhere, which is the only
// time a book's title and author count, since someone who asked for notes does not want the books named like them.
fun BookBookmarks.searchedFor(query: String, scopes: Set<NotebookSearchScope>): NotebookSearchResult? {
    val text = query.trim()
    if (text.isEmpty()) return null
    val everywhere = scopes.isEmpty()
    val inBookmarks = everywhere || NotebookSearchScope.BOOKMARKS in scopes
    val inHighlights = everywhere || NotebookSearchScope.HIGHLIGHTS in scopes
    val inNotes = everywhere || NotebookSearchScope.NOTES in scopes
    val isBookMatch = everywhere && (book.title.has(text) || book.author.has(text))
    val foundBookmarks = bookmarks.filter {
        (inBookmarks && (it.chapterTitle.has(text) || it.snippet.has(text))) || (inNotes && it.note.has(text))
    }
    val foundHighlights = highlights.filter { (inHighlights && it.text.has(text)) || (inNotes && it.note.has(text)) }
    if (!isBookMatch && foundBookmarks.isEmpty() && foundHighlights.isEmpty()) return null
    return NotebookSearchResult(copy(bookmarks = foundBookmarks, highlights = foundHighlights), isBookMatch)
}

private fun String?.has(text: String) = this?.contains(text, ignoreCase = true) == true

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
                it.bookmarks.size + it.highlights.size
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
