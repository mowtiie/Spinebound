package com.mowtiie.spinebound.domain

import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.GroupField
import com.mowtiie.spinebound.domain.model.GroupLevel
import com.mowtiie.spinebound.domain.model.MissingBooksBehavior

// Which books the library's shelf shows. The library draws by it, and an import checks it for what it would hide.

val Book.status: BookStatus
    get() = when {
        isMissing -> BookStatus.MISSING
        isFinished -> BookStatus.FINISHED
        lastOpenedAt != null -> BookStatus.READING
        else -> BookStatus.NOT_STARTED
    }

fun List<Book>.favoritesIf(favoritesOnly: Boolean): List<Book> = if (favoritesOnly) filter { it.isFavorite } else this

// Missing books may be left out altogether.
fun List<Book>.withoutHidden(settings: AppSettings): List<Book> =
    if (settings.missingBooksBehavior == MissingBooksBehavior.REMOVE) filterNot { it.isMissing } else this

// The filters chosen for the shelf. Books already left out as missing cannot be asked for.
fun AppSettings.statusFilters(): Set<BookStatus> =
    if (missingBooksBehavior == MissingBooksBehavior.REMOVE) libraryFilters - BookStatus.MISSING else libraryFilters

fun List<Book>.narrowedBy(settings: AppSettings): List<Book> = withStatus(settings.statusFilters())
    .favoritesIf(settings.libraryFavoritesOnly)
    .pinnedBy(settings.libraryGroup)

// Several statuses widen the choice; none leaves every book.
fun List<Book>.withStatus(statuses: Set<BookStatus>): List<Book> =
    if (statuses.isEmpty()) this else filter { it.status in statuses }

fun Book.valuesFor(field: GroupField): List<String> = when (field) {
    GroupField.AUTHOR -> authors
    GroupField.PUBLISHER -> publishers
    GroupField.SERIES -> listOfNotNull(series)
    GroupField.TAGS -> subjects
}

// A chosen value narrows the books to those that have it.
fun List<Book>.pinnedBy(level: GroupLevel?): List<Book> {
    val value = level?.value ?: return this
    return filter { value in it.valuesFor(level.field) }
}
