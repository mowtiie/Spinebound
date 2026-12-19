package com.mowtiie.spinebound.ui.library

import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.SearchField
import com.mowtiie.spinebound.domain.model.SortDirection
import java.text.Collator
import java.util.Locale

// The direction turns the order of the values only. Books with no value (no author, no rating, never opened) stay
// last, and ties keep to the title, whichever way it goes.
fun List<Book>.sortedFor(sort: BookSort, direction: SortDirection = sort.defaultDirection): List<Book> {
    // Locale-aware and case-insensitive, so accented titles sort where readers expect them.
    val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
    val byTitle = Comparator<Book> { first, second -> collator.compare(first.title, second.title) }
    fun Comparator<Book>.directed() = if (direction == SortDirection.DESCENDING) reversed() else this
    return when (sort) {
        BookSort.TITLE -> sortedWith(byTitle.directed())

        BookSort.AUTHOR -> sortedWith(
            compareBy<Book> { it.author == null }
                .then(
                    Comparator<Book> { first, second ->
                        collator.compare(first.author.orEmpty(), second.author.orEmpty())
                    }.directed()
                )
                .then(byTitle)
        )

        // Never-opened books follow the read ones, the newest added first.
        BookSort.RECENTLY_READ -> sortedWith(
            compareBy<Book> { it.lastOpenedAt == null }
                .then(compareBy<Book> { it.lastOpenedAt ?: 0L }.directed())
                .thenByDescending { it.addedAt }
        )

        BookSort.DATE_ADDED -> sortedWith(compareBy<Book> { it.addedAt }.directed())

        BookSort.RATING -> sortedWith(
            compareBy<Book> { it.rating == null }
                .then(compareBy<Book> { it.rating ?: 0 }.directed())
                .then(byTitle)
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
