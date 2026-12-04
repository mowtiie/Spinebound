package com.mowtiie.spinebound.data.importer

import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.db.dao.WatchedFolderDao
import com.mowtiie.spinebound.data.db.entity.BookEntity
import com.mowtiie.spinebound.data.readium.PublicationMetadataReader
import javax.inject.Inject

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
    suspend fun import(document: DocumentInfo, folderId: Long?, isNewFolder: Boolean = false) = lock.withLock {
        // The folder may have stopped being watched while its scan was still going.
        if (folderId != null && folderDao.getAll().none { it.id == folderId }) return@withLock ImportOutcome.DUPLICATE
        val key = documentSource.documentKey(document.uri)
        findByKey(key)?.let { return@withLock reuse(it, document, folderId, isNewFolder) }

        val metadata = metadataReader.read(document.uri) ?: return@withLock ImportOutcome.FAILED
        val title = metadata.title ?: document.name.removeSuffix(".epub").ifEmpty { document.name }
        // Read again: parsing takes long enough for the user to have removed or changed books.
        bookDao.getAll()
            .firstOrNull {
                document.size > 0 && it.fileSize == document.size && it.title == title && it.author == metadata.author
            }
            ?.let { return@withLock reuse(it, document, folderId, isNewFolder) }

        bookDao.insert(
            BookEntity(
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
        )
        ImportOutcome.ADDED
    }

    private suspend fun findByKey(key: String): BookEntity? =
        bookDao.getAll().firstOrNull { documentSource.documentKey(it.uri) == key }

    private suspend fun reuse(
        book: BookEntity,
        document: DocumentInfo,
        folderId: Long?,
        isNewFolder: Boolean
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
        return outcome
    }
}
