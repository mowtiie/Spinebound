package com.mowtiie.spinebound.data.importer

import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.db.dao.WatchedFolderDao
import com.mowtiie.spinebound.data.db.entity.WatchedFolderEntity
import com.mowtiie.spinebound.domain.model.ImportProgress
import com.mowtiie.spinebound.domain.model.ImportSummary
import javax.inject.Inject

class FolderScanner @Inject constructor(
    private val folderDao: WatchedFolderDao,
    private val bookDao: BookDao,
    private val documentSource: DocumentSource,
    private val importer: BookImporter,
    private val clock: Clock,
    private val lock: LibraryLock
) {
    // A folder that was never scanned has just been added: it gets progress and a full summary. Later scans
    // only report new books. This is decided here, from the data, so it holds whichever job gets there first.
    suspend fun scan(onProgress: (ImportProgress) -> Unit): ImportSummary {
        checkSingleFiles()

        var summary = ImportSummary()
        val listings = mutableListOf<Pair<WatchedFolderEntity, Map<String, DocumentInfo>>>()
        for (folder in folderDao.getAll()) {
            // Books kept when this folder stopped being watched belong to it again.
            if (folder.lastScannedAt == null) reattach(folder)
            val listing = documentSource.listEpubs(folder.treeUri)
            val folderBooks = bookDao.getAll().filter { it.folderId == folder.id && !it.isRemoved }
            if (listing == null) {
                // Unreachable is not the same as deleted, so nothing is ever removed here.
                bookDao.setMissing(folderBooks.map { it.id }, true)
                if (folder.lastScannedAt == null) {
                    summary += ImportSummary(folderFailed = true)
                    // Recorded so the failure is reported once, not on every foreground.
                    folderDao.update(folder.copy(lastScannedAt = clock.now()))
                }
                continue
            }
            val listed = listing.associateBy { documentSource.documentKey(it.uri) }
            val (present, absent) = folderBooks.partition { documentSource.documentKey(it.uri) in listed }
            bookDao.setMissing(present.map { it.id }, false)
            bookDao.setMissing(absent.map { it.id }, true)
            listings += folder to listed
        }

        // Taken after every folder is marked. Missing books are left out so that their file, found again
        // under this or another folder, or renamed, reaches the importer and relinks them.
        val known = bookDao.getAll()
            .filterNot { it.isMissing && !it.isRemoved }
            .map { documentSource.documentKey(it.uri) }
            .toSet()
        // A newly added folder also brings back the books that left with a folder.
        val returnable = bookDao.getAll()
            .filter { it.removedWithFolder }
            .map { documentSource.documentKey(it.uri) }
            .toSet()
        val scans = listings.map { (folder, listed) ->
            val isNewFolder = folder.lastScannedAt == null
            val newFiles = listed.filterKeys { it !in known || (isNewFolder && it in returnable) }
            PendingFolder(folder, newFiles.values.toList())
        }

        val total = scans.filter { it.folder.lastScannedAt == null }.sumOf { it.newFiles.size }
        var done = 0
        for ((folder, newFiles) in scans) {
            val isFirstScan = folder.lastScannedAt == null
            val outcomes = importer.importAll(newFiles, folder.id, isNewFolder = isFirstScan) { _ ->
                if (isFirstScan) onProgress(ImportProgress(done++, total))
            }
            for (outcome in outcomes) {
                summary += when {
                    isFirstScan -> outcome.toSummary()
                    outcome == ImportOutcome.ADDED -> ImportSummary(added = 1)
                    else -> ImportSummary()
                }
            }
            // Only now, so an interrupted first scan is still reported as one when it resumes.
            folderDao.update(folder.copy(lastScannedAt = clock.now()))
        }
        return summary
    }

    private suspend fun reattach(folder: WatchedFolderEntity) = lock.withLock {
        // The folder may have been removed again since it was listed for scanning.
        if (folderDao.getAll().none { it.id == folder.id }) return@withLock
        val kept = bookDao.getAll()
            .filter { it.folderId == null && !it.isRemoved && isInFolder(it.uri, folder.treeUri) }
        bookDao.setFolder(kept.map { it.id }, folder.id)
    }

    private data class PendingFolder(val folder: WatchedFolderEntity, val newFiles: List<DocumentInfo>)

    // Folder books are checked against their folder listing; picked files have to be checked one by one.
    private suspend fun checkSingleFiles() = lock.withLock {
        val books = bookDao.getAll().filter { it.folderId == null && !it.isRemoved }
        val (readable, unreadable) = books.partition { documentSource.info(it.uri) != null }
        bookDao.setMissing(readable.map { it.id }, false)
        bookDao.setMissing(unreadable.map { it.id }, true)
    }
}

fun ImportOutcome.toSummary(): ImportSummary = when (this) {
    ImportOutcome.ADDED, ImportOutcome.RESTORED, ImportOutcome.RELINKED -> ImportSummary(added = 1)
    ImportOutcome.DUPLICATE -> ImportSummary(skipped = 1)
    ImportOutcome.FAILED -> ImportSummary(failed = 1)
}
