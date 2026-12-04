package com.mowtiie.spinebound.ui.reader

import com.mowtiie.spinebound.data.repository.RelocateResult
import com.mowtiie.spinebound.domain.model.TocEntry
import org.readium.r2.shared.publication.Locator

enum class ReaderStatus { LOADING, READING, MISSING, UNREADABLE, GONE }

// Something the navigator has to do once. id tells two identical requests apart.
sealed interface ReaderCommand {
    val id: Long

    data class GoTo(override val id: Long, val locator: Locator) : ReaderCommand

    data class NextPage(override val id: Long) : ReaderCommand

    data class PreviousPage(override val id: Long) : ReaderCommand
}

data class ReaderUiState(
    val status: ReaderStatus = ReaderStatus.LOADING,
    val sessionId: String? = null,
    val bookTitle: String = "",
    val chapterTitle: String? = null,
    val progression: Float = 0f,
    // Where the slider is while it is being dragged.
    val sliderProgression: Float? = null,
    val contents: List<TocEntry> = emptyList(),
    val currentChapter: Int? = null,
    val isContentsOpen: Boolean = false,
    val areControlsVisible: Boolean = false,
    val canJumpBack: Boolean = false,
    val command: ReaderCommand? = null,
    val keepScreenOn: Boolean = false,
    val volumeKeysTurnPages: Boolean = false,
    val locateResult: RelocateResult? = null
)
