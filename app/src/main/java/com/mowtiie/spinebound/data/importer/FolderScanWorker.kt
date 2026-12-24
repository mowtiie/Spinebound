package com.mowtiie.spinebound.data.importer

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mowtiie.spinebound.domain.model.ImportProgress
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class FolderScanWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted parameters: WorkerParameters,
    private val scanner: FolderScanner,
    private val refresher: MetadataRefresher,
    private val tracker: ImportTracker
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        var progress: ImportProgress? = null
        try {
            // Before scanning, so new files are compared with up-to-date authors.
            refresher.refreshOutdated()
            val summary = scanner.scan {
                progress = it
                tracker.onScanProgress(it)
            }
            // After the scan, which is what finds restored books readable again. For a newly added folder their
            // covers are part of the import being shown, so the message waits for them.
            val imported = progress?.done
            if (imported == null) {
                tracker.onFinished(summary)
                tracker.onScanProgress(null)
                refresher.restoreCovers()
            } else {
                refresher.restoreCovers { done, total ->
                    tracker.onScanProgress(ImportProgress(imported + done, imported + total))
                }
                tracker.onScanProgress(null)
                tracker.onFinished(summary)
            }
        } finally {
            tracker.onScanProgress(null)
        }
        return Result.success()
    }

    companion object {
        const val UNIQUE_NAME = "folder_scan"
    }
}
