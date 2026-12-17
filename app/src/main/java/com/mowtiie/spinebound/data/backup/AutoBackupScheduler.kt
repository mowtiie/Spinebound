package com.mowtiie.spinebound.data.backup

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.mowtiie.spinebound.domain.model.BackupFrequency
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject

interface AutoBackupScheduler {
    // runNow starts over with a backup right away; otherwise only the interval changes.
    fun schedule(frequency: BackupFrequency, runNow: Boolean)

    fun cancel()
}

class WorkManagerAutoBackupScheduler @Inject constructor(@param:ApplicationContext private val context: Context) :
    AutoBackupScheduler {
    override fun schedule(frequency: BackupFrequency, runNow: Boolean) {
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(frequency.days, TimeUnit.DAYS).build()
        val policy = if (runNow) {
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE
        } else {
            ExistingPeriodicWorkPolicy.UPDATE
        }
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(UNIQUE_NAME, policy, request)
    }

    override fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_NAME)
    }

    private companion object {
        const val UNIQUE_NAME = "auto_backup"
    }
}
