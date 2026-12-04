package com.mowtiie.spinebound.data.importer

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.await
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.first

interface ScanScheduler {
    // afterRunning queues another scan behind one already in progress, which may have missed a new folder.
    fun schedule(afterRunning: Boolean)

    // Runs a scan, after any already in progress, and returns when it has finished.
    suspend fun scanAndAwait()
}

class WorkManagerScanScheduler @Inject constructor(@param:ApplicationContext private val context: Context) :
    ScanScheduler {
    override fun schedule(afterRunning: Boolean) {
        val request = OneTimeWorkRequestBuilder<FolderScanWorker>().build()
        val policy = if (afterRunning) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.KEEP
        WorkManager.getInstance(context).enqueueUniqueWork(FolderScanWorker.UNIQUE_NAME, policy, request)
    }

    override suspend fun scanAndAwait() {
        val request = OneTimeWorkRequestBuilder<FolderScanWorker>().build()
        val workManager = WorkManager.getInstance(context)
        // Waited for, or the watch below could find no such work yet and take that for finished.
        workManager.enqueueUniqueWork(
            FolderScanWorker.UNIQUE_NAME,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request
        ).await()
        workManager.getWorkInfoByIdFlow(request.id).first { it?.state?.isFinished != false }
    }
}
