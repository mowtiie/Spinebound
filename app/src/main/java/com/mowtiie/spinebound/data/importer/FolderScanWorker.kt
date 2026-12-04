package com.mowtiie.spinebound.data.importer

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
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
        var showedProgress = false
        try {
            // Before scanning, so new files are compared with up-to-date authors.
            refresher.refreshOutdated()
            val summary = scanner.scan {
                showedProgress = true
                tracker.onProgress(it)
            }
            tracker.onFinished(summary)
            // Reading covers again is not part of the import being shown.
            if (showedProgress) tracker.onProgress(null)
            // After the scan, which is what finds restored books readable again.
            refresher.restoreCovers()
        } finally {
            // Leave the progress of a file import running alongside alone.
            if (showedProgress) tracker.onProgress(null)
        }
        return Result.success()
    }

    companion object {
        const val UNIQUE_NAME = "folder_scan"
    }
}
