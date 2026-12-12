package com.mowtiie.spinebound.domain.model

// The words an export needs, given by the caller so that they are in the reader's language.
class NotesLabels(
    val colorName: (HighlightColor) -> String,
    // Null for the filled one, which the color says enough about.
    val styleName: (HighlightStyle) -> String?,
    val bookmark: String,
    val date: (Long) -> String
)

private class Entry(val progression: Float, val chapter: String?, val body: String)

// A book's marked passages and noted bookmarks as Markdown, in reading order under their chapters.
fun notesMarkdown(
    title: String,
    author: String?,
    bookmarks: List<Bookmark>,
    highlights: List<Highlight>,
    labels: NotesLabels
): String {
    val entries = highlights.map { highlight ->
        val pen = buildList {
            add(labels.colorName(highlight.color))
            labels.styleName(highlight.style)?.let { add(it) }
        }.joinToString(", ")
        Entry(
            progression = highlight.progression,
            chapter = highlight.locator.title,
            body = body(highlight.text, highlight.note, "$pen · ${labels.date(highlight.createdAt)}")
        )
    } + bookmarks.map { bookmark ->
        Entry(
            progression = bookmark.progression,
            chapter = bookmark.chapterTitle,
            body = body(bookmark.snippet, bookmark.note, "${labels.bookmark} · ${labels.date(bookmark.createdAt)}")
        )
    }

    val parts = mutableListOf("# $title")
    author?.takeIf { it.isNotBlank() }?.let { parts += it }
    var chapter: String? = null
    entries.sortedBy { it.progression }.forEach { entry ->
        // A passage whose chapter is unknown stays under the one before it.
        if (!entry.chapter.isNullOrBlank() && entry.chapter != chapter) {
            chapter = entry.chapter
            parts += "## $chapter"
        }
        parts += entry.body
    }
    return parts.joinToString("\n\n", postfix = "\n")
}

private fun body(quote: String?, note: String?, details: String): String = listOfNotNull(
    quote?.takeIf { it.isNotBlank() }?.lines()?.joinToString("\n") { "> $it" },
    note?.takeIf { it.isNotBlank() },
    "*$details*"
).joinToString("\n\n")

// A file name no file system objects to.
fun notesFileName(title: String, pattern: String): String {
    val name = title.replace(Regex("""[\\/:*?"<>|\s]+"""), " ").trim().take(MAX_NAME_LENGTH).trim()
    return pattern.format(name)
}

private const val MAX_NAME_LENGTH = 60
