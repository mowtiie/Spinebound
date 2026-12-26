package com.mowtiie.spinebound.data.importer

import com.mowtiie.spinebound.domain.model.ImportProgress
import com.mowtiie.spinebound.domain.model.ImportState
import com.mowtiie.spinebound.domain.model.ImportSummary
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update

// Shared by picked-file imports and the scan worker, which run in the same process.
@Singleton
class ImportTracker @Inject constructor() {
    private val mutableState = MutableStateFlow(ImportState())
    val state: StateFlow<ImportState> = mutableState.asStateFlow()

    // Kept apart, so that either job can finish without hiding the other's progress.
    private var fileProgress: ImportProgress? = null
    private var scanProgress: ImportProgress? = null
    private var coverProgress: ImportProgress? = null

    @Synchronized
    fun onFileProgress(progress: ImportProgress?) {
        fileProgress = progress
        showProgress()
    }

    @Synchronized
    fun onScanProgress(progress: ImportProgress?) {
        scanProgress = progress
        showProgress()
    }

    @Synchronized
    fun onCoverProgress(progress: ImportProgress?) {
        coverProgress = progress
        showProgress()
    }

    private val running = MutableStateFlow(0)

    // How many imports and scans are under way, whether or not they have anything to show.
    val runningImports: StateFlow<Int> = running.asStateFlow()

    fun begin() = running.update { it + 1 }

    fun end() = running.update { it - 1 }

    suspend fun awaitIdle() {
        running.first { it == 0 }
    }

    private fun showProgress() =
        mutableState.update { it.copy(progress = fileProgress ?: scanProgress ?: coverProgress) }

    fun onFinished(summary: ImportSummary) = mutableState.update {
        val combined = (it.summary ?: ImportSummary()) + summary
        it.copy(summary = combined.takeUnless { result -> result.isEmpty })
    }

    fun consumeSummary() = mutableState.update { it.copy(summary = null) }
}
