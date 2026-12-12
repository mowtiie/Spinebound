package com.mowtiie.spinebound.ui.bookmarks

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mowtiie.spinebound.core.DefaultDispatcher
import com.mowtiie.spinebound.core.STOP_TIMEOUT_MILLIS
import com.mowtiie.spinebound.data.backup.BackupFiles
import com.mowtiie.spinebound.data.repository.BookRepository
import com.mowtiie.spinebound.data.repository.BookmarkRepository
import com.mowtiie.spinebound.data.repository.HighlightRepository
import com.mowtiie.spinebound.domain.model.Bookmark
import com.mowtiie.spinebound.domain.model.Highlight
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

private const val NO_BOOK = -1L

@HiltViewModel
class BookmarksViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val bookRepository: BookRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val highlightRepository: HighlightRepository,
    private val files: BackupFiles,
    @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher
) : ViewModel() {
    private val removed = MutableStateFlow(RemovedMarks())
    private val notesSaved = MutableStateFlow<Boolean?>(null)

    // What the reader chose to see, kept with the screen's saved state.
    private data class View(
        val selectedId: Long,
        val query: String,
        val bookSort: BookmarkBookSort,
        val bookmarkSort: BookmarkSort,
        val filters: Set<MarkFilter>
    )

    private val view = combine(
        savedState.getStateFlow(KEY_SELECTED, NO_BOOK),
        savedState.getStateFlow(KEY_QUERY, ""),
        savedState.getStateFlow(KEY_BOOK_SORT, BookmarkBookSort.RECENT.name),
        savedState.getStateFlow(KEY_BOOKMARK_SORT, BookmarkSort.READING_ORDER.name),
        savedState.getStateFlow(KEY_FILTERS, "")
    ) { selected, query, bookSort, bookmarkSort, filters ->
        View(
            selectedId = selected,
            query = query,
            bookSort = BookmarkBookSort.entries.firstOrNull { it.name == bookSort } ?: BookmarkBookSort.RECENT,
            bookmarkSort = BookmarkSort.entries.firstOrNull { it.name == bookmarkSort } ?: BookmarkSort.READING_ORDER,
            filters = filtersFrom(filters)
        )
    }

    val uiState: StateFlow<BookmarksUiState> = combine(
        bookRepository.observeBooks(),
        combine(bookmarkRepository.observeAll(), highlightRepository.observeAll()) { b, h -> b to h },
        removed,
        view,
        notesSaved
    ) { books, (bookmarks, highlights), removed, view, saved ->
        val bookmarksByBook = bookmarks.groupBy { it.bookId }
        val highlightsByBook = highlights.groupBy { it.bookId }
        val all = books
            .filter { it.id in bookmarksByBook || it.id in highlightsByBook }
            .map { book ->
                BookBookmarks(book, bookmarksByBook[book.id].orEmpty(), highlightsByBook[book.id].orEmpty())
            }
        val selected = all.firstOrNull { it.book.id == view.selectedId }
        val selectedShown = selected?.filteredBy(view.filters)?.narrowedTo(view.query)
        BookmarksUiState(
            isLoading = false,
            books = all.mapNotNull { it.filteredBy(view.filters)?.narrowedTo(view.query) }.sortedBy(view.bookSort),
            hasBookmarks = all.isNotEmpty(),
            selectedBook = selected?.book,
            selectedBookmarks = selectedShown?.bookmarks.orEmpty().sortedBy(view.bookmarkSort),
            selectedHighlights = selectedShown?.highlights.orEmpty().highlightsSortedBy(view.bookmarkSort),
            query = view.query,
            bookSort = view.bookSort,
            bookmarkSort = view.bookmarkSort,
            filters = view.filters,
            removed = removed,
            areNotesSaved = saved
        )
    }.flowOn(
        dispatcher
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), BookmarksUiState())

    fun onBookSelected(id: Long) {
        savedState[KEY_SELECTED] = id
    }

    fun onBackToBooks() {
        savedState[KEY_SELECTED] = NO_BOOK
    }

    fun onQueryChanged(query: String) {
        savedState[KEY_QUERY] = query
    }

    fun onBookSortSelected(sort: BookmarkBookSort) {
        savedState[KEY_BOOK_SORT] = sort.name
    }

    fun onBookmarkSortSelected(sort: BookmarkSort) {
        savedState[KEY_BOOKMARK_SORT] = sort.name
    }

    fun onFilterToggled(filter: MarkFilter) {
        val chosen = filtersFrom(savedState[KEY_FILTERS] ?: "")
        savedState[KEY_FILTERS] = (if (filter in chosen) chosen - filter else chosen + filter).joinToString(",")
    }

    fun onFiltersCleared() {
        savedState[KEY_FILTERS] = ""
    }

    fun onSaveNotes(uri: String, notes: String) {
        viewModelScope.launch { notesSaved.value = files.write(uri, notes) }
    }

    fun onNotesNoticeShown() {
        notesSaved.value = null
    }

    fun onDelete(bookmark: Bookmark) {
        // Several quick deletions can all be undone together.
        removed.update { it.copy(bookmarks = it.bookmarks + bookmark) }
        viewModelScope.launch { bookmarkRepository.delete(listOf(bookmark)) }
    }

    fun onDeleteHighlight(highlight: Highlight) {
        removed.update { it.copy(highlights = it.highlights + highlight) }
        viewModelScope.launch { highlightRepository.delete(listOf(highlight)) }
    }

    fun onUndo(marks: RemovedMarks) {
        removed.update {
            RemovedMarks(it.bookmarks - marks.bookmarks.toSet(), it.highlights - marks.highlights.toSet())
        }
        viewModelScope.launch {
            bookmarkRepository.restore(marks.bookmarks)
            highlightRepository.restore(marks.highlights)
        }
    }

    fun onUndoExpired(marks: RemovedMarks) {
        removed.update {
            RemovedMarks(it.bookmarks - marks.bookmarks.toSet(), it.highlights - marks.highlights.toSet())
        }
    }

    private companion object {
        const val KEY_SELECTED = "selected_book"
        const val KEY_QUERY = "query"
        const val KEY_BOOK_SORT = "book_sort"
        const val KEY_BOOKMARK_SORT = "bookmark_sort"
        const val KEY_FILTERS = "filters"

        fun filtersFrom(saved: String): Set<MarkFilter> =
            saved.split(",").mapNotNull { name -> MarkFilter.entries.firstOrNull { it.name == name } }.toSet()
    }
}
