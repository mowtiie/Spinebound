package com.mowtiie.spinebound.data.backup

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class AutoBackupWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted parameters: WorkerParameters,
    private val autoBackup: AutoBackupRepository
) : CoroutineWorker(context, parameters) {
    // A failure is shown in Settings and tried again next time.
    override suspend fun doWork(): Result {
        autoBackup.runScheduled()
        return Result.success()
    }
}
