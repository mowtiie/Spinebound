package com.mowtiie.spinebound.ui.library

import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus
import java.text.Collator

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
    }
}

private const val CONTINUE_READING_LIMIT = 10

fun List<Book>.continueReading(): List<Book> = filter { it.lastOpenedAt != null && !it.isFinished && !it.isMissing }
    .sortedByDescending { it.lastOpenedAt }
    .take(CONTINUE_READING_LIMIT)

fun List<Book>.matching(query: String): List<Book> {
    val text = query.trim()
    if (text.isEmpty()) return this
    return filter {
        it.title.contains(text, ignoreCase = true) || it.author?.contains(text, ignoreCase = true) == true
    }
}

val Book.status: BookStatus
    get() = when {
        isMissing -> BookStatus.MISSING
        isFinished -> BookStatus.FINISHED
        lastOpenedAt != null -> BookStatus.READING
        else -> BookStatus.NOT_STARTED
    }

// Several statuses widen the choice; none leaves every book.
fun List<Book>.withStatus(statuses: Set<BookStatus>): List<Book> =
    if (statuses.isEmpty()) this else filter { it.status in statuses }
