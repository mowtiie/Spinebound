package com.mowtiie.spinebound.data.importer

import com.mowtiie.spinebound.data.db.entity.BookEntity

// Built once per import batch so that each file is matched with a lookup, not a scan of the whole library.
// It can go stale while a batch runs, so a match is only a candidate: the importer re-reads the row first.
class BookIndex(books: List<BookEntity>, private val documentSource: DocumentSource) {
    // A book still waiting to be written has no id yet, and nothing can have changed it.
    class Entry(val book: BookEntity, val isPending: Boolean)

    private data class Signature(val fileSize: Long, val title: String, val author: String?)

    private val byKey = HashMap<String, Entry>()
    private val bySignature = HashMap<Signature, Entry>()

    init {
        books.forEach { add(it, isPending = false) }
    }

    fun findByKey(key: String): Entry? = byKey[key]

    fun findBySignature(fileSize: Long, title: String, author: String?): Entry? =
        if (fileSize > 0) bySignature[Signature(fileSize, title, author)] else null

    // The first book seen wins, as it did when the whole table was searched in order.
    fun add(book: BookEntity, isPending: Boolean) {
        val entry = Entry(book, isPending)
        byKey.putIfAbsent(documentSource.documentKey(book.uri), entry)
        if (book.fileSize > 0) bySignature.putIfAbsent(Signature(book.fileSize, book.title, book.author), entry)
    }

    fun remove(entry: Entry) {
        byKey.values.removeAll { it === entry }
        bySignature.values.removeAll { it === entry }
    }
}
