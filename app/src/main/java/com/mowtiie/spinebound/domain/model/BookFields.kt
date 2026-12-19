package com.mowtiie.spinebound.domain.model

// The facts about a book that the reader can edit. Names are joined with commas, like Book.author.
data class BookFields(
    val title: String,
    val subtitle: String? = null,
    val author: String? = null,
    val translator: String? = null,
    val editor: String? = null,
    val illustrator: String? = null,
    val description: String? = null,
    val publisher: String? = null,
    val language: String? = null,
    val isbn: String? = null,
    val publishedAt: Long? = null,
    val series: String? = null,
    val seriesIndex: Double? = null,
    val subjects: List<String> = emptyList()
)

val Book.fields: BookFields
    get() = BookFields(
        title = title,
        subtitle = subtitle,
        author = author,
        translator = translator,
        editor = editor,
        illustrator = illustrator,
        description = description,
        publisher = publisher,
        language = language,
        isbn = isbn,
        publishedAt = publishedAt,
        series = series,
        seriesIndex = seriesIndex,
        subjects = subjects
    )

// What happens to a book's cover when its edits are saved.
sealed interface CoverChange {
    data object Keep : CoverChange

    // Back to the cover in the book.
    data object Restore : CoverChange

    // A picture the reader chose, as a content URI.
    data class Replace(val source: String) : CoverChange
}
