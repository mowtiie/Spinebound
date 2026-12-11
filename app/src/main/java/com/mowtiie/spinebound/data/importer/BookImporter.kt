package com.mowtiie.spinebound.data.importer

import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.db.dao.WatchedFolderDao
import com.mowtiie.spinebound.data.db.entity.BookEntity
import com.mowtiie.spinebound.data.readium.PublicationMetadataReader
import javax.inject.Inject
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

// RESTORED: a removed book came back. RELINKED: a missing book was found again.
enum class ImportOutcome { ADDED, RESTORED, RELINKED, DUPLICATE, FAILED }

class BookImporter @Inject constructor(
    private val bookDao: BookDao,
    private val folderDao: WatchedFolderDao,
    private val documentSource: DocumentSource,
    private val metadataReader: PublicationMetadataReader,
    private val coverStore: CoverStore,
    private val clock: Clock,
    private val lock: LibraryLock
) {
    // folderId is null for a file the user picked, which also brings back a removed book.
    suspend fun import(document: DocumentInfo, folderId: Long?, isNewFolder: Boolean = false): ImportOutcome =
        importAll(listOf(document), folderId, isNewFolder).single()

    // Outcomes are in the order of the documents. New books are written in groups, so the library screen
    // updates once per group and not once per book.
    suspend fun importAll(
        documents: List<DocumentInfo>,
        folderId: Long?,
        isNewFolder: Boolean = false,
        onEach: (index: Int) -> Unit = {}
    ): List<ImportOutcome> {
        val pending = mutableListOf<BookEntity>()
        val outcomes = ArrayList<ImportOutcome>(documents.size)
        var index: BookIndex? = null
        var folderWatched = true
        var folderCheckedAt = Long.MIN_VALUE
        try {
            for ((position, document) in documents.withIndex()) {
                onEach(position)
                outcomes += lock.withLock {
                    // The folder may have stopped being watched while its scan was still going.
                    if (folderId != null && clock.now() - folderCheckedAt >= FOLDER_CHECK_INTERVAL_MILLIS) {
                        folderWatched = isWatched(folderId)
                        folderCheckedAt = clock.now()
                    }
                    if (!folderWatched) return@withLock ImportOutcome.DUPLICATE
                    val bookIndex = index ?: BookIndex(bookDao.getAll(), documentSource).also { index = it }
                    importOne(document, folderId, isNewFolder, bookIndex, pending)
                }
                if (pending.size >= WRITE_GROUP_SIZE) lock.withLock { flush(pending, folderId) }
            }
        } finally {
            withContext(NonCancellable) { lock.withLock { flush(pending, folderId) } }
        }
        return outcomes
    }

    private suspend fun isWatched(folderId: Long) = folderDao.getAll().any { it.id == folderId }

    private suspend fun importOne(
        document: DocumentInfo,
        folderId: Long?,
        isNewFolder: Boolean,
        index: BookIndex,
        pending: MutableList<BookEntity>
    ): ImportOutcome {
        val key = documentSource.documentKey(document.uri)
        index.findByKey(key)?.let { entry ->
            if (entry.isPending) return ImportOutcome.DUPLICATE
            val current = bookDao.getById(entry.book.id)
            if (current != null && documentSource.documentKey(current.uri) == key) {
                return reuse(current, document, folderId, isNewFolder, index)
            }
            index.remove(entry)
        }

        val metadata = metadataReader.read(document.uri) ?: return ImportOutcome.FAILED
        val title = metadata.title ?: document.name.removeSuffix(".epub").ifEmpty { document.name }
        // Parsing takes long enough for the user to have removed or changed books, so the match is checked again.
        index.findBySignature(document.size, title, metadata.author)?.let { entry ->
            if (entry.isPending) return ImportOutcome.DUPLICATE
            val current = bookDao.getById(entry.book.id)
            if (current != null && current.fileSize == document.size && current.title == title &&
                current.author == metadata.author
            ) {
                return reuse(current, document, folderId, isNewFolder, index)
            }
            index.remove(entry)
        }

        val book = BookEntity(
            uri = document.uri,
            title = title,
            author = metadata.author,
            description = metadata.description,
            publisher = metadata.publisher,
            language = metadata.language,
            coverPath = metadata.cover?.let { coverStore.save(it) },
            fileSize = document.size,
            addedAt = clock.now(),
            folderId = folderId
        )
        pending += book
        index.add(book, isPending = true)
        return ImportOutcome.ADDED
    }

    // Called under the lock.
    private suspend fun flush(pending: MutableList<BookEntity>, folderId: Long?) {
        if (pending.isEmpty()) return
        val books = pending.toList()
        pending.clear()
        // Writing a book for a folder removed meanwhile would break its foreign key.
        if (folderId != null && !isWatched(folderId)) {
            books.forEach { book -> book.coverPath?.let { coverStore.delete(it) } }
            return
        }
        bookDao.insertAll(books)
    }

    private suspend fun reuse(
        book: BookEntity,
        document: DocumentInfo,
        folderId: Long?,
        isNewFolder: Boolean,
        index: BookIndex
    ): ImportOutcome {
        val outcome = when {
            // Removed by hand, only adding by hand brings a book back. Removed with its folder, adding a folder
            // does too, but a later scan of one already watched must not.
            book.isRemoved && (folderId == null || (book.removedWithFolder && isNewFolder)) -> ImportOutcome.RESTORED

            !book.isRemoved && book.isMissing -> ImportOutcome.RELINKED

            else -> return ImportOutcome.DUPLICATE
        }
        bookDao.updateLocation(book.id, document.uri, document.size, folderId)
        if (outcome == ImportOutcome.RESTORED) bookDao.setRemoved(listOf(book.id), false)
        if (book.uri != document.uri) documentSource.releasePermission(book.uri)
        index.add(book.copy(uri = document.uri, fileSize = document.size, folderId = folderId), isPending = false)
        return outcome
    }

    private companion object {
        const val WRITE_GROUP_SIZE = 25
        const val FOLDER_CHECK_INTERVAL_MILLIS = 3_000L
    }
}
