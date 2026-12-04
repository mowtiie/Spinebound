package com.mowtiie.spinebound.ui.folders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mowtiie.spinebound.core.STOP_TIMEOUT_MILLIS
import com.mowtiie.spinebound.data.repository.FolderRepository
import com.mowtiie.spinebound.data.repository.ImportRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class WatchedFoldersViewModel @Inject constructor(
    private val folderRepository: FolderRepository,
    private val importRepository: ImportRepository
) : ViewModel() {
    val uiState: StateFlow<WatchedFoldersUiState> =
        combine(folderRepository.observe(), importRepository.state) { folders, importState ->
            WatchedFoldersUiState(
                isLoading = false,
                folders = folders,
                progress = importState.progress,
                summary = importState.summary
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), WatchedFoldersUiState())

    fun onFolderPicked(treeUri: String) = importRepository.addFolder(treeUri)

    fun onRemoveConfirmed(id: Long, removeBooks: Boolean) {
        viewModelScope.launch { folderRepository.remove(id, removeBooks) }
    }

    fun onSummaryShown() = importRepository.consumeSummary()
}
