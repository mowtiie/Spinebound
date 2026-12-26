package com.mowtiie.spinebound.data.repository

import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.core.DefaultDispatcher
import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.db.dao.BookEditsDao
import com.mowtiie.spinebound.data.db.dao.WatchedFolderDao
import com.mowtiie.spinebound.data.db.entity.BookEntity
import com.mowtiie.spinebound.data.importer.CoverExporter
import com.mowtiie.spinebound.data.importer.CoverImageReader
import com.mowtiie.spinebound.data.importer.CoverStore
import com.mowtiie.spinebound.data.importer.DocumentSource
import com.mowtiie.spinebound.data.importer.LibraryLock
import com.mowtiie.spinebound.data.importer.PendingImports
import com.mowtiie.spinebound.data.importer.PermissionResult
import com.mowtiie.spinebound.data.importer.isFolderDocument
import com.mowtiie.spinebound.data.importer.needsCover
import com.mowtiie.spinebound.data.importer.releaseUnusedFolderPermissions
import com.mowtiie.spinebound.data.importer.setReadCover
import com.mowtiie.spinebound.data.network.FetchedCover
import com.mowtiie.spinebound.data.network.OnlineCoverFinder
import com.mowtiie.spinebound.data.readium.PublicationMetadataReader
import com.mowtiie.spinebound.data.readium.ReaderSessionStore
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.BookFields
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.CoverChange
import com.mowtiie.spinebound.domain.model.CoverProvider
import com.mowtiie.spinebound.domain.model.CoverQuery
import com.mowtiie.spinebound.domain.model.Isbn
import com.mowtiie.spinebound.domain.model.MAX_RATING
import com.mowtiie.spinebound.domain.model.MIN_RATING
import com.mowtiie.spinebound.domain.model.OnlineCoverResult
import com.mowtiie.spinebound.domain.model.ReadingSnapshot
import com.mowtiie.spinebound.domain.model.isImageLink
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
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

    // Forgets every book, with all that was kept about it, and stops watching every folder. Files are never
    // touched.
    suspend fun emptyLibrary()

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

    // Keeps what differs from the book as the reader's edits; fields that match the book are not kept. False when
    // the book is gone or a new cover could not be read or saved, in which case nothing is changed.
    suspend fun saveEdits(id: Long, fields: BookFields, cover: CoverChange): Boolean

    // Looks a cover up at one provider, by the ISBN and else the title and author in the query, which are all that is
    // sent. A cover found is kept as a draft, for the editor to show and the reader to save as the book's or not.
    suspend fun findOnlineCover(provider: CoverProvider, query: CoverQuery): OnlineCoverResult

    // The same for a picture at an address the reader typed, which has to be an https link.
    suspend fun findCoverFromLink(link: String): OnlineCoverResult

    // Saves the book's cover as a picture on the device, at the size it can be shown full screen. False if the
    // book has no cover or it could not be written.
    suspend fun saveCoverImage(id: Long): Boolean
}

