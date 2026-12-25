package com.mowtiie.spinebound.data.importer

import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.db.dao.BookRelink
import com.mowtiie.spinebound.data.db.dao.WatchedFolderDao
import com.mowtiie.spinebound.data.db.entity.BookEntity
import com.mowtiie.spinebound.data.readium.PublicationMetadata
import com.mowtiie.spinebound.data.readium.PublicationMetadataReader
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
            coroutineScope {
                val reads = ReadAhead(this, documents)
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
                        reads.startFrom(position, batch.index ?: buildIndex(batch))
                        importOne(document, folderId, isNewFolder, batch, reads.take(position))
                    }
                    // The first few books are written early, so that something shows straight away.
                    val groupSize = if (batch.hasWritten) WRITE_GROUP_SIZE else FIRST_GROUP_SIZE
                    if (batch.pending.size + batch.relinks.size >= groupSize) lock.withLock { flush(batch, folderId) }
                }
                reads.cancel()
            }
        } finally {
            withContext(NonCancellable) { lock.withLock { flush(batch, folderId) } }
        }
        return batch.outcomes
    }

    // A new book waits here, with the place of its outcome, until the group is written.
    private class PendingBook(val slot: Int, val book: BookEntity)

    // A book found again waits in the same way.
    private class PendingRelink(val slot: Int, val previousUri: String, val relink: BookRelink)

    private class Batch {
        val outcomes = mutableListOf<ImportOutcome>()
        val pending = mutableListOf<PendingBook>()
        val relinks = mutableListOf<PendingRelink>()
        var index: BookIndex? = null

        // How many rows the library had when last looked at, to notice another writer.
        var knownCount = 0
        var hasWritten = false
    }

    // Reading a book is most of the work of adding it, so a few are read at once. They are still added one by
    // one, in order.
    private inner class ReadAhead(private val scope: CoroutineScope, private val documents: List<DocumentInfo>) {
        private val reads = mutableMapOf<Int, Deferred<PublicationMetadata?>>()
        private var next = 0

        fun startFrom(position: Int, index: BookIndex) {
            next = maxOf(next, position)
            while (next < documents.size && next < position + READ_AHEAD) {
                val uri = documents[next].uri
                // A file the library already holds is not read again, unless its cover is still wanted.
                val held = index.findByKey(documentSource.documentKey(uri))
                if (held == null || held.book.coverPath == COVER_PENDING) {
                    reads[next] = scope.async { metadataReader.read(uri) }
                }
                next++
            }
        }

        fun take(position: Int): Deferred<PublicationMetadata?>? = reads.remove(position)

        fun cancel() = reads.values.forEach { it.cancel() }
    }

    private suspend fun isWatched(folderId: Long) = folderDao.getAll().any { it.id == folderId }

    private suspend fun importOne(
        document: DocumentInfo,
        folderId: Long?,
        isNewFolder: Boolean,
        batch: Batch,
        read: Deferred<PublicationMetadata?>?
    ): ImportOutcome {
        val index = batch.index ?: buildIndex(batch)
        val key = documentSource.documentKey(document.uri)
        index.findByKey(key)?.let { entry ->
            if (entry.isPending) return ImportOutcome.DUPLICATE
            val current = bookDao.getById(entry.book.id)
            if (current != null && documentSource.documentKey(current.uri) == key) {
                return reuse(current, document, folderId, isNewFolder, batch) {
                    read?.await() ?: metadataReader.read(document.uri)
                }
            }
            index.remove(entry)
        }

        val metadata = (if (read != null) read.await() else metadataReader.read(document.uri))
            ?: return ImportOutcome.FAILED
        val title = metadata.title ?: document.name.removeSuffix(".epub").ifEmpty { document.name }
        // Parsing takes long enough for the user to have removed or changed books, so the match is checked again.
        index.findBySignature(document.size, title, metadata.author)?.let { entry ->
            if (entry.isPending) return ImportOutcome.DUPLICATE
            val current = bookDao.getById(entry.book.id)
            if (current != null && current.fileSize == document.size && current.title == title &&
                current.author == metadata.author
            ) {
                return reuse(current, document, folderId, isNewFolder, batch) { metadata }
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
            series = metadata.series,
            seriesIndex = metadata.seriesIndex,
            subjects = metadata.subjects.ifEmpty { null },
            subtitle = metadata.subtitle,
            isbn = metadata.isbn,
            publishedAt = metadata.publishedAt,
            translator = metadata.translator,
            editor = metadata.editor,
            illustrator = metadata.illustrator,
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
        writeRelinks(batch, folderId)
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
        batch.hasWritten = true
    }

    private suspend fun writeRelinks(batch: Batch, folderId: Long?) {
        if (batch.relinks.isEmpty()) return
        val waiting = batch.relinks.toList()
        batch.relinks.clear()
        // A book cannot be moved into a folder that is gone.
        val applied = if (folderId != null && !isWatched(folderId)) {
            emptySet()
        } else {
            bookDao.relink(waiting.map { it.relink })
        }
        batch.hasWritten = true
        for (pending in waiting) {
            if (pending.relink.id !in applied) {
                batch.outcomes[pending.slot] = ImportOutcome.DUPLICATE
                pending.relink.coverChange?.coverPath?.let { coverStore.delete(it) }
            } else {
                // The cover is not applied if the book was given another one meanwhile.
                val saved = pending.relink.coverChange?.coverPath
                if (saved != null && bookDao.getById(pending.relink.id)?.coverPath != saved) coverStore.delete(saved)
                if (pending.previousUri != pending.relink.uri) documentSource.releasePermission(pending.previousUri)
            }
        }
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
        batch: Batch,
        readMetadata: suspend () -> PublicationMetadata?
    ): ImportOutcome {
        // Already on its way to another file.
        if (batch.relinks.any { it.relink.id == book.id }) return ImportOutcome.DUPLICATE
        val outcome = when {
            // Removed by hand, only adding by hand brings a book back. Removed with its folder, adding a folder
            // does too, but a later scan of one already watched must not.
            book.isRemoved && (folderId == null || (book.removedWithFolder && isNewFolder)) -> ImportOutcome.RESTORED

            !book.isRemoved && book.isMissing -> ImportOutcome.RELINKED

            else -> return ImportOutcome.DUPLICATE
        }
        val coverChange = if (book.coverPath == COVER_PENDING) {
            readMetadata()?.let { coverStore.coverChange(book.id, book.coverPath, it.cover) }
        } else {
            null
        }
        batch.relinks += PendingRelink(
            slot = batch.outcomes.size,
            previousUri = book.uri,
            relink = BookRelink(
                id = book.id,
                uri = document.uri,
                fileSize = document.size,
                folderId = folderId,
                restores = outcome == ImportOutcome.RESTORED,
                coverChange = coverChange
            )
        )
        batch.index?.add(
            book.copy(uri = document.uri, fileSize = document.size, folderId = folderId),
            isPending = false
        )
        return outcome
    }

    private companion object {
        const val READ_AHEAD = 4
        const val FIRST_GROUP_SIZE = 4
        const val WRITE_GROUP_SIZE = 25
        const val FOLDER_CHECK_INTERVAL_MILLIS = 3_000L
    }
}
