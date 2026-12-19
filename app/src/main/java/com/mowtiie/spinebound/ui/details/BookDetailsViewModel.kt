package com.mowtiie.spinebound.ui.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mowtiie.spinebound.core.STOP_TIMEOUT_MILLIS
import com.mowtiie.spinebound.data.repository.BookRepository
import com.mowtiie.spinebound.data.repository.RelocateResult
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// The book is passed in rather than read from the route, so the same screen can be a pane beside the library.
@HiltViewModel(assistedFactory = BookDetailsViewModel.Factory::class)
class BookDetailsViewModel @AssistedInject constructor(
    @Assisted private val bookId: Long,
    private val bookRepository: BookRepository
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(bookId: Long): BookDetailsViewModel
    }

    private val locateResult = MutableStateFlow<RelocateResult?>(null)

    private data class CoverView(val isOpen: Boolean = false, val sharp: ByteArray? = null)

    private val coverView = MutableStateFlow(CoverView())
    private var coverJob: Job? = null
    private val coverSaveResult = MutableStateFlow<Boolean?>(null)

    val uiState: StateFlow<BookDetailsUiState> = combine(
        bookRepository.observeBook(bookId),
        locateResult,
        coverView,
        coverSaveResult
    ) { book, result, cover, saveResult ->
        BookDetailsUiState(
            isLoading = false,
            book = book,
            location = book?.let { bookRepository.displayLocation(it.uri) }.orEmpty(),
            locateResult = result,
            isCoverOpen = cover.isOpen,
            fullCover = cover.sharp,
            coverSaveResult = saveResult
        )
    }.stateIn(
        viewModelScope,
        // Forgotten once nobody is looking: the model outlives its pane, and a removed book can come back.
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS, replayExpirationMillis = 0),
        BookDetailsUiState()
    )

    fun onFinishedToggled() {
        val book = uiState.value.book ?: return
        viewModelScope.launch { bookRepository.setFinished(setOf(bookId), !book.isFinished) }
    }

    fun onFavoriteToggled() {
        val book = uiState.value.book ?: return
        viewModelScope.launch { bookRepository.setFavorite(setOf(bookId), !book.isFavorite) }
    }

    fun onRatingSelected(rating: Int?) {
        viewModelScope.launch { bookRepository.setRating(setOf(bookId), rating) }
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

    fun onCoverOpened() {
        if (coverView.value.isOpen) return
        coverView.value = CoverView(isOpen = true)
        coverJob = viewModelScope.launch {
            val sharp = bookRepository.loadFullCover(bookId)
            // Closed again meanwhile, or no better copy: nothing to put in.
            if (sharp != null) coverView.update { if (it.isOpen) it.copy(sharp = sharp) else it }
        }
    }

    fun onCoverClosed() {
        coverJob?.cancel()
        coverView.value = CoverView()
    }

    fun onCoverSaveClick() {
        viewModelScope.launch { coverSaveResult.value = bookRepository.saveCoverImage(bookId) }
    }

    fun onCoverSaveResultShown() {
        coverSaveResult.value = null
    }

    fun onLocateResultShown() {
        locateResult.value = null
    }
}
