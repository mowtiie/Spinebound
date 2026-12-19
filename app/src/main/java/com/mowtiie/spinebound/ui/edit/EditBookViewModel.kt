package com.mowtiie.spinebound.ui.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mowtiie.spinebound.data.repository.BookRepository
import com.mowtiie.spinebound.domain.model.CoverChange
import com.mowtiie.spinebound.domain.model.CoverProvider
import com.mowtiie.spinebound.domain.model.CoverQuery
import com.mowtiie.spinebound.domain.model.Isbn
import com.mowtiie.spinebound.domain.model.OnlineCoverResult
import com.mowtiie.spinebound.domain.model.fields
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Read once: what is on the screen is what the reader is changing, not what the library holds meanwhile.
@HiltViewModel(assistedFactory = EditBookViewModel.Factory::class)
class EditBookViewModel @AssistedInject constructor(
    @Assisted private val bookId: Long,
    private val bookRepository: BookRepository
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(bookId: Long): EditBookViewModel
    }

    private val mutableUiState = MutableStateFlow(EditBookUiState())
    val uiState: StateFlow<EditBookUiState> = mutableUiState.asStateFlow()

    init {
        viewModelScope.launch {
            val book = bookRepository.observeBook(bookId).first()
            mutableUiState.value = if (book == null) {
                EditBookUiState(isLoading = false)
            } else {
                val initial = book.fields.toForm()
                EditBookUiState(
                    isLoading = false,
                    book = book,
                    form = initial,
                    initial = initial,
                    original = book.original?.toForm() ?: initial
                )
            }
        }
    }

    fun onFormChange(form: EditForm) {
        mutableUiState.update { it.copy(form = form) }
    }

    fun onCoverPicked(source: String) {
        mutableUiState.update { it.copy(coverChange = CoverChange.Replace(source)) }
    }

    // A picture only just chosen is dropped; one saved earlier is put back to the book's own on saving.
    fun onCoverRestored() {
        mutableUiState.update {
            it.copy(coverChange = if (it.book?.hasCustomCover == true) CoverChange.Restore else CoverChange.Keep)
        }
    }

    fun onRestoreAll() {
        mutableUiState.update {
            it.copy(
                form = it.original,
                coverChange = if (it.book?.hasCustomCover == true) CoverChange.Restore else CoverChange.Keep
            )
        }
    }

    fun onSaveClick() {
        val state = mutableUiState.value
        val book = state.book
        if (book == null || !state.canSave) return
        mutableUiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val isSaved = bookRepository.saveEdits(bookId, state.form.toFields(book.fields), state.coverChange)
            mutableUiState.update {
                it.copy(
                    isSaving = false,
                    isSaved = isSaved,
                    saveFailure = when {
                        isSaved -> null
                        state.coverChange is CoverChange.Replace -> SaveFailure.COVER
                        else -> SaveFailure.OTHER
                    }
                )
            }
        }
    }

    // Looks for a cover from what the form holds, which may be an ISBN or a title the reader has just typed.
    fun onFindCoverClick(provider: CoverProvider) {
        val state = mutableUiState.value
        if (!state.canFindCover) return
        val query = CoverQuery(
            isbn = Isbn.normalize(state.form.isbn),
            title = state.form.title.trim(),
            author = splitNames(state.form.authors).firstOrNull()
        )
        find(provider) { bookRepository.findOnlineCover(provider, query) }
    }

    fun onCoverLinkEntered(link: String) {
        if (mutableUiState.value.isFindingCover) return
        find(provider = null) { bookRepository.findCoverFromLink(link) }
    }

    private fun find(provider: CoverProvider?, lookup: suspend () -> OnlineCoverResult) {
        mutableUiState.update { it.copy(isFindingCover = true, findProvider = provider) }
        viewModelScope.launch {
            val result = lookup()
            mutableUiState.update {
                when (result) {
                    is OnlineCoverResult.Found ->
                        it.copy(isFindingCover = false, coverChange = CoverChange.Replace(result.source))

                    OnlineCoverResult.NotFound -> it.copy(
                        isFindingCover = false,
                        findFailure = if (provider == null) FindFailure.LINK else FindFailure.NOT_FOUND
                    )

                    OnlineCoverResult.Failed -> it.copy(
                        isFindingCover = false,
                        findFailure = if (provider == null) FindFailure.LINK else FindFailure.UNREACHABLE
                    )
                }
            }
        }
    }

    fun onFindFailureShown() {
        mutableUiState.update { it.copy(findFailure = null) }
    }

    fun onDiscardRequested() {
        mutableUiState.update { it.copy(isConfirmingDiscard = true) }
    }

    fun onDiscardDismissed() {
        mutableUiState.update { it.copy(isConfirmingDiscard = false) }
    }

    fun onSaveFailureShown() {
        mutableUiState.update { it.copy(saveFailure = null) }
    }
}
