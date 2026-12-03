package com.mowtiie.spinebound.ui.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mowtiie.spinebound.core.STOP_TIMEOUT_MILLIS
import com.mowtiie.spinebound.data.repository.BookRepository
import com.mowtiie.spinebound.data.repository.RelocateResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class BookDetailsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val bookRepository: BookRepository
) : ViewModel() {
    // Read by key rather than toRoute(), which needs an Android Bundle and so cannot run in JVM tests.
    private val bookId: Long = checkNotNull(savedStateHandle[KEY_BOOK_ID])
    private val locateResult = MutableStateFlow<RelocateResult?>(null)

    val uiState: StateFlow<BookDetailsUiState> = combine(
        bookRepository.observeBook(bookId),
        locateResult
    ) { book, result ->
        BookDetailsUiState(
            isLoading = false,
            book = book,
            location = book?.let { bookRepository.displayLocation(it.uri) }.orEmpty(),
            locateResult = result
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), BookDetailsUiState())

    fun onFinishedToggled() {
        val book = uiState.value.book ?: return
        viewModelScope.launch { bookRepository.setFinished(setOf(bookId), !book.isFinished) }
    }

    fun onRemoveConfirmed() {
        viewModelScope.launch {
            bookRepository.remove(setOf(bookId))
            // Confirmed in a dialog, so there is no Undo to wait for.
            bookRepository.purgeRemoved(setOf(bookId))
        }
    }

    fun onFileLocated(uri: String) {
        viewModelScope.launch { locateResult.value = bookRepository.relocate(bookId, uri) }
    }

    fun onLocateResultShown() {
        locateResult.value = null
    }

    companion object {
        // Must match the property name in the BookDetails route.
        const val KEY_BOOK_ID = "bookId"
    }
}
