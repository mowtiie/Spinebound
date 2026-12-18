package com.mowtiie.spinebound.ui.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mowtiie.spinebound.core.DefaultDispatcher
import com.mowtiie.spinebound.core.STOP_TIMEOUT_MILLIS
import com.mowtiie.spinebound.data.preferences.AppPreferencesRepository
import com.mowtiie.spinebound.data.repository.BookRepository
import com.mowtiie.spinebound.data.repository.ImportRepository
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.GroupField
import com.mowtiie.spinebound.domain.model.GroupLevel
import com.mowtiie.spinebound.domain.model.LibraryLayout
import com.mowtiie.spinebound.domain.model.MissingBooksBehavior
import com.mowtiie.spinebound.domain.model.ReadingSnapshot
import com.mowtiie.spinebound.domain.model.SearchField
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val bookRepository: BookRepository,
    private val importRepository: ImportRepository,
    private val appPreferencesRepository: AppPreferencesRepository,
    // Sorting, filtering and searching a large library is not work for the main thread.
    @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher
) : ViewModel() {
    private data class Interaction(
        val query: String = "",
        val selectedIds: Set<Long> = emptySet(),
        val removedIds: Set<Long> = emptySet(),
        val resetStates: List<ReadingSnapshot> = emptyList()
    )

    private val interaction = MutableStateFlow(Interaction())

    // Kept with the screen's saved state, so that they outlast the process as the search text does.
    private val fieldNames = savedState.getStateFlow(KEY_SEARCH_FIELDS, emptyList<String>())

    val uiState: StateFlow<LibraryUiState> = combine(
        bookRepository.observeBooks(),
        appPreferencesRepository.settings,
        interaction,
        importRepository.state,
        fieldNames
    ) { all, settings, interaction, importState, fieldNames ->
        // Hidden books keep their records, and are back as soon as their files are.
        val books = if (settings.missingBooksBehavior == MissingBooksBehavior.REMOVE) {
            all.filterNot { it.isMissing }
        } else {
            all
        }
        val sorted = books.sortedFor(settings.librarySort)
        // Hidden missing books cannot be asked for either.
        val availableFilters = BookStatus.entries.filterNot {
            it == BookStatus.MISSING && settings.missingBooksBehavior == MissingBooksBehavior.REMOVE
        }
        val fields = SearchField.entries.filter { it.name in fieldNames }.toSet()
        val libraryFilters = settings.libraryFilters.intersect(availableFilters.toSet())
        val groupLevels = settings.libraryGroups
        val shown = sorted.withStatus(libraryFilters).favoritesIf(settings.libraryFavoritesOnly)
            .pinnedBy(groupLevels)
        LibraryUiState(
            isLoading = false,
            books = shown,
            shelf = shelfOf(shown, groupLevels),
            groupLevels = groupLevels,
            groupValues = GroupField.entries.associateWith { books.valuesFor(it) },
            isLibraryEmpty = books.isEmpty(),
            libraryFilters = libraryFilters,
            libraryFavoritesOnly = settings.libraryFavoritesOnly,
            sort = settings.librarySort,
            layout = settings.libraryLayout,
            // Nothing is looked for, or listed, until there is something to look for.
            searchResults = if (interaction.query.isBlank()) {
                emptyList()
            } else {
                sorted.matching(
                    interaction.query,
                    fields
                )
            },
            searchFields = fields,
            availableFilters = availableFilters,
            // Only books on the shelf can stay selected, so a filter change never acts on hidden ones.
            selectedIds = interaction.selectedIds.intersect(shown.map { it.id }.toSet()),
            removedIds = interaction.removedIds,
            resetStates = interaction.resetStates,
            importState = importState
        )
    }.flowOn(dispatcher).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), LibraryUiState())

    fun onSortSelected(sort: BookSort) {
        viewModelScope.launch { appPreferencesRepository.setLibrarySort(sort) }
    }

    fun onLayoutSelected(layout: LibraryLayout) {
        viewModelScope.launch { appPreferencesRepository.setLibraryLayout(layout) }
    }

    fun onFilterToggled(status: BookStatus) {
        viewModelScope.launch { appPreferencesRepository.toggleLibraryFilter(status) }
    }

    fun onFavoritesFilterToggled() {
        viewModelScope.launch {
            appPreferencesRepository.setLibraryFavoritesOnly(!uiState.value.libraryFavoritesOnly)
        }
    }

    fun onFiltersCleared() {
        viewModelScope.launch {
            appPreferencesRepository.setLibraryFilters(emptySet())
            appPreferencesRepository.setLibraryFavoritesOnly(false)
            // Only the values chosen go; how the books are grouped is not a filter.
            appPreferencesRepository.setLibraryGroups(uiState.value.groupLevels.map { it.copy(value = null) })
        }
    }

    // None clears the level and those after it; a field takes the place of the one at that level.
    fun onGroupFieldSelected(index: Int, field: GroupField?) {
        val levels = uiState.value.groupLevels.toMutableList()
        if (field == null) {
            while (levels.size > index) levels.removeAt(levels.lastIndex)
        } else if (index < levels.size) {
            levels[index] = GroupLevel(field)
        } else {
            levels += GroupLevel(field)
        }
        viewModelScope.launch { appPreferencesRepository.setLibraryGroups(levels) }
    }

    fun onGroupValueSelected(index: Int, value: String?) {
        val levels = uiState.value.groupLevels.toMutableList()
        if (index !in levels.indices) return
        levels[index] = levels[index].copy(value = value)
        viewModelScope.launch { appPreferencesRepository.setLibraryGroups(levels) }
    }

    fun onQueryChanged(query: String) = interaction.update { it.copy(query = query) }

    fun onSearchFieldToggled(field: SearchField) {
        val names = fieldNames.value
        savedState[KEY_SEARCH_FIELDS] = ArrayList(if (field.name in names) names - field.name else names + field.name)
    }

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

    fun onSelectAll() {
        val shown = uiState.value.books.map { it.id }.toSet()
        interaction.update { it.copy(selectedIds = shown) }
    }

    // All of them become favorites, unless they all are already, which takes the heart away.
    fun onFavoriteSelectedToggled() {
        val state = uiState.value
        val chosen = state.books.filter { it.id in state.selectedIds }
        if (chosen.isEmpty()) return
        val favorite = !chosen.all { it.isFavorite }
        viewModelScope.launch { bookRepository.setFavorite(chosen.map { it.id }.toSet(), favorite) }
    }

    fun onRateSelected(rating: Int?) {
        val ids = uiState.value.selectedIds
        if (ids.isEmpty()) return
        viewModelScope.launch { bookRepository.setRating(ids, rating) }
    }

    fun onStatusSelected(choice: StatusChoice) {
        val ids = uiState.value.selectedIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val status = when (choice) {
                StatusChoice.AUTO -> return@launch bookRepository.setReadingStatusAuto(ids)
                StatusChoice.NOT_STARTED -> BookStatus.NOT_STARTED
                StatusChoice.READING -> BookStatus.READING
                StatusChoice.FINISHED -> BookStatus.FINISHED
            }
            val before = bookRepository.setReadingStatus(ids, status)
            // Starting over loses the place in the book, so it can be undone.
            if (status == BookStatus.NOT_STARTED) interaction.update { it.copy(resetStates = before) }
        }
    }

    fun onUndoReset(states: List<ReadingSnapshot>) {
        forgetReset(states)
        viewModelScope.launch { bookRepository.restoreReadingStates(states) }
    }

    fun onUndoResetExpired(states: List<ReadingSnapshot>) = forgetReset(states)

    private fun forgetReset(states: List<ReadingSnapshot>) = interaction.update {
        if (it.resetStates == states) it.copy(resetStates = emptyList()) else it
    }

    fun onFilesPicked(uris: List<String>) = importRepository.importFiles(uris)

    fun onFolderPicked(treeUri: String) = importRepository.addFolder(treeUri)

    fun onImportSummaryShown() = importRepository.consumeSummary()

    private fun forgetRemoval(ids: Set<Long>) = interaction.update {
        if (it.removedIds == ids) it.copy(removedIds = emptySet()) else it
    }

    private companion object {
        const val KEY_SEARCH_FIELDS = "search_fields"
    }
}
