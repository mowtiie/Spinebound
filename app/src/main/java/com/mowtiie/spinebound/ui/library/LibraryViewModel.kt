package com.mowtiie.spinebound.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mowtiie.spinebound.core.STOP_TIMEOUT_MILLIS
import com.mowtiie.spinebound.data.preferences.AppPreferencesRepository
import com.mowtiie.spinebound.data.repository.BookRepository
import com.mowtiie.spinebound.data.repository.ImportRepository
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.LibraryLayout
import com.mowtiie.spinebound.domain.model.MissingBooksBehavior
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val bookRepository: BookRepository,
    private val importRepository: ImportRepository,
    private val appPreferencesRepository: AppPreferencesRepository
) : ViewModel() {
    private data class Interaction(
        val query: String = "",
        val selectedIds: Set<Long> = emptySet(),
        val removedIds: Set<Long> = emptySet()
    )

    private val interaction = MutableStateFlow(Interaction())

    val uiState: StateFlow<LibraryUiState> = combine(
        bookRepository.observeBooks(),
        appPreferencesRepository.settings,
        interaction,
        importRepository.state
    ) { all, settings, interaction, importState ->
        // Hidden books keep their records, and are back as soon as their files are.
        val books = if (settings.missingBooksBehavior == MissingBooksBehavior.REMOVE) {
            all.filterNot { it.isMissing }
        } else {
            all
        }
        val sorted = books.sortedFor(settings.librarySort)
        LibraryUiState(
            isLoading = false,
            books = sorted,
            continueReading = books.continueReading(),
            sort = settings.librarySort,
            layout = settings.libraryLayout,
            searchResults = sorted.matching(interaction.query),
            selectedIds = interaction.selectedIds.intersect(books.map { it.id }.toSet()),
            removedIds = interaction.removedIds,
            importState = importState
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), LibraryUiState())

    fun onSortSelected(sort: BookSort) {
        viewModelScope.launch { appPreferencesRepository.setLibrarySort(sort) }
    }

    fun onLayoutSelected(layout: LibraryLayout) {
        viewModelScope.launch { appPreferencesRepository.setLibraryLayout(layout) }
    }

    fun onQueryChanged(query: String) = interaction.update { it.copy(query = query) }

    fun onSelectionToggled(id: Long) = interaction.update {
        it.copy(selectedIds = if (id in it.selectedIds) it.selectedIds - id else it.selectedIds + id)
    }

    fun onSelectionCleared() = interaction.update { it.copy(selectedIds = emptySet()) }

    fun onRemoveSelected() {
        val ids = uiState.value.selectedIds
        if (ids.isEmpty()) return
        // A newer removal ends the previous one's chance to be undone.
        val previous = interaction.value.removedIds
        interaction.update { it.copy(selectedIds = emptySet(), removedIds = ids) }
        viewModelScope.launch {
            if (previous.isNotEmpty()) bookRepository.purgeRemoved(previous)
            bookRepository.remove(ids)
        }
    }

    fun onUndoRemove(ids: Set<Long>) {
        forgetRemoval(ids)
        viewModelScope.launch { bookRepository.restore(ids) }
    }

    fun onUndoExpired(ids: Set<Long>) {
        forgetRemoval(ids)
        viewModelScope.launch { bookRepository.purgeRemoved(ids) }
    }

    fun onMarkSelectedFinished() {
        val ids = uiState.value.selectedIds
        onSelectionCleared()
        viewModelScope.launch { bookRepository.setFinished(ids, true) }
    }

    fun onFilesPicked(uris: List<String>) = importRepository.importFiles(uris)

    fun onFolderPicked(treeUri: String) = importRepository.addFolder(treeUri)

    fun onImportSummaryShown() = importRepository.consumeSummary()

    private fun forgetRemoval(ids: Set<Long>) = interaction.update {
        if (it.removedIds == ids) it.copy(removedIds = emptySet()) else it
    }
}
