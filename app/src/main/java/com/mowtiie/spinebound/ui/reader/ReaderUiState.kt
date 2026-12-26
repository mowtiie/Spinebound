package com.mowtiie.spinebound.ui.reader

import com.mowtiie.spinebound.data.readaloud.ReadAloudState
import com.mowtiie.spinebound.data.repository.RelocateResult
import com.mowtiie.spinebound.domain.model.Bookmark
import com.mowtiie.spinebound.domain.model.ContentsTab
import com.mowtiie.spinebound.domain.model.DEFAULT_AUTO_SCROLL_SPEED
import com.mowtiie.spinebound.domain.model.DEFAULT_READ_ALOUD_PITCH
import com.mowtiie.spinebound.domain.model.DEFAULT_READ_ALOUD_SPEED
import com.mowtiie.spinebound.domain.model.DEFAULT_TOOLBAR
import com.mowtiie.spinebound.domain.model.Highlight
import com.mowtiie.spinebound.domain.model.ReaderAction
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.SavedLook
import com.mowtiie.spinebound.domain.model.TocEntry
import com.mowtiie.spinebound.domain.model.ToolbarItem
import org.readium.r2.shared.publication.Locator

enum class ReaderStatus { LOADING, READING, MISSING, UNREADABLE, GONE }

// What the reader can take back after marking or unmarking a passage.
data class ChapterPage(val page: Int, val pageCount: Int)

// What just happened to the looks, with what it takes to undo it.
sealed interface LookNotice {
    data class Applied(val previous: ReaderSettings) : LookNotice

    data class Deleted(val look: SavedLook, val index: Int) : LookNotice
}

sealed interface HighlightNotice {
    data class Added(val highlightId: Long) : HighlightNotice

    data class Removed(val highlight: Highlight) : HighlightNotice
}

// Something the navigator has to do once. id tells two identical requests apart.
sealed interface ReaderCommand {
    val id: Long

    // toContainingPage goes to the page holding the spot, which may not be the nearest page start.
    data class GoTo(override val id: Long, val locator: Locator, val toContainingPage: Boolean = false) : ReaderCommand

    data class NextPage(override val id: Long) : ReaderCommand

    data class PreviousPage(override val id: Long) : ReaderCommand

    // The page says which words are at its top, and reading aloud starts there.
    data class ReadAloud(override val id: Long) : ReaderCommand
}

data class AutoScrollState(val isPaused: Boolean = false)

data class ReaderUiState(
    val status: ReaderStatus = ReaderStatus.LOADING,
    val sessionId: String? = null,
    // False until the navigator has put the first page on screen, which can take long for a huge chapter.
    val isPageDrawn: Boolean = false,
    // Taps on the page so far, for what comes back into view when the page is touched.
    val pageTaps: Int = 0,
    val isFixedLayout: Boolean = false,
    val isSearchable: Boolean = false,
    val search: SearchState = SearchState(),
    // The match just gone to, which is marked on the page for a moment.
    val highlight: Locator? = null,
    val bookTitle: String = "",
    val bookAuthor: String? = null,
    val chapterTitle: String? = null,
    val progression: Float = 0f,
    // Where the slider is while it is being dragged.
    val sliderProgression: Float? = null,
    val contents: List<TocEntry> = emptyList(),
    val currentChapter: Int? = null,
    val isContentsOpen: Boolean = false,
    val contentsTab: ContentsTab = ContentsTab.CHAPTERS,
    val reversedContentsTabs: Set<ContentsTab> = emptySet(),
    // What each tab of the contents sheet is narrowed to.
    val chaptersQuery: String = "",
    val bookmarksQuery: String = "",
    val highlightsQuery: String = "",
    val bookmarks: List<Bookmark> = emptyList(),
    val highlights: List<Highlight> = emptyList(),
    // The highlight whose sheet is open.
    val openHighlightId: Long? = null,
    // Opened to write a note, so the note field takes the keyboard. Cleared once it has.
    val focusesHighlightNote: Boolean = false,
    val highlightNotice: HighlightNotice? = null,
    val lookNotice: LookNotice? = null,
    // Null where the chapter has no pages to count: scrolling, and pages the book draws itself.
    val chapterPage: ChapterPage? = null,
    // The brightness under the finger, while the left edge is being swiped.
    val brightnessDrag: Float? = null,
    // The bookmarks on the screen being shown.
    val pageBookmarks: List<Bookmark> = emptyList(),
    // Asking for an optional note before the page is bookmarked.
    val isBookmarkNoteOpen: Boolean = false,
    // Just deleted, and still able to be put back.
    val removedBookmarks: List<Bookmark> = emptyList(),
    val areControlsVisible: Boolean = false,
    // With a screen reader the controls stay, since the page cannot be tapped to bring them back.
    val isScreenReaderOn: Boolean = false,
    val canJumpBack: Boolean = false,
    // Counts the jumps, so that each one gets the full time to be undone.
    val jumpCount: Int = 0,
    val command: ReaderCommand? = null,
    val keepScreenOn: Boolean = false,
    val volumeUpAction: ReaderAction = ReaderAction.NOTHING,
    val volumeDownAction: ReaderAction = ReaderAction.NOTHING,
    val swipeUpAction: ReaderAction = ReaderAction.NOTHING,
    val swipeDownAction: ReaderAction = ReaderAction.NOTHING,
    // Null while the page is not scrolling by itself.
    val autoScroll: AutoScrollState? = null,
    val autoScrollSpeed: Int = DEFAULT_AUTO_SCROLL_SPEED,
    // Null while this book is not being read aloud. One with an error says why it stopped, or never started.
    val speech: ReadAloudState? = null,
    // False once the reader has turned away from the sentence being spoken.
    val isFollowingSpeech: Boolean = true,
    val readAloudSpeed: Float = DEFAULT_READ_ALOUD_SPEED,
    val readAloudPitch: Float = DEFAULT_READ_ALOUD_PITCH,
    val readAloudVoices: Map<String, String> = emptyMap(),
    val isVoiceSettingsOpen: Boolean = false,
    val toolbarItems: List<ToolbarItem> = DEFAULT_TOOLBAR,
    // Tells the reader that auto-scroll needs scrolled pages.
    val showAutoScrollNotice: Boolean = false,
    val settings: ReaderSettings = ReaderSettings(),
    val isSettingsOpen: Boolean = false,
    // Tells the reader that publisher styles were switched off for them.
    val showPublisherStylesNotice: Boolean = false,
    // Tells the reader that this book opened in scrolling mode because of its very long chapters.
    val showLongChaptersNotice: Boolean = false,
    // A book with a very long chapter opens scrolled. What the reader picks in the sheet for such a book lasts
    // until the reader is closed; neither is saved as the reading mode setting.
    val hasVeryLongChapter: Boolean = false,
    val isLongChaptersNoticeGiven: Boolean = false,
    val readingModeOverride: ReadingMode? = null,
    val locateResult: RelocateResult? = null
) {
    val showsControls: Boolean get() = areControlsVisible || isScreenReaderOn

    val isReadingAloud: Boolean get() = speech != null && speech.error == null

    // The two would talk over each other, and fixed pages have no text to speak.
    val canReadAloud: Boolean get() = !isFixedLayout && !isScreenReaderOn
}
