package com.mowtiie.spinebound.ui.bookmarks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mowtiie.spinebound.core.STOP_TIMEOUT_MILLIS
import com.mowtiie.spinebound.data.repository.BookRepository
import com.mowtiie.spinebound.data.repository.BookmarkRepository
import com.mowtiie.spinebound.domain.model.Bookmark
import com.mowtiie.spinebound.domain.model.READING_ORDER
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class BookmarksViewModel @Inject constructor(
    private val bookRepository: BookRepository,
    private val bookmarkRepository: BookmarkRepository
) : ViewModel() {
    private val removed = MutableStateFlow(emptyList<Bookmark>())

    val uiState: StateFlow<BookmarksUiState> = combine(
        bookRepository.observeBooks(),
        bookmarkRepository.observeAll(),
        removed
    ) { books, bookmarks, removed ->
        val byBook = bookmarks.groupBy { it.bookId }
        val groups = books
            .filter { it.id in byBook }
            .map { book -> BookBookmarks(book, byBook.getValue(book.id).sortedWith(READING_ORDER)) }
            .sortedByDescending { group -> group.bookmarks.maxOf { it.createdAt } }
        BookmarksUiState(isLoading = false, groups = groups, removed = removed)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), BookmarksUiState())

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
}
