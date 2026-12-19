package com.mowtiie.spinebound.ui.details

import com.mowtiie.spinebound.data.repository.RelocateResult
import com.mowtiie.spinebound.domain.model.Book

data class BookDetailsUiState(
    val isLoading: Boolean = true,
    val book: Book? = null,
    val location: String = "",
    val locateResult: RelocateResult? = null,
    // The cover is being viewed full screen.
    val isCoverOpen: Boolean = false,
    // A sharper copy read from the book; until it arrives, or if there is none, the stored cover is shown.
    val fullCover: ByteArray? = null,
    // Whether saving the cover as a picture worked; said once.
    val coverSaveResult: Boolean? = null
) {
    // The book was removed, so the screen should close.
    val isGone: Boolean get() = !isLoading && book == null
}
