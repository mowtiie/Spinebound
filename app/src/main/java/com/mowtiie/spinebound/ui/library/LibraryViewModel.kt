package com.mowtiie.spinebound.ui.library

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
import com.mowtiie.spinebound.domain.model.ProgressStyle
import com.mowtiie.spinebound.domain.model.ReadingSnapshot
import com.mowtiie.spinebound.domain.model.SortDirection
import com.mowtiie.spinebound.domain.narrowedBy
import com.mowtiie.spinebound.domain.statusFilters
import com.mowtiie.spinebound.domain.withoutHidden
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
        val resetStates: List<ReadingSnapshot> = emptyList(),
        val isRefreshing: Boolean = false,
        // A refresh that found nothing, to be said once.
        val isUpToDate: Boolean = false
    )

    private val interaction = MutableStateFlow(Interaction())

    val uiState: StateFlow<LibraryUiState> = combine(
        bookRepository.observeBooks(),
        appPreferencesRepository.settings,
        interaction,
        importRepository.state
    ) { all, settings, interaction, importState ->
        // Hidden books keep their records, and are back as soon as their files are.
        val books = all.withoutHidden(settings)
        val sorted = books.sortedFor(settings.librarySort, settings.librarySortDirection)
        // Hidden missing books cannot be asked for either.
        val availableFilters = BookStatus.entries.filterNot {
            it == BookStatus.MISSING && settings.missingBooksBehavior == MissingBooksBehavior.REMOVE
        }
        val libraryFilters = settings.statusFilters()
        val groupLevel = settings.libraryGroup
        val isNarrowed = libraryFilters.isNotEmpty() || settings.libraryFavoritesOnly || groupLevel != null ||
            interaction.query.isNotBlank()
        val shown = sorted.narrowedBy(settings)
        LibraryUiState(
            isLoading = false,
            books = shown,
            shelf = shelfOf(shown, groupLevel),
            groupLevel = groupLevel,
            groupValues = GroupField.entries.associateWith { books.valuesFor(it) },
            isLibraryEmpty = books.isEmpty(),
            libraryFilters = libraryFilters,
            libraryFavoritesOnly = settings.libraryFavoritesOnly,
            sort = settings.librarySort,
            sortDirection = settings.librarySortDirection,
            layout = settings.libraryLayout,
            progressStyle = settings.progressStyle,
            progressOnlyReading = settings.progressOnlyReading,
            // Nothing is looked for, or listed, until there is something to look for.
            searchResults = if (interaction.query.isBlank()) {
                emptyList()
            } else {
                sorted.matching(interaction.query)
            },
            availableFilters = availableFilters,
            // Only books on the shelf can stay selected, so a filter change never acts on hidden ones.
            selectedIds = interaction.selectedIds.intersect(shown.map { it.id }.toSet()),
            removedIds = interaction.removedIds,
            resetStates = interaction.resetStates,
            importState = importState,
            isRefreshing = interaction.isRefreshing,
            isUpToDate = interaction.isUpToDate,
            // Only on the whole library: with a filter, grouping, search or selection it would show books the
            // shelf below leaves out.
            continueReading = if (
                settings.continueReadingCarousel && !isNarrowed && interaction.selectedIds.isEmpty()
            ) {
                books.continueReading()
            } else {
                emptyList()
            }
        )
    }.flowOn(dispatcher).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), LibraryUiState())

    fun onSortSelected(sort: BookSort) {
        viewModelScope.launch { appPreferencesRepository.setLibrarySort(sort) }
    }

    fun onSortDirectionSelected(direction: SortDirection) {
        viewModelScope.launch { appPreferencesRepository.setLibrarySortDirection(direction) }
    }

    fun onProgressStyleSelected(style: ProgressStyle) {
        viewModelScope.launch { appPreferencesRepository.setProgressStyle(style) }
    }

    fun onProgressOnlyReadingChanged(onlyReading: Boolean) {
        viewModelScope.launch { appPreferencesRepository.setProgressOnlyReading(onlyReading) }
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
            // Only the value chosen goes; how the books are grouped is not a filter.
            appPreferencesRepository.setLibraryGroup(uiState.value.groupLevel?.copy(value = null))
        }
    }

    // A field starts with a section for each of its values; None takes the grouping away.
    fun onGroupFieldSelected(field: GroupField?) {
        viewModelScope.launch { appPreferencesRepository.setLibraryGroup(field?.let { GroupLevel(it) }) }
    }

    fun onGroupValueSelected(value: String?) {
        val field = uiState.value.groupLevel?.field ?: return
        viewModelScope.launch { appPreferencesRepository.setLibraryGroup(GroupLevel(field, value)) }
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

    // Looks in the watched folders again, for the reader who pulls the shelf down.
    fun onRefresh() {
        if (interaction.value.isRefreshing) return
        interaction.update { it.copy(isRefreshing = true) }
        // A summary left over from elsewhere is not what this scan found.
        importRepository.consumeSummary()
        viewModelScope.launch {
            importRepository.scanNow()
            val summary = importRepository.state.value.summary
            val foundNothing = summary == null || summary.isEmpty
            // What a scan found is announced with the other import results, so only silence is said here.
            if (foundNothing) importRepository.consumeSummary()
            interaction.update { it.copy(isRefreshing = false, isUpToDate = foundNothing) }
        }
    }

    fun onUpToDateShown() = interaction.update { it.copy(isUpToDate = false) }

    private fun forgetRemoval(ids: Set<Long>) = interaction.update {
        if (it.removedIds == ids) it.copy(removedIds = emptySet()) else it
    }

    private companion object {
    }
}
