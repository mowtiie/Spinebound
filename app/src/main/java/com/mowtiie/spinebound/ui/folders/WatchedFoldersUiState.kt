package com.mowtiie.spinebound.ui.folders

import com.mowtiie.spinebound.domain.model.ImportProgress
import com.mowtiie.spinebound.domain.model.ImportSummary
import com.mowtiie.spinebound.domain.model.WatchedFolder

data class WatchedFoldersUiState(
    val isLoading: Boolean = true,
    val folders: List<WatchedFolder> = emptyList(),
    // Books being read from a folder just added.
    val progress: ImportProgress? = null,
    val summary: ImportSummary? = null
)
