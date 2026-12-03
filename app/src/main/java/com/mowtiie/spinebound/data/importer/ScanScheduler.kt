package com.mowtiie.spinebound.data.importer

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

interface ScanScheduler {
    // afterRunning queues another scan behind one already in progress, which may have missed a new folder.
    fun schedule(afterRunning: Boolean)
}

class WorkManagerScanScheduler @Inject constructor(@param:ApplicationContext private val context: Context) :
    ScanScheduler {
    override fun schedule(afterRunning: Boolean) {
        val request = OneTimeWorkRequestBuilder<FolderScanWorker>().build()
        val policy = if (afterRunning) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.KEEP
        WorkManager.getInstance(context).enqueueUniqueWork(FolderScanWorker.UNIQUE_NAME, policy, request)
    }
}
