package com.mowtiie.spinebound.data.importer

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mowtiie.spinebound.data.repository.ImportRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

// Only waits: the imports run in the app, so stopping this job does not stop them. Run by Android after the app
// was closed, it first starts what was left.
@HiltWorker
class ImportWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted parameters: WorkerParameters,
    private val imports: ImportRepository,
    private val tracker: ImportTracker
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        imports.resume()
        tracker.awaitIdle()
        return Result.success()
    }

    companion object {
        const val UNIQUE_NAME = "import_keep_alive"
    }
}
