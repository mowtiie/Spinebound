package com.mowtiie.spinebound.data.importer

import com.mowtiie.spinebound.domain.model.ImportProgress
import com.mowtiie.spinebound.domain.model.ImportState
import com.mowtiie.spinebound.domain.model.ImportSummary
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

// Shared by picked-file imports and the scan worker, which run in the same process.
@Singleton
class ImportTracker @Inject constructor() {
    private val mutableState = MutableStateFlow(ImportState())
    val state: StateFlow<ImportState> = mutableState.asStateFlow()

    fun onProgress(progress: ImportProgress?) = mutableState.update { it.copy(progress = progress) }

    fun onFinished(summary: ImportSummary) = mutableState.update {
        val combined = (it.summary ?: ImportSummary()) + summary
        it.copy(summary = combined.takeUnless { result -> result.isEmpty })
    }

    fun consumeSummary() = mutableState.update { it.copy(summary = null) }
}
