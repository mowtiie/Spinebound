package com.mowtiie.spinebound.data.repository

import com.mowtiie.spinebound.core.ApplicationScope
import com.mowtiie.spinebound.data.importer.BookImporter
import com.mowtiie.spinebound.data.importer.DocumentSource
import com.mowtiie.spinebound.data.importer.ImportOutcome
import com.mowtiie.spinebound.data.importer.ImportTracker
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
    private val documentSource: DocumentSource,
    private val folderRepository: FolderRepository,
    private val tracker: ImportTracker,
    private val scanScheduler: ScanScheduler,
    // Imports must finish even if the screen that started them goes away.
    @param:ApplicationScope private val scope: CoroutineScope
) : ImportRepository {
    override val state: StateFlow<ImportState> = tracker.state

    override fun importFiles(uris: List<String>) {
        if (uris.isEmpty()) return
        scope.launch {
            var summary = ImportSummary()
            try {
                uris.forEachIndexed { index, uri ->
                    tracker.onProgress(ImportProgress(index, uris.size))
                    summary += importFile(uri)
                }
            } finally {
                tracker.onProgress(null)
                tracker.onFinished(summary)
            }
        }
    }

    private suspend fun importFile(uri: String): ImportSummary {
        when (documentSource.takePermission(uri)) {
            PermissionResult.LIMIT_REACHED -> return ImportSummary(limitReached = true)
            PermissionResult.FAILED -> return ImportSummary(failed = 1)
            PermissionResult.GRANTED -> Unit
        }
        val document = documentSource.info(uri)
        val outcome = if (document == null) ImportOutcome.FAILED else importer.import(document, folderId = null)
        // A duplicate may be the very URI an existing book is read through, which must stay readable.
        if (outcome == ImportOutcome.DUPLICATE || outcome == ImportOutcome.FAILED) {
            folderRepository.releaseIfUnused(uri)
        }
        return outcome.toSummary()
    }

    override fun addFolder(treeUri: String) {
        scope.launch {
            when (folderRepository.add(treeUri)) {
                PermissionResult.GRANTED -> scanScheduler.schedule(afterRunning = true)
                PermissionResult.LIMIT_REACHED -> tracker.onFinished(ImportSummary(limitReached = true))
                PermissionResult.FAILED -> tracker.onFinished(ImportSummary(folderFailed = true))
            }
        }
    }

    override fun rescan() = scanScheduler.schedule(afterRunning = false)

    override suspend fun scanNow() = scanScheduler.scanAndAwait()

    override fun consumeSummary() = tracker.consumeSummary()
}
