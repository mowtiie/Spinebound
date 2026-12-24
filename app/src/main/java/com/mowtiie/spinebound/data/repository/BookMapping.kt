package com.mowtiie.spinebound.data.repository

import com.mowtiie.spinebound.data.db.entity.BookEditsEntity
import com.mowtiie.spinebound.data.db.entity.BookEntity
import com.mowtiie.spinebound.data.importer.COVER_PENDING
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.BookFields

// A number or date cannot be told cleared from not edited by being null, so these stand for "cleared". Neither can
// be a real value: a series has no negative place, and the date is the smallest a Long can hold.
internal const val CLEARED_SERIES_INDEX = -1.0
internal const val CLEARED_DATE = Long.MIN_VALUE

internal fun BookEntity.toFields() = BookFields(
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
    subjects = subjects.orEmpty()
)

internal fun BookEntity.toBook(edits: BookEditsEntity? = null): Book {
    val original = toFields()
    val fields = edits?.applyTo(original) ?: original
    return Book(
        id = id,
        uri = uri,
        title = fields.title,
        author = fields.author,
        description = fields.description,
        publisher = fields.publisher,
        language = fields.language,
        coverPath = edits?.coverPath ?: coverPath.takeUnless { it == COVER_PENDING },
        fileSize = fileSize,
        addedAt = addedAt,
        lastOpenedAt = lastOpenedAt,
        progression = progression,
        locator = locator,
        isFinished = isFinished,
        isMissing = isMissing,
        folderId = folderId,
        isFavorite = isFavorite,
        rating = rating,
        series = fields.series,
        seriesIndex = fields.seriesIndex,
        subjects = fields.subjects,
        subtitle = fields.subtitle,
        isbn = fields.isbn,
        publishedAt = fields.publishedAt,
        translator = fields.translator,
        editor = fields.editor,
        illustrator = fields.illustrator,
        original = original.takeIf { edits != null },
        hasCustomCover = edits?.coverPath != null,
        bookCoverPath = coverPath.takeIf { edits?.coverPath != null && it != COVER_PENDING }
    )
}

private fun BookEditsEntity.applyTo(original: BookFields) = BookFields(
    title = title?.takeIf { it.isNotEmpty() } ?: original.title,
    subtitle = subtitle.over(original.subtitle),
    author = author.over(original.author),
    translator = translator.over(original.translator),
    editor = editor.over(original.editor),
    illustrator = illustrator.over(original.illustrator),
    description = description.over(original.description),
    publisher = publisher.over(original.publisher),
    language = language.over(original.language),
    isbn = isbn.over(original.isbn),
    publishedAt = when (publishedAt) {
        null -> original.publishedAt
        CLEARED_DATE -> null
        else -> publishedAt
    },
    series = series.over(original.series),
    seriesIndex = when {
        seriesIndex == null -> original.seriesIndex
        seriesIndex < 0 -> null
        else -> seriesIndex
    },
    subjects = subjects ?: original.subjects
)

// Not edited is null, and an empty text is a cleared one.
private fun String?.over(original: String?): String? = when {
    this == null -> original
    isEmpty() -> null
    else -> this
}

// Only what differs from the book is kept. Null when nothing differs, so the row can go.
internal fun BookFields.toEdits(bookId: Long, original: BookFields, coverPath: String?): BookEditsEntity? {
    val edits = BookEditsEntity(
        bookId = bookId,
        title = title.trim().takeIf { it.isNotEmpty() && it != original.title },
        subtitle = subtitle.edit(original.subtitle),
        author = author.edit(original.author),
        translator = translator.edit(original.translator),
        editor = editor.edit(original.editor),
        illustrator = illustrator.edit(original.illustrator),
        description = description.edit(original.description),
        publisher = publisher.edit(original.publisher),
        language = language.edit(original.language),
        isbn = isbn.edit(original.isbn),
        publishedAt = if (publishedAt == original.publishedAt) null else publishedAt ?: CLEARED_DATE,
        series = series.edit(original.series),
        seriesIndex = if (seriesIndex == original.seriesIndex) null else seriesIndex ?: CLEARED_SERIES_INDEX,
        subjects = subjects.takeIf { it != original.subjects },
        coverPath = coverPath
    )
    return edits.takeIf { it != BookEditsEntity(bookId) }
}

private fun String?.edit(original: String?): String? {
    val text = this?.trim()?.ifEmpty { null }
    return when {
        text == original -> null
        text == null -> ""
        else -> text
    }
}
