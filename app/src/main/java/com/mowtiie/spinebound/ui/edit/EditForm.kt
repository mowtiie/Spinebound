package com.mowtiie.spinebound.ui.edit

import com.mowtiie.spinebound.domain.model.BookFields
import com.mowtiie.spinebound.domain.model.Isbn

// What the fields of the editor hold while they are being typed in: texts, so that "2." is a number on its way.
data class EditForm(
    val title: String = "",
    val subtitle: String = "",
    val series: String = "",
    val seriesNumber: String = "",
    val authors: String = "",
    val translators: String = "",
    val editors: String = "",
    val illustrators: String = "",
    val publisher: String = "",
    val publishedAt: Long? = null,
    // A language tag, such as "en".
    val language: String? = null,
    val isbn: String = "",
    val description: String = "",
    val tags: String = ""
)

internal fun splitNames(text: String): List<String> = text.split(',').map { it.trim() }.filter { it.isNotEmpty() }

private fun normalizeNames(text: String) = splitNames(text).joinToString(", ")

// A comma is a decimal separator in many places.
internal fun parseSeriesNumber(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }

private fun formatSeriesNumber(number: Double) = if (number % 1.0 ==
    0.0
) {
    number.toLong().toString()
} else {
    number.toString()
}

fun BookFields.toForm() = EditForm(
    title = title,
    subtitle = subtitle.orEmpty(),
    series = series.orEmpty(),
    seriesNumber = seriesIndex?.let(::formatSeriesNumber).orEmpty(),
    authors = author.orEmpty(),
    translators = translator.orEmpty(),
    editors = editor.orEmpty(),
    illustrators = illustrator.orEmpty(),
    publisher = publisher.orEmpty(),
    publishedAt = publishedAt,
    language = language,
    isbn = isbn.orEmpty(),
    description = description.orEmpty(),
    tags = subjects.joinToString(", ")
)

// The same texts, with the spaces and commas that make no difference taken out, so that two forms can be compared.
fun EditForm.normalized() = copy(
    title = title.trim(),
    subtitle = subtitle.trim(),
    series = series.trim(),
    seriesNumber = seriesNumber.trim(),
    authors = normalizeNames(authors),
    translators = normalizeNames(translators),
    editors = normalizeNames(editors),
    illustrators = normalizeNames(illustrators),
    publisher = publisher.trim(),
    isbn = Isbn.normalize(isbn) ?: isbn.trim(),
    description = description.trim(),
    tags = normalizeNames(tags)
)

val EditForm.hasTitleError: Boolean get() = title.isBlank()

val EditForm.hasIsbnError: Boolean get() = isbn.isNotBlank() && Isbn.normalize(isbn) == null

val EditForm.hasNumberError: Boolean get() = seriesNumber.isNotBlank() && parseSeriesNumber(seriesNumber) == null

val EditForm.isValid: Boolean get() = !hasTitleError && !hasIsbnError && !hasNumberError

// A field that was not touched keeps exactly what the book has, so that tidying nothing is never an edit.
fun EditForm.toFields(base: BookFields): BookFields {
    val before = base.toForm()

    fun text(now: String, was: String, kept: String?) =
        if (now.trim() == was.trim()) kept else now.trim().ifEmpty { null }

    fun names(now: String, was: String, kept: String?) =
        if (normalizeNames(now) == normalizeNames(was)) kept else normalizeNames(now).ifEmpty { null }

    return BookFields(
        title = title.trim().ifEmpty { base.title },
        subtitle = text(subtitle, before.subtitle, base.subtitle),
        author = names(authors, before.authors, base.author),
        translator = names(translators, before.translators, base.translator),
        editor = names(editors, before.editors, base.editor),
        illustrator = names(illustrators, before.illustrators, base.illustrator),
        description = text(description, before.description, base.description),
        publisher = text(publisher, before.publisher, base.publisher),
        language = language,
        isbn = if (isbn.trim() == before.isbn.trim()) base.isbn else Isbn.normalize(isbn),
        publishedAt = publishedAt,
        series = text(series, before.series, base.series),
        seriesIndex = when {
            series.isBlank() -> null
            seriesNumber.trim() == before.seriesNumber.trim() -> base.seriesIndex
            else -> parseSeriesNumber(seriesNumber)
        },
        subjects = if (normalizeNames(tags) ==
            normalizeNames(before.tags)
        ) {
            base.subjects
        } else {
            splitNames(tags).distinct()
        }
    )
}
