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
        val batch = Batch()
        var isFolderWatched = true
        var folderCheckedAt: Long? = null
        try {
            for ((position, document) in documents.withIndex()) {
                onEach(position)
                batch.outcomes += lock.withLock {
                    // The folder may have stopped being watched while its scan was still going.
                    val checkedAt = folderCheckedAt
                    if (folderId != null &&
                        (checkedAt == null || clock.now() - checkedAt >= FOLDER_CHECK_INTERVAL_MILLIS)
                    ) {
                        isFolderWatched = isWatched(folderId)
                        folderCheckedAt = clock.now()
                    }
                    if (!isFolderWatched) return@withLock ImportOutcome.DUPLICATE
                    importOne(document, folderId, isNewFolder, batch)
                }
                if (batch.pending.size >= WRITE_GROUP_SIZE) lock.withLock { flush(batch, folderId) }
            }
        } finally {
            withContext(NonCancellable) { lock.withLock { flush(batch, folderId) } }
        }
        return batch.outcomes
    }

    // A new book waits here, with the place of its outcome, until the group is written.
    private class PendingBook(val slot: Int, val book: BookEntity)

    private class Batch {
        val outcomes = mutableListOf<ImportOutcome>()
        val pending = mutableListOf<PendingBook>()
        var index: BookIndex? = null

        // How many rows the library had when last looked at, to notice another writer.
        var knownCount = 0
    }

    private suspend fun isWatched(folderId: Long) = folderDao.getAll().any { it.id == folderId }

    private suspend fun importOne(
        document: DocumentInfo,
        folderId: Long?,
        isNewFolder: Boolean,
        batch: Batch
    ): ImportOutcome {
        val index = batch.index ?: buildIndex(batch)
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
        batch.pending += PendingBook(slot = batch.outcomes.size, book = book)
        index.add(book, isPending = true)
        return ImportOutcome.ADDED
    }

    private suspend fun buildIndex(batch: Batch): BookIndex {
        val books = bookDao.getAll()
        batch.knownCount = books.size
        return BookIndex(books, documentSource).also { batch.index = it }
    }

    // Called under the lock.
    private suspend fun flush(batch: Batch, folderId: Long?) {
        if (batch.pending.isEmpty()) return
        val waiting = batch.pending.toList()
        batch.pending.clear()
        // Writing a book for a folder removed meanwhile would break its foreign key.
        if (folderId != null && !isWatched(folderId)) {
            discard(waiting, batch)
            return
        }
        // Someone else may have added books since the index was built, such as the same file picked by hand
        // during a scan. The count tells cheaply whether they did.
        var toWrite = waiting
        val count = bookDao.count()
        if (count != batch.knownCount) {
            val fresh = BookIndex(bookDao.getAll(), documentSource)
            val (duplicates, new) = waiting.partition {
                fresh.findByKey(documentSource.documentKey(it.book.uri)) != null ||
                    fresh.findBySignature(it.book.fileSize, it.book.title, it.book.author) != null
            }
            discard(duplicates, batch)
            toWrite = new
        }
        val inserted = bookDao.insertAll(toWrite.map { it.book }).count { it > 0 }
        batch.knownCount = count + inserted
    }

    // What was reported as added was not, so the outcome is corrected.
    private suspend fun discard(books: List<PendingBook>, batch: Batch) {
        for (pending in books) {
            batch.outcomes[pending.slot] = ImportOutcome.DUPLICATE
            pending.book.coverPath?.let { coverStore.delete(it) }
        }
    }

    private suspend fun reuse(
        book: BookEntity,
        document: DocumentInfo,
        folderId: Long?,
        isNewFolder: Boolean,
        index: BookIndex
    ): ImportOutcome {
        // The folder check is not made for every file, and a book cannot be moved into a folder that is gone.
        if (folderId != null && !isWatched(folderId)) return ImportOutcome.DUPLICATE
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
