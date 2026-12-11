package com.mowtiie.spinebound.ui.library

import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.SearchField
import java.text.Collator
import java.util.Locale

fun List<Book>.sortedFor(sort: BookSort): List<Book> {
    // Locale-aware and case-insensitive, so accented titles sort where readers expect them.
    val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
    val byTitle = Comparator<Book> { first, second -> collator.compare(first.title, second.title) }
    return when (sort) {
        BookSort.TITLE -> sortedWith(byTitle)

        // Books without an author go last.
        BookSort.AUTHOR -> sortedWith(
            compareBy<Book> { it.author == null }
                .thenComparator { first, second -> collator.compare(first.author.orEmpty(), second.author.orEmpty()) }
                .then(byTitle)
        )

        // Never-opened books follow the read ones, newest first.
        BookSort.RECENTLY_READ -> sortedWith(
            compareByDescending<Book> { it.lastOpenedAt ?: Long.MIN_VALUE }.thenByDescending { it.addedAt }
        )

        BookSort.DATE_ADDED -> sortedByDescending { it.addedAt }

        // Best first, with the unrated after the rated.
        BookSort.RATING -> sortedWith(
            compareBy<Book> { it.rating == null }.thenByDescending { it.rating ?: 0 }.then(byTitle)
        )
    }
}

// With no field chosen the text is looked for in the title and the author.
fun List<Book>.matching(query: String, fields: Set<SearchField> = emptySet()): List<Book> {
    val text = query.trim()
    if (text.isEmpty()) return this
    val searched = fields.ifEmpty { DEFAULT_SEARCH_FIELDS }
    return filter { book -> searched.any { book.fieldText(it).contains(text, ignoreCase = true) } }
}

private val DEFAULT_SEARCH_FIELDS = setOf(SearchField.TITLE, SearchField.AUTHOR)

private fun Book.fieldText(field: SearchField): String = when (field) {
    SearchField.TITLE -> title

    SearchField.AUTHOR -> author.orEmpty()

    SearchField.PUBLISHER -> publisher.orEmpty()

    // Both the code and the name, so "en" and "english" find the same books.
    SearchField.LANGUAGE -> language?.let { "$it ${Locale.forLanguageTag(it).displayName}" }.orEmpty()

    SearchField.DESCRIPTION -> description.orEmpty()
}

val Book.status: BookStatus
    get() = when {
        isMissing -> BookStatus.MISSING
        isFinished -> BookStatus.FINISHED
        lastOpenedAt != null -> BookStatus.READING
        else -> BookStatus.NOT_STARTED
    }

fun List<Book>.favoritesIf(favoritesOnly: Boolean): List<Book> = if (favoritesOnly) filter { it.isFavorite } else this

// Several statuses widen the choice; none leaves every book.
fun List<Book>.withStatus(statuses: Set<BookStatus>): List<Book> =
    if (statuses.isEmpty()) this else filter { it.status in statuses }
