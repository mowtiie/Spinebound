package com.mowtiie.spinebound.ui.library

import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.GroupField
import com.mowtiie.spinebound.domain.model.GroupLevel
import java.text.Collator

// What the shelf is made of: a heading for a group, or a book in it. A book that belongs to several groups is
// listed in each, so its key is that of the group too.
sealed interface ShelfEntry {
    val key: String

    // name is null for the books that have no value for the field. depth 0 is the outermost level.
    data class Header(
        val field: GroupField,
        val name: String?,
        val count: Int,
        val depth: Int,
        override val key: String
    ) : ShelfEntry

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
fun List<Book>.valuesFor(field: GroupField): List<String> {
    val collator = collator()
    return flatMap { it.valuesFor(field) }.distinct().sortedWith(collator)
}

// Levels with a value narrow the books to those that have it.
fun List<Book>.pinnedBy(levels: List<GroupLevel>): List<Book> = levels.fold(this) { books, level ->
    val value = level.value ?: return@fold books
    books.filter { value in it.valuesFor(level.field) }
}

// The books under a heading per value of each level without one chosen, outer level first. Without such a level
// they are listed as they are. The order of the books is kept, except in a series, where their numbers decide.
fun shelfOf(books: List<Book>, levels: List<GroupLevel>): List<ShelfEntry> {
    val fields = levels.filter { it.value == null }.map { it.field }
    val seen = mutableSetOf<Long>()
    val isSeries = levels.any { it.field == GroupField.SERIES }
    fun item(book: Book, index: Int, size: Int, prefix: String) =
        ShelfEntry.Item(book, index, size, isFirst = seen.add(book.id), key = "$prefix#${book.id}")
    if (fields.isEmpty()) {
        return books.mapIndexed { index, book -> item(book, index, books.size, "b") }
    }
    val collator = collator()
    return buildList {
        fun addGroups(inGroup: List<Book>, depth: Int, parentKey: String) {
            val field = fields[depth]
            val buckets = LinkedHashMap<String?, MutableList<Book>>()
            for (book in inGroup) {
                val names = book.valuesFor(field).ifEmpty { listOf(null) }
                names.distinct().forEach { buckets.getOrPut(it) { mutableListOf() } += book }
            }
            // Books without a value go last.
            val names = buckets.keys.sortedWith(
                compareBy<String?> { it == null }.thenComparator { first, second ->
                    collator.compare(first.orEmpty(), second.orEmpty())
                }
            )
            for (name in names) {
                val members = buckets.getValue(name)
                val key = "$parentKey/${field.name}:${name.orEmpty()}"
                add(ShelfEntry.Header(field, name, members.size, depth, key))
                if (depth == fields.lastIndex) {
                    val ordered = if (isSeries) {
                        members.sortedWith(compareBy(nullsLast()) { it.seriesIndex })
                    } else {
                        members
                    }
                    ordered.forEachIndexed { index, book -> add(item(book, index, ordered.size, key)) }
                } else {
                    addGroups(members, depth + 1, key)
                }
            }
        }
        addGroups(books, 0, "g")
    }
}

// Locale-aware and case-insensitive, like the sort.
private fun collator(): Collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
