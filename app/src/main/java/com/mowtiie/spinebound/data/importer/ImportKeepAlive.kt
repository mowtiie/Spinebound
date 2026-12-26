package com.mowtiie.spinebound.data.importer

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

// Asked for whenever an import starts, so that Android leaves the app running while it goes on.
interface ImportKeepAlive {
    fun start()
}

// Scans ran as their own job up to 1.4.
private const val OLD_SCAN_WORK = "folder_scan"

class WorkManagerImportKeepAlive @Inject constructor(@param:ApplicationContext private val context: Context) :
    ImportKeepAlive {
    override fun start() {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork(OLD_SCAN_WORK)
        // A new job each time, as one Android has stopped waits a long while to run again.
        workManager.enqueueUniqueWork(
            ImportWorker.UNIQUE_NAME,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<ImportWorker>().build()
        )
    }
}