class DefaultBookRepository @Inject constructor(
    private val bookDao: BookDao,
    private val editsDao: BookEditsDao,
    private val folderDao: WatchedFolderDao,
    private val lock: LibraryLock,
    private val documentSource: DocumentSource,
    private val metadataReader: PublicationMetadataReader,
    private val coverStore: CoverStore,
    private val coverImageReader: CoverImageReader,
    private val coverExporter: CoverExporter,
    private val onlineCoverFinder: OnlineCoverFinder,
    private val pending: PendingImports,
    private val sessions: ReaderSessionStore,
    private val clock: Clock,
    @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher
) : BookRepository {
    override fun observeBooks(): Flow<List<Book>> = combine(bookDao.observeAll(), editsDao.observeAll()) {
            books,
            edits
        ->
        val editsByBook = edits.associateBy { it.bookId }
        books.map { it.toBook(editsByBook[it.id]) }
    }.flowOn(dispatcher)

    override suspend fun loadFullCover(id: Long): ByteArray? {
        // The reader's own picture is already stored at full size, and does not need the file.
        editsDao.getByBookId(id)?.coverPath?.let { path -> coverStore.read(path)?.let { return it } }
        val book = bookDao.getById(id)?.takeUnless { it.isRemoved || it.isMissing } ?: return null
        return metadataReader.readCover(book.uri, FULL_COVER_WIDTH, FULL_COVER_HEIGHT)
    }

    override suspend fun findOnlineCover(provider: CoverProvider, query: CoverQuery): OnlineCoverResult {
        val title = query.title.trim()
        if (title.isEmpty()) return OnlineCoverResult.NotFound
        val cleaned = CoverQuery(Isbn.normalize(query.isbn), title, query.author?.trim()?.ifEmpty { null })
        return draft(onlineCoverFinder.find(provider, cleaned))
    }

    override suspend fun findCoverFromLink(link: String): OnlineCoverResult =
        if (isImageLink(link)) draft(onlineCoverFinder.fetch(link.trim())) else OnlineCoverResult.Failed

    private suspend fun draft(fetched: FetchedCover): OnlineCoverResult = when (fetched) {
        is FetchedCover.Found ->
            coverStore.saveDraft(fetched.bytes)?.let { OnlineCoverResult.Found(it) } ?: OnlineCoverResult.Failed

        FetchedCover.NotFound -> OnlineCoverResult.NotFound

        FetchedCover.Failed -> OnlineCoverResult.Failed
    }

    override suspend fun saveCoverImage(id: Long): Boolean {
        val book = bookDao.getById(id) ?: return false
        val edits = editsDao.getByBookId(id)
        val picture = loadFullCover(id)
            ?: (edits?.coverPath ?: book.coverPath)?.let { coverStore.read(it) }
            ?: return false
        return coverExporter.save(edits?.title?.takeIf { it.isNotEmpty() } ?: book.title, picture)
    }

    override fun observeBook(id: Long): Flow<Book?> =
        combine(bookDao.observeById(id), editsDao.observeByBookId(id)) { book, edits -> book?.toBook(edits) }
            .flowOn(dispatcher)

    override suspend fun saveEdits(id: Long, fields: BookFields, cover: CoverChange): Boolean =
        withContext(dispatcher) {
            lock.withLock {
                val book = bookDao.getById(id) ?: return@withLock false
                val existing = editsDao.getByBookId(id)
                val coverPath = when (cover) {
                    CoverChange.Keep -> existing?.coverPath

                    CoverChange.Restore -> null

                    is CoverChange.Replace -> {
                        val picture = coverImageReader.read(cover.source) ?: return@withLock false
                        coverStore.save(picture) ?: return@withLock false
                    }
                }
                val edits = fields.toEdits(id, book.toFields(), coverPath)
                if (edits == null) editsDao.delete(id) else editsDao.upsert(edits)
                // The old picture goes only once the new state is written.
                existing?.coverPath?.takeIf { it != coverPath }?.let { coverStore.delete(it) }
                true
            }
        }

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
                        // The edits go with the row, but the picture they point to is a file of its own.
                        val customCover = editsDao.getByBookId(book.id)?.coverPath
                        if (bookDao.deleteRemoved(book.id) == 0) return@forEach
                        book.coverPath?.let { coverStore.delete(it) }
                        customCover?.let { coverStore.delete(it) }
                    } else if (bookDao.getById(book.id)?.isRemoved != true) {
                        return@forEach
                    }
                    documentSource.releasePermission(book.uri)
                }
            releaseUnusedFolderPermissions(folderDao, bookDao, documentSource, lock.awaitingUndo)
        }
    }

    // Finishes even if the screen that asked is left, so nothing is half cleared.
    override suspend fun emptyLibrary() = withContext(NonCancellable + dispatcher) {
        lock.withLock {
            val books = bookDao.getAll()
            val pictures = books.mapNotNull { it.coverPath } + editsDao.getAll().mapNotNull { it.coverPath }
            val picked = (books.map { it.uri } + pending.read()).filterNot(::isFolderDocument)
            folderDao.deleteLibrary()
            lock.awaitingUndo.clear()
            pending.clear()
            sessions.releaseKept()
            pictures.forEach { coverStore.delete(it) }
            // The folder of automatic backups is held for writing, and stays.
            picked.filterNot(documentSource::isWritable).forEach { documentSource.releasePermission(it) }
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
        val metadata = document?.let { metadataReader.read(uri) }
        if (document == null || metadata == null) {
            if (uri != book.uri && sameFile.none { it.uri == uri }) documentSource.releasePermission(uri)
            return RelocateResult.FAILED
        }
        // A removed record of this file is replaced by the book the user is pointing at it.
        sameFile.forEach { removed ->
            val customCover = editsDao.getByBookId(removed.id)?.coverPath
            bookDao.delete(removed)
            removed.coverPath?.let { coverStore.delete(it) }
            customCover?.let { coverStore.delete(it) }
        }
        // The file is now one the user picked, so it no longer follows a folder.
        bookDao.updateLocation(id, uri, document.size, folderId = null)
        if (coverStore.needsCover(book.coverPath)) bookDao.setReadCover(coverStore, id, metadata.cover)
        if (book.uri != uri) documentSource.releasePermission(book.uri)
        return RelocateResult.RELOCATED
    }
}

private fun BookEntity.toSnapshot() = ReadingSnapshot(id, isFinished, lastOpenedAt, progression, locator)
