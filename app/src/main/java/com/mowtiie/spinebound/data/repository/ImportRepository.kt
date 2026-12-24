package com.mowtiie.spinebound.data.repository

import com.mowtiie.spinebound.core.ApplicationScope
import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.importer.BookImporter
import com.mowtiie.spinebound.data.importer.DocumentInfo
import com.mowtiie.spinebound.data.importer.DocumentSource
import com.mowtiie.spinebound.data.importer.ImportOutcome
import com.mowtiie.spinebound.data.importer.ImportTracker
import com.mowtiie.spinebound.data.importer.MetadataRefresher
import com.mowtiie.spinebound.data.importer.PermissionResult
import com.mowtiie.spinebound.data.importer.ScanScheduler
import com.mowtiie.spinebound.data.importer.toSummary
import com.mowtiie.spinebound.domain.model.ImportProgress
import com.mowtiie.spinebound.domain.model.ImportState
import com.mowtiie.spinebound.domain.model.ImportSummary
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

interface ImportRepository {
    val state: StateFlow<ImportState>

    fun importFiles(uris: List<String>)

    fun addFolder(treeUri: String)

    fun rescan()

    // As rescan, returning once the scan is done, with its summary in state.
    suspend fun scanNow()

    fun consumeSummary()
}

class DefaultImportRepository @Inject constructor(
    private val importer: BookImporter,
    private val bookDao: BookDao,
    private val documentSource: DocumentSource,
    private val folderRepository: FolderRepository,
    private val tracker: ImportTracker,
    private val refresher: MetadataRefresher,
    private val scanScheduler: ScanScheduler,
    // Imports must finish even if the screen that started them goes away.
    @param:ApplicationScope private val scope: CoroutineScope
) : ImportRepository {
    override val state: StateFlow<ImportState> = tracker.state

    override fun importFiles(uris: List<String>) {
        if (uris.isEmpty()) return
        scope.launch {
            var summary = ImportSummary()
            // Noted first: a rescan running alongside can read the picked files and mark their books as found
            // before they reach the importer, which would then take them for duplicates.
            val missing = bookDao.getAll()
                .filter { it.isMissing && !it.isRemoved }
                .map { documentSource.documentKey(it.uri) }
                .toMutableSet()
            try {
                var done = 0
                // In groups, so that permission is not held for many files that turn out not to be kept.
                for (group in uris.chunked(PICKED_GROUP_SIZE)) {
                    tracker.onFileProgress(ImportProgress(done, uris.size))
                    summary +=
                        importGroup(group, missing) { tracker.onFileProgress(ImportProgress(done + it, uris.size)) }
                    done += group.size
                }
                // Books found again after a library import may still be waiting for their covers.
                refresher.restoreCovers { read, total -> tracker.onFileProgress(ImportProgress(read, total)) }
            } finally {
                tracker.onFileProgress(null)
                tracker.onFinished(summary)
            }
        }
    }

    private suspend fun importGroup(
        uris: List<String>,
        missing: MutableSet<String>,
        onProgress: (done: Int) -> Unit
    ): ImportSummary {
        var summary = ImportSummary()
        val documents = mutableListOf<DocumentInfo>()
        for (uri in uris) {
            when (documentSource.takePermission(uri)) {
                PermissionResult.LIMIT_REACHED -> summary += ImportSummary(limitReached = true)

                PermissionResult.FAILED -> summary += ImportSummary(failed = 1)

                PermissionResult.GRANTED -> {
                    val document = documentSource.info(uri)
                    if (document != null) {
                        documents += document
                    } else {
                        summary += ImportSummary(failed = 1)
                        folderRepository.releaseIfUnused(uri)
                    }
                }
            }
        }
        val unreadable = uris.size - documents.size
        val outcomes = importer.importAll(documents, folderId = null) { onProgress(unreadable + it) }
        documents.zip(outcomes).forEach { (document, outcome) ->
            // A duplicate may be the very URI an existing book is read through, which must stay readable.
            if (outcome == ImportOutcome.DUPLICATE || outcome == ImportOutcome.FAILED) {
                folderRepository.releaseIfUnused(document.uri)
            }
            val wasMissing = missing.remove(documentSource.documentKey(document.uri))
            summary += if (wasMissing && outcome == ImportOutcome.DUPLICATE) {
                ImportSummary(found = 1)
            } else {
                outcome.toSummary()
            }
        }
        return summary
    }

    override fun addFolder(treeUri: String) {
        scope.launch {
            when (folderRepository.add(treeUri)) {
                PermissionResult.GRANTED -> {
                    // Shown at once; the scan takes over from here.
                    tracker.onScanProgress(ImportProgress(0, 0))
                    scanScheduler.schedule(afterRunning = true)
                }

                PermissionResult.LIMIT_REACHED -> tracker.onFinished(ImportSummary(limitReached = true))

                PermissionResult.FAILED -> tracker.onFinished(ImportSummary(folderFailed = true))
            }
        }
    }

    override fun rescan() = scanScheduler.schedule(afterRunning = false)

    override suspend fun scanNow() = scanScheduler.scanAndAwait()

    override fun consumeSummary() = tracker.consumeSummary()

    private companion object {
        const val PICKED_GROUP_SIZE = 25
    }
}
