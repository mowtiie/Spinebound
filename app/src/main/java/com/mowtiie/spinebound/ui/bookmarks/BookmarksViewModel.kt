package com.mowtiie.spinebound.ui.bookmarks

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mowtiie.spinebound.core.DefaultDispatcher
import com.mowtiie.spinebound.core.STOP_TIMEOUT_MILLIS
import com.mowtiie.spinebound.data.repository.BookRepository
import com.mowtiie.spinebound.data.repository.BookmarkRepository
import com.mowtiie.spinebound.domain.model.Bookmark
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val NO_BOOK = -1L

@HiltViewModel
class BookmarksViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val bookRepository: BookRepository,
    private val bookmarkRepository: BookmarkRepository,
    @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher
) : ViewModel() {
    private val removed = MutableStateFlow(emptyList<Bookmark>())

    // What the reader chose to see, kept with the screen's saved state.
    private data class View(
        val selectedId: Long,
        val query: String,
        val bookSort: BookmarkBookSort,
        val bookmarkSort: BookmarkSort
    )

    private val view = combine(
        savedState.getStateFlow(KEY_SELECTED, NO_BOOK),
        savedState.getStateFlow(KEY_QUERY, ""),
        savedState.getStateFlow(KEY_BOOK_SORT, BookmarkBookSort.RECENT.name),
        savedState.getStateFlow(KEY_BOOKMARK_SORT, BookmarkSort.READING_ORDER.name)
    ) { selected, query, bookSort, bookmarkSort ->
        View(
            selectedId = selected,
            query = query,
            bookSort = BookmarkBookSort.entries.firstOrNull { it.name == bookSort } ?: BookmarkBookSort.RECENT,
            bookmarkSort = BookmarkSort.entries.firstOrNull { it.name == bookmarkSort } ?: BookmarkSort.READING_ORDER
        )
    }

    val uiState: StateFlow<BookmarksUiState> = combine(
        bookRepository.observeBooks(),
        bookmarkRepository.observeAll(),
        removed,
        view
    ) { books, bookmarks, removed, view ->
        val byBook = bookmarks.groupBy { it.bookId }
        val all = books
            .filter { it.id in byBook }
            .map { book -> BookBookmarks(book, byBook.getValue(book.id)) }
        val selected = all.firstOrNull { it.book.id == view.selectedId }
        BookmarksUiState(
            isLoading = false,
            books = all.mapNotNull { it.narrowedTo(view.query) }.sortedBy(view.bookSort),
            hasBookmarks = all.isNotEmpty(),
            selectedBook = selected?.book,
            selectedBookmarks = selected?.narrowedTo(view.query)?.bookmarks.orEmpty().sortedBy(view.bookmarkSort),
            query = view.query,
            bookSort = view.bookSort,
            bookmarkSort = view.bookmarkSort,
            removed = removed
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

    fun onDelete(bookmark: Bookmark) {
        // Several quick deletions can all be undone together.
        removed.value += bookmark
        viewModelScope.launch { bookmarkRepository.delete(listOf(bookmark)) }
    }

    fun onUndo(bookmarks: List<Bookmark>) {
        removed.value -= bookmarks.toSet()
        viewModelScope.launch { bookmarkRepository.restore(bookmarks) }
    }

    fun onUndoExpired(bookmarks: List<Bookmark>) {
        removed.value -= bookmarks.toSet()
    }

    private companion object {
        const val KEY_SELECTED = "selected_book"
        const val KEY_QUERY = "query"
        const val KEY_BOOK_SORT = "book_sort"
        const val KEY_BOOKMARK_SORT = "bookmark_sort"
    }
}
