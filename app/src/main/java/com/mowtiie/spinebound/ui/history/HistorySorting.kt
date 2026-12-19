package com.mowtiie.spinebound.ui.history

import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.HistorySort
import com.mowtiie.spinebound.domain.model.SortDirection
import java.text.Collator

// For the sorts that do not go in periods, which is every one but the last read. Books with no author go last
// whichever way the authors go, and ties keep to the title.
fun List<Book>.sortedFor(sort: HistorySort, direction: SortDirection): List<Book> {
    // Locale-aware and case-insensitive, as the library's titles are.
    val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
    val byTitle = Comparator<Book> { first, second -> collator.compare(first.title, second.title) }
    fun Comparator<Book>.directed() = if (direction == SortDirection.DESCENDING) reversed() else this
    return when (sort) {
        HistorySort.LAST_READ -> if (direction == SortDirection.DESCENDING) {
            sortedByDescending { it.lastOpenedAt }
        } else {
            sortedBy { it.lastOpenedAt }
        }

        HistorySort.TITLE -> sortedWith(byTitle.directed())

        HistorySort.AUTHOR -> sortedWith(
            compareBy<Book> { it.author == null }
                .then(
                    Comparator<Book> { first, second ->
                        collator.compare(first.author.orEmpty(), second.author.orEmpty())
                    }.directed()
                )
                .then(byTitle)
        )

        HistorySort.PROGRESS -> sortedWith(compareBy<Book> { it.progression }.directed().then(byTitle))
    }
}
