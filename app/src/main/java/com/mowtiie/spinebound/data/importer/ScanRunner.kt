package com.mowtiie.spinebound.data.importer

import android.util.Log
import com.mowtiie.spinebound.core.ApplicationScope
import com.mowtiie.spinebound.domain.model.ImportProgress
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.launch

private const val TAG = "ScanRunner"

// Scans run here and not inside a job, which Android stops and only starts again later.
@Singleton
class ScanRunner @Inject constructor(
    private val scanner: FolderScanner,
    private val refresher: MetadataRefresher,
    private val tracker: ImportTracker,
    private val keepAlive: ImportKeepAlive,
    @param:ApplicationScope private val scope: CoroutineScope
) : ScanScheduler {
    private var running: CompletableDeferred<Unit>? = null
    private var queued: CompletableDeferred<Unit>? = null
    private var hasRun = false

    override fun schedule(afterRunning: Boolean) {
        request(afterRunning)
    }

    override fun resume() {
        if (!synchronized(this) { hasRun }) request(afterRunning = false)
    }

    override suspend fun scanAndAwait() = request(afterRunning = true).await()

    // One scan at a time, and at most one more behind it.
    private fun request(afterRunning: Boolean): Deferred<Unit> {
        val first: CompletableDeferred<Unit>
        synchronized(this) {
            hasRun = true
            running?.let { current ->
                return if (afterRunning) queued ?: CompletableDeferred<Unit>().also { queued = it } else current
            }
            first = CompletableDeferred()
            running = first
            tracker.begin()
        }
        keepAlive.start()
        scope.launch { run(first) }
        return first
    }

    private suspend fun run(first: CompletableDeferred<Unit>) {
        var current = first
        while (true) {
            try {
                scan()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                // A scan that fails must not take the app with it. The next one tries again.
                Log.e(TAG, "Scan failed", exception)
            }
            val next = synchronized(this) {
                queued.also {
                    queued = null
                    running = it
                    if (it == null) tracker.end()
                }
            }
            current.complete(Unit)
            current = next ?: return
        }
    }

    private suspend fun scan() {
        var progress: ImportProgress? = null
        try {
            // Said before the files are checked, which takes a while, when a scan is finishing what was begun.
            val isUnfinished = refresher.hasWaitingCovers()
            if (isUnfinished) tracker.onScanProgress(ImportProgress(0, 0))
            // Before scanning, so new files are compared with up-to-date authors.
            refresher.refreshOutdated()
            val summary = scanner.scan {
                progress = it
                tracker.onScanProgress(it)
            }
            // After the scan, which is what finds restored books readable again. For a newly added folder their
            // covers are part of the import being shown, so the message waits for them.
            val isNewFolder = progress != null
            val counted = progress ?: ImportProgress(0, 0).takeIf { isUnfinished }
            if (!isNewFolder) {
                tracker.onFinished(summary)
                if (counted == null) tracker.onScanProgress(null)
            }
            refresher.restoreCovers(counted)
            if (isNewFolder) {
                tracker.onScanProgress(null)
                tracker.onFinished(summary)
            }
        } finally {
            tracker.onScanProgress(null)
        }
    }
}
