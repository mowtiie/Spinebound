package com.mowtiie.spinebound.data.repository

import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.core.DefaultDispatcher
import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.db.dao.WatchedFolderDao
import com.mowtiie.spinebound.data.db.entity.BookEntity
import com.mowtiie.spinebound.data.importer.CoverStore
import com.mowtiie.spinebound.data.importer.DocumentSource
import com.mowtiie.spinebound.data.importer.LibraryLock
import com.mowtiie.spinebound.data.importer.PermissionResult
import com.mowtiie.spinebound.data.importer.isFolderDocument
import com.mowtiie.spinebound.data.importer.releaseUnusedFolderPermissions
import com.mowtiie.spinebound.data.readium.PublicationMetadataReader
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.MAX_RATING
import com.mowtiie.spinebound.domain.model.MIN_RATING
import com.mowtiie.spinebound.domain.model.ReadingSnapshot
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

enum class RelocateResult { RELOCATED, ALREADY_IN_LIBRARY, LIMIT_REACHED, FAILED }

private const val FULL_COVER_WIDTH = 1600
private const val FULL_COVER_HEIGHT = 2400

// Read this far, a book counts as finished when its status is worked out from its progress.
private const val AUTO_FINISHED_PROGRESSION = 0.98f

interface BookRepository {
    fun observeBooks(): Flow<List<Book>>

    // Emits null once the book is removed.
    fun observeBook(id: Long): Flow<Book?>

    fun displayLocation(uri: String): String

    suspend fun remove(ids: Set<Long>)

    suspend fun restore(ids: Set<Long>)

    // Cleans up books removed by hand once they cannot be undone. All of them when ids is null.
    suspend fun purgeRemoved(ids: Set<Long>? = null)

    suspend fun setFinished(ids: Set<Long>, finished: Boolean)

    suspend fun setFavorite(ids: Set<Long>, favorite: Boolean)

    // Null clears the rating.
    suspend fun setRating(ids: Set<Long>, rating: Int?)

    // Sets what a book's status shows: finished, read (opened, place kept) or not started (place and progress
    // cleared). Returns the states the books were in, to put back with restoreReadingStates. Missing is not
    // something to set.
    suspend fun setReadingStatus(ids: Set<Long>, status: BookStatus): List<ReadingSnapshot>

    // Each book's status worked out from how far it is read, with its place left as it is.
    suspend fun setReadingStatusAuto(ids: Set<Long>)

    suspend fun restoreReadingStates(snapshots: List<ReadingSnapshot>)

    suspend fun relocate(id: Long, uri: String): RelocateResult

    // The cover at a size fit for the whole screen, read from the book. Null if the file or cover is not there.
    suspend fun loadFullCover(id: Long): ByteArray?
}

