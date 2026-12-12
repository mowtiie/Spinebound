package com.mowtiie.spinebound.domain.model

// Search over what a book's contents and bookmarks say. Ignores case; no text keeps everything.

fun List<TocEntry>.chaptersMatching(query: String): List<TocEntry> {
    val text = query.trim()
    return if (text.isEmpty()) this else filter { it.title.contains(text, ignoreCase = true) }
}

// The chapter, the reader's note and the words from the page.
fun Bookmark.matches(query: String): Boolean {
    val text = query.trim()
    return text.isEmpty() || listOf(chapterTitle, note, snippet).any { it?.contains(text, ignoreCase = true) == true }
}

fun List<Bookmark>.bookmarksMatching(query: String): List<Bookmark> = filter { it.matches(query) }

// The words that were marked and the reader's note.
fun Highlight.matches(query: String): Boolean {
    val text = query.trim()
    return text.isEmpty() || listOf(this.text, note).any { it?.contains(text, ignoreCase = true) == true }
}

fun List<Highlight>.highlightsMatching(query: String): List<Highlight> = filter { it.matches(query) }
