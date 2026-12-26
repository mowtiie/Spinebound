package com.mowtiie.spinebound.data.repository

import android.util.Log
import com.mowtiie.spinebound.core.ApplicationScope
import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.importer.BookImporter
import com.mowtiie.spinebound.data.importer.DocumentInfo
import com.mowtiie.spinebound.data.importer.DocumentSource
import com.mowtiie.spinebound.data.importer.ImportKeepAlive
import com.mowtiie.spinebound.data.importer.ImportOutcome
import com.mowtiie.spinebound.data.importer.ImportTracker
import com.mowtiie.spinebound.data.importer.MetadataRefresher
import com.mowtiie.spinebound.data.importer.PendingImports
import com.mowtiie.spinebound.data.importer.PermissionResult
import com.mowtiie.spinebound.data.importer.ScanScheduler
import com.mowtiie.spinebound.data.importer.toSummary
import com.mowtiie.spinebound.domain.model.ImportProgress
import com.mowtiie.spinebound.domain.model.ImportState
import com.mowtiie.spinebound.domain.model.ImportSummary
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

interface ImportRepository {
    // Whether any import or scan is under way.
    val isBusy: Flow<Boolean>

    val state: StateFlow<ImportState>

    fun importFiles(uris: List<String>)

    fun addFolder(treeUri: String)

    fun rescan()

    // As rescan, returning once the scan is done, with its summary in state.
    suspend fun scanNow()

    fun consumeSummary()

    // Finishes what was left when the app's process last ended.
    suspend fun resume()
}

private const val TAG = "ImportRepository"

@Singleton
class DefaultImportRepository @Inject constructor(
    private val importer: BookImporter,
    private val bookDao: BookDao,
    private val documentSource: DocumentSource,
    private val folderRepository: FolderRepository,
    private val tracker: ImportTracker,
    private val refresher: MetadataRefresher,
    private val scanScheduler: ScanScheduler,
    private val pending: PendingImports,
    private val keepAlive: ImportKeepAlive,
    // Imports must finish even if the screen that started them goes away.
    @param:ApplicationScope private val scope: CoroutineScope
) : ImportRepository {
    override val isBusy: Flow<Boolean> = tracker.runningImports.map { it > 0 }

    override val state: StateFlow<ImportState> = tracker.state

    // One set of picked files at a time.
    private val importing = Mutex()

    // Picked files this process has taken on, so that resuming does not take them on a second time.
    private val claimed: MutableSet<String> = ConcurrentHashMap.newKeySet()

    override fun importFiles(uris: List<String>) {
        if (uris.isEmpty()) return
        claimed += uris
        tracker.begin()
        // Shown at once: taking the permissions for many files takes a moment.
        if (!importing.isLocked) tracker.onFileProgress(ImportProgress(0, uris.size))
        keepAlive.start()
        scope.launch {
            importClaimed(uris) {
                // Held before anything is added, or the files still to come could not be read after a restart.
                pending.add(uris.filter { documentSource.takePermission(it) == PermissionResult.GRANTED })
            }
        }
    }

    override suspend fun resume() {
        resumeFiles().join()
        scanScheduler.resume()
    }

    // In the app's scope, so that stopping the worker that asked cannot leave files claimed and never added.
    private fun resumeFiles(): Job = scope.launch {
        val left = pending.read().filter { claimed.add(it) }
        if (left.isEmpty()) return@launch
        // Added just before the process ended, and counted then. Without permission they cannot be read at all,
        // as when the list was restored onto another device.
        val added = bookDao.getAll().filter { !it.isRemoved && !it.isMissing }.map { it.uri }.toSet()
        val held = documentSource.heldPermissions().toSet()
        val (rest, done) = left.partition { it !in added && it in held }
        pending.remove(done)
        claimed -= done.toSet()
        if (rest.isEmpty()) return@launch
        if (pending.countAttempt() > MAX_RESUME_ATTEMPTS) {
            giveUp(rest)
            claimed -= rest.toSet()
            return@launch
        }
        tracker.begin()
        tracker.onFileProgress(ImportProgress(0, rest.size))
        keepAlive.start()
        scope.launch { importClaimed(rest) }
    }

    // Drops those still waiting, says they could not be added and lets go of what was held for them.
    private suspend fun giveUp(uris: List<String>) {
        val waiting = pending.read().filter { it in uris }
        pending.remove(waiting)
        waiting.forEach { folderRepository.releaseIfUnused(it) }
        tracker.onFinished(ImportSummary(failed = waiting.size))
    }

    // The caller has claimed the files and told the tracker.
    private suspend fun importClaimed(uris: List<String>, prepare: suspend () -> Unit = {}) {
        try {
            // Noted first: a rescan running alongside can read the picked files and mark their books as found
            // before they reach the importer, which would then take them for duplicates.
            val missing = bookDao.getAll()
                .filter { it.isMissing && !it.isRemoved }
                .map { documentSource.documentKey(it.uri) }
                .toMutableSet()
            prepare()
            importing.withLock { import(uris, missing) }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            // Not tried again: a file that fails the import would fail it at every start.
            Log.e(TAG, "Import failed", exception)
            if (!importing.isLocked) tracker.onFileProgress(null)
            runCatching { giveUp(uris) }.onFailure { Log.e(TAG, "Could not clear up after the import", it) }
        } finally {
            claimed -= uris.toSet()
            tracker.end()
        }
    }

    private suspend fun import(uris: List<String>, missing: MutableSet<String>) {
        var summary = ImportSummary()
        try {
            var done = 0
            // In groups, so that permission is not held for many files that turn out not to be kept.
            for (group in uris.chunked(PICKED_GROUP_SIZE)) {
                tracker.onFileProgress(ImportProgress(done, uris.size))
                summary +=
                    importGroup(group, missing) { tracker.onFileProgress(ImportProgress(done + it, uris.size)) }
                done += group.size
                pending.remove(group)
            }
            tracker.onFileProgress(null)
            // Books found again after a library import may still be waiting for their covers.
            refresher.restoreCovers()
        } finally {
            tracker.onFileProgress(null)
            tracker.onFinished(summary)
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

    override fun rescan() {
        scanScheduler.schedule(afterRunning = false)
        // Coming back to the app also picks up files that were still to be added.
        resumeFiles()
    }

    override suspend fun scanNow() = scanScheduler.scanAndAwait()

    override fun consumeSummary() = tracker.consumeSummary()

    private companion object {
        const val PICKED_GROUP_SIZE = 25
        const val MAX_RESUME_ATTEMPTS = 3
    }
}