class DefaultBookRepository @Inject constructor(
    private val bookDao: BookDao,
    private val folderDao: WatchedFolderDao,
    private val lock: LibraryLock,
    private val documentSource: DocumentSource,
    private val metadataReader: PublicationMetadataReader,
    private val coverStore: CoverStore,
    private val clock: Clock,
    @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher
) : BookRepository {
    override fun observeBooks(): Flow<List<Book>> = bookDao.observeAll()
        .map { books -> books.map { it.toBook() } }
        .flowOn(dispatcher)

    override suspend fun loadFullCover(id: Long): ByteArray? {
        val book = bookDao.getById(id)?.takeUnless { it.isRemoved || it.isMissing } ?: return null
        return metadataReader.readCover(book.uri, FULL_COVER_WIDTH, FULL_COVER_HEIGHT)
    }

    override fun observeBook(id: Long): Flow<Book?> = bookDao.observeById(id).map { it?.toBook() }.flowOn(dispatcher)

    override fun displayLocation(uri: String): String = documentSource.displayPath(uri)

    override suspend fun remove(ids: Set<Long>) = lock.withLock {
        lock.awaitingUndo += ids
        bookDao.setRemoved(ids, true)
    }

    override suspend fun restore(ids: Set<Long>) = lock.withLock {
        lock.awaitingUndo -= ids
        bookDao.setRemoved(ids, false)
    }

    override suspend fun purgeRemoved(ids: Set<Long>?) = withContext(dispatcher) {
        lock.withLock {
            if (ids == null) lock.awaitingUndo.clear() else lock.awaitingUndo -= ids
            // With a folder watched, the record is what stops a rescan from adding the book (or a copy) again.
            val keepRecords = folderDao.getAll().isNotEmpty()
            bookDao.getAll()
                // Books removed along with a folder are kept until they are added again.
                // So are all records of folder books: they stop that folder, added again, from reviving a book
                // that was removed by hand.
                .filter { it.isRemoved && !it.removedWithFolder && it.folderId == null && !isFolderDocument(it.uri) }
                .filter { ids == null || it.id in ids }
                .forEach { book ->
                    if (!keepRecords) {
                        if (bookDao.deleteRemoved(book.id) == 0) return@forEach
                        book.coverPath?.let { coverStore.delete(it) }
                    } else if (bookDao.getById(book.id)?.isRemoved != true) {
                        return@forEach
                    }
                    documentSource.releasePermission(book.uri)
                }
            releaseUnusedFolderPermissions(folderDao, bookDao, documentSource, lock.awaitingUndo)
        }
    }

    override suspend fun setFinished(ids: Set<Long>, finished: Boolean) = bookDao.setFinished(ids, finished)

    override suspend fun setFavorite(ids: Set<Long>, favorite: Boolean) = bookDao.setFavorite(ids, favorite)

    override suspend fun setRating(ids: Set<Long>, rating: Int?) =
        bookDao.setRating(ids, rating?.coerceIn(MIN_RATING, MAX_RATING))

    override suspend fun setReadingStatus(ids: Set<Long>, status: BookStatus): List<ReadingSnapshot> = lock.withLock {
        val before = ids.mapNotNull { bookDao.getById(it) }.map { it.toSnapshot() }
        when (status) {
            BookStatus.FINISHED -> bookDao.setFinished(ids, true)
            BookStatus.READING -> bookDao.setReading(ids, clock.now())
            BookStatus.NOT_STARTED -> bookDao.setNotStarted(ids)
            BookStatus.MISSING -> Unit
        }
        before
    }

    override suspend fun setReadingStatusAuto(ids: Set<Long>) = lock.withLock {
        for (id in ids) {
            val book = bookDao.getById(id) ?: continue
            val isFinished = book.progression >= AUTO_FINISHED_PROGRESSION
            val isStarted = book.progression > 0f
            val openedAt = when {
                isFinished || isStarted -> book.lastOpenedAt ?: clock.now()
                else -> null
            }
            bookDao.setReadingState(id, isFinished, openedAt, book.progression, book.locator)
        }
    }

    override suspend fun restoreReadingStates(snapshots: List<ReadingSnapshot>) = lock.withLock {
        snapshots.forEach {
            // A book opened again since is further along than the state being put back.
            val now = bookDao.getById(it.bookId) ?: return@forEach
            if (now.lastOpenedAt != null || now.locator != null) return@forEach
            bookDao.setReadingState(it.bookId, it.isFinished, it.lastOpenedAt, it.progression, it.locator)
        }
    }

    override suspend fun relocate(id: Long, uri: String): RelocateResult = withContext(dispatcher) {
        lock.withLock { relocateLocked(id, uri) }
    }

    private suspend fun relocateLocked(id: Long, uri: String): RelocateResult {
        val book = bookDao.getById(id) ?: return RelocateResult.FAILED
        val key = documentSource.documentKey(uri)
        val sameFile = bookDao.getAll().filter { it.id != id && documentSource.documentKey(it.uri) == key }
        if (sameFile.any { !it.isRemoved }) return RelocateResult.ALREADY_IN_LIBRARY
        when (documentSource.takePermission(uri)) {
            PermissionResult.LIMIT_REACHED -> return RelocateResult.LIMIT_REACHED
            PermissionResult.FAILED -> return RelocateResult.FAILED
            PermissionResult.GRANTED -> Unit
        }
        val document = documentSource.info(uri)
        if (document == null || metadataReader.read(uri) == null) {
            if (uri != book.uri && sameFile.none { it.uri == uri }) documentSource.releasePermission(uri)
            return RelocateResult.FAILED
        }
        // A removed record of this file is replaced by the book the user is pointing at it.
        sameFile.forEach { removed ->
            bookDao.delete(removed)
            removed.coverPath?.let { coverStore.delete(it) }
        }
        // The file is now one the user picked, so it no longer follows a folder.
        bookDao.updateLocation(id, uri, document.size, folderId = null)
        if (book.uri != uri) documentSource.releasePermission(book.uri)
        return RelocateResult.RELOCATED
    }
}

private fun BookEntity.toBook() = Book(
    id = id,
    uri = uri,
    title = title,
    author = author,
    description = description,
    publisher = publisher,
    language = language,
    coverPath = coverPath,
    fileSize = fileSize,
    addedAt = addedAt,
    lastOpenedAt = lastOpenedAt,
    progression = progression,
    locator = locator,
    isFinished = isFinished,
    isMissing = isMissing,
    folderId = folderId,
    isFavorite = isFavorite,
    rating = rating,
    series = series,
    seriesIndex = seriesIndex,
    subjects = subjects.orEmpty()
)

private fun BookEntity.toSnapshot() = ReadingSnapshot(id, isFinished, lastOpenedAt, progression, locator)
