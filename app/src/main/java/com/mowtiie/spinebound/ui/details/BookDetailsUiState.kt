package com.mowtiie.spinebound.ui.details

import com.mowtiie.spinebound.data.repository.RelocateResult
import com.mowtiie.spinebound.domain.model.Book

data class BookDetailsUiState(
    val isLoading: Boolean = true,
    val book: Book? = null,
    val location: String = "",
    val locateResult: RelocateResult? = null
) {
    // The book was removed, so the screen should close.
    val isGone: Boolean get() = !isLoading && book == null
}
