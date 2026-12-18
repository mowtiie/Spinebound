package com.mowtiie.spinebound.ui.library

import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.GroupField
import com.mowtiie.spinebound.domain.model.GroupLevel
import java.text.Collator

// What the shelf is made of: a heading for a group, or a book in it. A book that belongs to several groups is
// listed in each, so its key is that of the group too.
sealed interface ShelfEntry {
    val key: String

    // name is null for the books that have no value for the field.
    data class Header(val field: GroupField, val name: String?, val count: Int, override val key: String) :
        ShelfEntry

    // indexInGroup and groupSize let a list join its rows into one segmented block per group. isFirst is false
    // for a book already listed above, which keeps its cover from being shared twice.
    data class Item(
        val book: Book,
        val indexInGroup: Int,
        val groupSize: Int,
        val isFirst: Boolean,
        override val key: String
    ) : ShelfEntry
}

fun Book.valuesFor(field: GroupField): List<String> = when (field) {
    GroupField.AUTHOR -> authors
    GroupField.PUBLISHER -> publishers
    GroupField.SERIES -> listOfNotNull(series)
    GroupField.TAGS -> subjects
}

// Every value the books have for the field, in reading order, for choosing one.
fun List<Book>.valuesFor(field: GroupField): List<String> =
    flatMap { it.valuesFor(field) }.distinct().sortedWith(collator())

// A chosen value narrows the books to those that have it.
fun List<Book>.pinnedBy(level: GroupLevel?): List<Book> {
    val value = level?.value ?: return this
    return filter { value in it.valuesFor(level.field) }
}

// The books under a heading for each value of the field. With none chosen, or one value, they are listed as they
// are. The order of the books is kept, except in a series, where their numbers decide.
fun shelfOf(books: List<Book>, level: GroupLevel?): List<ShelfEntry> {
    val seen = mutableSetOf<Long>()
    fun item(book: Book, index: Int, size: Int, prefix: String) =
        ShelfEntry.Item(book, index, size, isFirst = seen.add(book.id), key = "$prefix#${book.id}")
    fun inSeriesOrder(group: List<Book>) = if (level?.field == GroupField.SERIES) {
        group.sortedWith(compareBy(nullsLast()) { it.seriesIndex })
    } else {
        group
    }
    if (level == null || level.value != null) {
        val ordered = inSeriesOrder(books)
        return ordered.mapIndexed { index, book -> item(book, index, ordered.size, "b") }
    }
    val buckets = LinkedHashMap<String?, MutableList<Book>>()
    for (book in books) {
        val names = book.valuesFor(level.field).ifEmpty { listOf(null) }
        names.distinct().forEach { buckets.getOrPut(it) { mutableListOf() } += book }
    }
    val collator = collator()
    // Books without a value go last.
    val names = buckets.keys.sortedWith(
        compareBy<String?> { it == null }.thenComparator { first, second ->
            collator.compare(first.orEmpty(), second.orEmpty())
        }
    )
    return buildList {
        for (name in names) {
            val members = inSeriesOrder(buckets.getValue(name))
            val key = "g/${level.field.name}:${name.orEmpty()}"
            add(ShelfEntry.Header(level.field, name, members.size, key))
            members.forEachIndexed { index, book -> add(item(book, index, members.size, key)) }
        }
    }
}

// Locale-aware and case-insensitive, like the sort.
private fun collator(): Collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
