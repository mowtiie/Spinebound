package com.mowtiie.spinebound.data.backup

import android.util.Log
import com.mowtiie.spinebound.core.ApplicationScope
import com.mowtiie.spinebound.data.importer.ImportKeepAlive
import com.mowtiie.spinebound.data.importer.ImportTracker
import com.mowtiie.spinebound.domain.model.BackupOutcome
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "LibraryImportRunner"

// outcome stays until whoever shows it has taken it.
data class LibraryImport(val isRunning: Boolean = false, val outcome: BackupOutcome? = null)

// Importing a library goes on, and its result is kept, whatever becomes of the screen that asked for it.
@Singleton
class LibraryImportRunner @Inject constructor(
    private val repository: BackupRepository,
    private val tracker: ImportTracker,
    private val keepAlive: ImportKeepAlive,
    @param:ApplicationScope private val scope: CoroutineScope
) {
    private val mutableState = MutableStateFlow(LibraryImport())
    val state: StateFlow<LibraryImport> = mutableState.asStateFlow()

    fun start(uri: String, restoreSettings: Boolean) {
        if (mutableState.value.isRunning) return
        mutableState.value = LibraryImport(isRunning = true)
        tracker.begin()
        keepAlive.start()
        scope.launch {
            var outcome: BackupOutcome = BackupOutcome.Failed
            try {
                outcome = repository.import(uri, restoreSettings)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Log.e(TAG, "Library import failed", exception)
            } finally {
                mutableState.value = LibraryImport(outcome = outcome)
                tracker.end()
            }
        }
    }

    fun consumeOutcome() = mutableState.update { it.copy(outcome = null) }
}
