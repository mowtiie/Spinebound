package com.mowtiie.spinebound.ui.reader

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mowtiie.spinebound.core.STOP_TIMEOUT_MILLIS
import com.mowtiie.spinebound.core.Traces
import com.mowtiie.spinebound.data.preferences.AppPreferencesRepository
import com.mowtiie.spinebound.data.preferences.ReaderPreferencesRepository
import com.mowtiie.spinebound.data.readaloud.ReadAloudController
import com.mowtiie.spinebound.data.repository.BookRepository
import com.mowtiie.spinebound.data.repository.BookmarkRepository
import com.mowtiie.spinebound.data.repository.HighlightRepository
import com.mowtiie.spinebound.data.repository.OpenResult
import com.mowtiie.spinebound.data.repository.ReadingRepository
import com.mowtiie.spinebound.data.repository.RelocateResult
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.Bookmark
import com.mowtiie.spinebound.domain.model.ContentsTab
import com.mowtiie.spinebound.domain.model.Highlight
import com.mowtiie.spinebound.domain.model.HighlightColor
import com.mowtiie.spinebound.domain.model.HighlightStyle
import com.mowtiie.spinebound.domain.model.LookStyle
import com.mowtiie.spinebound.domain.model.MIN_BRIGHTNESS
import com.mowtiie.spinebound.domain.model.ReaderAction
import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReaderValue
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.SavedLook
import com.mowtiie.spinebound.domain.model.SearchHit
import com.mowtiie.spinebound.domain.model.SettingsGroup
import com.mowtiie.spinebound.domain.model.SleepTimer
import com.mowtiie.spinebound.domain.model.StatusItem
import com.mowtiie.spinebound.domain.model.TextAlignment
import com.mowtiie.spinebound.domain.model.TocEntry
import com.mowtiie.spinebound.domain.model.anchor
import com.mowtiie.spinebound.domain.model.hasAnchorsIn
import com.mowtiie.spinebound.domain.model.indexOfChapter
import com.mowtiie.spinebound.domain.model.isIn
import com.mowtiie.spinebound.domain.model.isShowing
import com.mowtiie.spinebound.domain.model.style
import com.mowtiie.spinebound.domain.model.withLook
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url

private const val SAVE_INTERVAL_MILLIS = 1_000L

// The end has to stay on screen this long, so passing it or a half laid out chapter does not finish the book.
private const val FINISH_DELAY_MILLIS = 1_000L

// Typing has to pause this long.
private const val SEARCH_DELAY_MILLIS = 500L
private const val HIGHLIGHT_MILLIS = 4_000L

@HiltViewModel
class ReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val readingRepository: ReadingRepository,
    private val bookRepository: BookRepository,
    private val appPreferencesRepository: AppPreferencesRepository,
    private val readerPreferencesRepository: ReaderPreferencesRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val highlightRepository: HighlightRepository,
    private val readAloud: ReadAloudController
) : ViewModel() {
    private val bookId: Long = checkNotNull(savedStateHandle[KEY_BOOK_ID])
    private val savedState = savedStateHandle
    private var page: ShownPage? = null
    private var bookmarkJob: Job? = null
    private var pendingBookmark: PendingBookmark? = null
    private var searchJob: Job? = null
    private var searched = ""
    private var highlightJob: Job? = null
    private val state = MutableStateFlow(ReaderUiState())
    private var settings = AppSettings()
    private var readerSettings = ReaderSettings()
    private val readingMode: ReadingMode
        get() = effectiveReadingMode(state.value, readerSettings)

    // Where the page is, whoever moved it: the place a jump returns to.
    private var shown: Locator? = null
    private var readingOrder: List<Url> = emptyList()

    // The contents entry last gone to by name.
    private var chosenChapter: Int? = null
    private var isAtEnd = false
    private var finishJob: Job? = null
    private var unsaved: Locator? = null
    private var saveJob: Job? = null
    private var jumpOrigin: Locator? = null
    private var seekJob: Job? = null
    private var commandCount = 0L
    private var isFinishReported = false
    private var knownBook: Book? = null
    private var openTrace: Int? = null

    val uiState: StateFlow<ReaderUiState> = combine(
        state,
        appPreferencesRepository.settings,
        readerPreferencesRepository.settings,
        readAloud.state
    ) { current, app, reader, aloud ->
        settings = app
        readerSettings = reader
        current.copy(
            keepScreenOn = app.keepScreenOn,
            volumeUpAction = app.volumeUpAction,
            volumeDownAction = app.volumeDownAction,
            swipeUpAction = app.swipeUpAction,
            swipeDownAction = app.swipeDownAction,
            autoScrollSpeed = app.autoScrollSpeed,
            speech = aloud.takeIf { it.sessionId != null && it.sessionId == current.sessionId },
            readAloudSpeed = app.readAloudSpeed,
            readAloudPitch = app.readAloudPitch,
            readAloudVoices = app.readAloudVoices,
            toolbarItems = app.toolbarItems,
            reversedContentsTabs = app.reversedContentsTabs,
            // Said once, and only when the saved setting would have paged the book.
            showLongChaptersNotice = current.hasVeryLongChapter && !current.isLongChaptersNoticeGiven &&
                current.readingModeOverride == null && reader.readingMode == ReadingMode.PAGINATED,
            settings = reader.copy(readingMode = effectiveReadingMode(current, reader))
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ReaderUiState())

    init {
        open()
        // Reading can end without the reader's doing, and the voice sheet must not stay open unseen.
        viewModelScope.launch {
            readAloud.state.collect {
                if (!isReadingAloud) state.update { current -> current.copy(isVoiceSettingsOpen = false) }
            }
        }
        // Anything that comes over the page ends auto-scroll.
        viewModelScope.launch {
            state.collect { if (it.autoScroll != null && it.isPageCovered) stopAutoScroll() }
        }
        viewModelScope.launch { bookRepository.observeBook(bookId).collect { it?.let(::onBookChanged) } }
        viewModelScope.launch {
            bookmarkRepository.observe(bookId).collect { bookmarks ->
                state.update { it.copy(bookmarks = bookmarks) }
                markPage()
            }
        }
        viewModelScope.launch {
            highlightRepository.observe(bookId).collect { highlights ->
                state.update { it.copy(highlights = highlights) }
            }
        }
    }

    // Details opened over the reader can find the file again or mark the book unfinished.
    private fun onBookChanged(book: Book) {
        val previous = knownBook
        knownBook = book
        state.update { it.copy(bookAuthor = book.author) }
        if (previous == null) return
        // Finishing it again should count again.
        if (previous.isFinished && !book.isFinished) isFinishReported = false
        val isFileChanged = previous.uri != book.uri || (book.isMissing && !previous.isMissing)
        if (isFileChanged && state.value.status == ReaderStatus.READING) reopen()
    }

    // Opening checks the file again, and says so if it is not there.
    private fun reopen() {
        save()
        state.value.sessionId?.let { closeSession(it) }
        state.update { it.copy(status = ReaderStatus.LOADING, sessionId = null, isPageDrawn = false) }
        open()
    }

    private fun open() {
        // From asking for the book until its first page is on screen.
        openTrace = Traces.begin(Traces.OPEN_BOOK)
        viewModelScope.launch {
            when (val result = readingRepository.open(bookId)) {
                is OpenResult.Opened -> {
                    shown = result.position
                    readingOrder = result.readingOrder
                    val chapter = result.position?.let { result.contents.indexOfChapter(it, readingOrder) }
                    state.update {
                        it.copy(
                            status = ReaderStatus.READING,
                            sessionId = result.sessionId,
                            isPageDrawn = false,
                            hasVeryLongChapter = result.hasVeryLongChapter,
                            isFixedLayout = result.isFixedLayout,
                            isSearchable = result.isSearchable,
                            bookTitle = result.title,
                            contents = result.contents,
                            chapterTitle = result.position?.title ?: chapter?.let { i -> result.contents[i].title },
                            progression = result.position.progression(),
                            currentChapter = chapter
                        )
                    }
                    markPage()
                    showRequestedBookmarks()
                    openAtRequestedBookmark()
                    openAtRequestedHighlight()
                }

                OpenResult.Missing -> state.update { it.copy(status = ReaderStatus.MISSING) }

                OpenResult.Unreadable -> state.update { it.copy(status = ReaderStatus.UNREADABLE) }

                OpenResult.Gone -> state.update { it.copy(status = ReaderStatus.GONE) }
            }
        }
    }

    // A navigator re-laying out reports a slightly different spot. Saving that would creep backwards with
    // every rotation, so only places the reader moved to are kept.
    fun onPositionChanged(locator: Locator, byUser: Boolean) {
        // What was measured was the page before; the report for this one follows.
        val isSamePlace =
            locator.href == shown?.href && locator.locations.progression == shown?.locations?.progression
        if (!isSamePlace) page = null
        shown = locator
        val contents = state.value.contents
        val chapter = chapterAt(locator)
        val title = titleAt(locator, chapter, contents)
        state.update { it.copy(chapterTitle = title, progression = locator.progression(), currentChapter = chapter) }
        markPage()
        if (!byUser) return
        if (isReadingAloud) {
            // A page reported again, as on coming back to the screen, is not a move, and must not be saved over
            // the sentence listening had reached.
            if (isSamePlace) return
            stopFollowingSpeech()
            // The place kept is the one being listened to, not the page looked at meanwhile.
            if (isSpeaking) return
        }
        // Saved with the title, which Book details shows beside the progress.
        unsaved = locator.copy(title = title)
        // A pending save picks up the newest position, so continuous reading still saves every interval.
        if (saveJob?.isActive != true) {
            saveJob = viewModelScope.launch {
                delay(SAVE_INTERVAL_MILLIS)
                save()
            }
        }
    }

    fun onStop() {
        onAutoScrollPaused()
        save()
    }

    private fun save() {
        val sessionId = state.value.sessionId ?: return
        val locator = unsaved ?: return
        unsaved = null
        readingRepository.savePosition(bookId, sessionId, locator)
    }

    // Reported with every page the reader moves to.
    fun onEndChanged(atEnd: Boolean) {
        // Looking ahead while listening is not finishing; reading aloud marks the book when it gets there.
        isAtEnd = atEnd && !isSpeaking
        confirmEnd()
    }

    private fun confirmEnd() {
        finishJob?.cancel()
        // Dragging the slider past the end is not reading it.
        if (!isAtEnd || isFinishReported || state.value.sliderProgression != null) return
        finishJob = viewModelScope.launch {
            delay(FINISH_DELAY_MILLIS)
            isFinishReported = true
            readingRepository.markFinished(bookId)
        }
    }

    fun onPageTapped(x: Float, y: Float, isRightToLeft: Boolean, isPageDark: Boolean = false) {
        if (state.value.isSettingsOpen) {
            onSettingsDismissed()
            return
        }
        // A screen reader taps wherever the text it is reading happens to be, which must not turn the page.
        if (state.value.isScreenReaderOn) return
        state.update { it.copy(pageTaps = it.pageTaps + 1) }
        val action = tapAction(x, y, isRightToLeft, settings.tapZones)
        // Scrolled pages have nothing to turn, so a tap there brings up the controls instead.
        perform(if (isScrolling && action.isPageTurn) ReaderAction.CONTROLS else action, isPageDark)
    }

    fun onPageSwiped(up: Boolean, isPageDark: Boolean = false) {
        if (isScrolling || state.value.isScreenReaderOn || state.value.isSettingsOpen) return
        perform(if (up) settings.swipeUpAction else settings.swipeDownAction, isPageDark)
    }

    fun onStatusBarHeld(index: Int, isPageDark: Boolean = false) {
        settings.statusHoldActions.getOrNull(index)?.let { perform(it, isPageDark) }
    }

    fun onVolumeKey(isVolumeDown: Boolean, isRepeat: Boolean = false, isPageDark: Boolean = false) {
        val action = if (isVolumeDown) settings.volumeDownAction else settings.volumeUpAction
        // Holding a key keeps turning pages, but does anything else once.
        if (isRepeat && !action.isPageTurn) return
        perform(action, isPageDark)
    }

    private val isScrolling: Boolean
        get() = readingMode == ReadingMode.SCROLL && !state.value.isFixedLayout

    fun onAutoScrollToggled() {
        val current = state.value
        when {
            current.autoScroll != null -> stopAutoScroll()
            current.isScreenReaderOn || current.isFixedLayout -> Unit
            !isScrolling -> state.update { it.copy(showAutoScrollNotice = true) }
            else -> startAutoScroll()
        }
    }

    fun onAutoScrollNoticeShown() = state.update { it.copy(showAutoScrollNotice = false) }

    fun onAutoScrollModeAccepted() {
        onReadingModeSelected(ReadingMode.SCROLL)
        startAutoScroll()
    }

    fun onAutoScrollPlayPause() = state.update { current ->
        current.copy(autoScroll = current.autoScroll?.let { it.copy(isPaused = !it.isPaused) })
    }

    fun onAutoScrollPaused() = state.update { current ->
        current.copy(autoScroll = current.autoScroll?.copy(isPaused = true))
    }

    fun stopAutoScroll() = state.update { it.copy(autoScroll = null) }

    fun onAutoScrollSpeedChanged(speed: Int) {
        viewModelScope.launch { appPreferencesRepository.setAutoScrollSpeed(speed) }
    }

    private fun startAutoScroll() {
        stopReadAloud()
        state.update {
            it.copy(autoScroll = AutoScrollState(), areControlsVisible = false, isSettingsOpen = false)
        }
    }

    private val isReadingAloud: Boolean get() = readAloud.state.value.isReading(state.value.sessionId)

    private val isSpeaking: Boolean get() = isReadingAloud && readAloud.state.value.isPlaying

    fun onReadAloudClick() {
        if (isReadingAloud) {
            stopReadAloud()
            return
        }
        if (!canReadAloud) return
        stopAutoScroll()
        val id = ++commandCount
        state.update {
            it.copy(command = ReaderCommand.ReadAloud(id), areControlsVisible = false, isSettingsOpen = false)
        }
    }

    // The words at the top of the page, or those the reader chose.
    fun onReadAloudFrom(from: Locator?) {
        val sessionId = state.value.sessionId ?: return
        if (!canReadAloud) return
        stopAutoScroll()
        save()
        state.update { it.copy(isFollowingSpeech = true, areControlsVisible = false) }
        readAloud.start(bookId, sessionId, from)
    }

    private val canReadAloud: Boolean
        get() = state.value.run { status == ReaderStatus.READING && canReadAloud }

    fun stopReadAloud() {
        state.value.sessionId?.let(readAloud::stop)
        state.update { it.copy(isVoiceSettingsOpen = false) }
    }

    fun onReadAloudPlayPause() = readAloud.playPause()

    fun onReadAloudPrevious() {
        onBackToSpeech()
        readAloud.previous()
    }

    fun onReadAloudNext() {
        onBackToSpeech()
        readAloud.next()
    }

    fun onBackToSpeech() = state.update { it.copy(isFollowingSpeech = true) }

    // The reader turned the page, or dragged it.
    fun stopFollowingSpeech() {
        if (isReadingAloud) state.update { it.copy(isFollowingSpeech = false) }
    }

    fun onVoiceSettingsClick() = state.update { it.copy(isVoiceSettingsOpen = true) }

    fun onVoiceSettingsDismissed() = state.update { it.copy(isVoiceSettingsOpen = false) }

    fun onReadAloudSpeedChanged(speed: Float) {
        viewModelScope.launch { appPreferencesRepository.setReadAloudSpeed(speed) }
    }

    fun onReadAloudPitchChanged(pitch: Float) {
        viewModelScope.launch { appPreferencesRepository.setReadAloudPitch(pitch) }
    }

    fun onReadAloudVoiceSelected(voice: String?) {
        val language = readAloud.state.value.language ?: return
        viewModelScope.launch { appPreferencesRepository.setReadAloudVoice(language, voice) }
    }

    fun onSleepTimerSelected(timer: SleepTimer) = readAloud.setSleepTimer(timer)

    fun onReadAloudErrorShown() = readAloud.onErrorShown()

    private val ReaderUiState.isPageCovered: Boolean
        get() = areControlsVisible || isContentsOpen || search.isOpen || isSettingsOpen ||
            openHighlightId != null || isBookmarkNoteOpen || isScreenReaderOn

    private fun perform(action: ReaderAction, isPageDark: Boolean) {
        // Doing anything else holds the page where it is.
        if (action != ReaderAction.AUTO_SCROLL && action != ReaderAction.NOTHING) onAutoScrollPaused()
        when (action) {
            ReaderAction.AUTO_SCROLL -> onAutoScrollToggled()
            ReaderAction.READ_ALOUD -> onReadAloudClick()
            ReaderAction.PREVIOUS_PAGE -> turnPage(forward = false)
            ReaderAction.NEXT_PAGE -> turnPage(forward = true)
            ReaderAction.CONTROLS -> state.update { it.copy(areControlsVisible = !it.areControlsVisible) }
            ReaderAction.BOOKMARK -> onBookmarkToggled()
            ReaderAction.CONTENTS -> onContentsClick()
            ReaderAction.SEARCH -> onSearchClick()
            ReaderAction.DISPLAY_SETTINGS -> onSettingsClick()
            ReaderAction.DAY_NIGHT -> onDayNightToggled(isPageDark)
            ReaderAction.NOTHING -> Unit
        }
    }

    fun onPageButtonClick(forward: Boolean) = turnPage(forward)

    fun onScreenReaderChanged(isOn: Boolean) {
        if (isOn) stopReadAloud()
        state.update { it.copy(isScreenReaderOn = isOn) }
    }

    private fun turnPage(forward: Boolean) {
        stopFollowingSpeech()
        val id = ++commandCount
        state.update {
            it.copy(
                command = if (forward) ReaderCommand.NextPage(id) else ReaderCommand.PreviousPage(id),
                areControlsVisible = false
            )
        }
    }

    fun onCommandHandled(id: Long) = state.update { if (it.command?.id == id) it.copy(command = null) else it }

    // Opens with nothing typed into either search field.
    fun onContentsClick() = state.update {
        it.copy(
            isContentsOpen = true,
            contentsTab = ContentsTab.CHAPTERS,
            chaptersQuery = "",
            bookmarksQuery = "",
            highlightsQuery = ""
        )
    }

    fun onContentsQueryChanged(tab: ContentsTab, query: String) = state.update {
        when (tab) {
            ContentsTab.CHAPTERS -> it.copy(chaptersQuery = query)
            ContentsTab.BOOKMARKS -> it.copy(bookmarksQuery = query)
            ContentsTab.HIGHLIGHTS -> it.copy(highlightsQuery = query)
        }
    }

    fun onContentsTabSelected(tab: ContentsTab) = state.update { it.copy(contentsTab = tab) }

    fun onContentsOrderToggled(tab: ContentsTab) {
        viewModelScope.launch {
            appPreferencesRepository.updateReversedContentsTabs { if (tab in it) it - tab else it + tab }
        }
    }

    // Opened from Book details to see the bookmarks, which happens once, not again when the screen comes back.
    private fun showRequestedBookmarks() {
        if (savedState.get<Boolean>(KEY_OPEN_BOOKMARKS) != true) return
        savedState[KEY_OPEN_BOOKMARKS] = false
        state.update {
            it.copy(
                isContentsOpen = true,
                contentsTab = ContentsTab.BOOKMARKS,
                chaptersQuery = "",
                bookmarksQuery = "",
                highlightsQuery = ""
            )
        }
    }

    // Opened from the Bookmarks screen: goes to that bookmark, once. One since deleted is ignored.
    private suspend fun openAtRequestedBookmark() {
        val id = savedState.get<Long>(KEY_BOOKMARK_ID) ?: return
        savedState.remove<Long>(KEY_BOOKMARK_ID)
        bookmarkRepository.observe(bookId).first().firstOrNull { it.id == id }?.let(::onBookmarkSelected)
    }

    // Opened from the Bookmarks screen at a highlight: goes to it, once.
    private suspend fun openAtRequestedHighlight() {
        val id = savedState.get<Long>(KEY_HIGHLIGHT_ID) ?: return
        savedState.remove<Long>(KEY_HIGHLIGHT_ID)
        highlightRepository.observe(bookId).first().firstOrNull { it.id == id }?.let(::onHighlightSelected)
    }

    fun onPageDrawnChanged(isDrawn: Boolean) {
        if (isDrawn) {
            openTrace?.let { Traces.end(Traces.OPEN_BOOK, it) }
            openTrace = null
        }
        state.update { it.copy(isPageDrawn = isDrawn) }
    }

    // A file can hold several chapters, and only the page knows which of them is on screen. Until it says, the
    // one already found in the same file stands.
    private fun chapterAt(locator: Locator): Int? {
        val contents = state.value.contents
        val byFile = contents.indexOfChapter(locator, readingOrder)
        if (!contents.hasAnchorsIn(locator.href)) return byFile
        val anchors = page?.takeIf { it.href == locator.href }?.anchors
        if (anchors != null) return contents.indexOfChapter(locator, readingOrder, anchors, chosenChapter)
        val current = state.value.currentChapter
        return current?.takeIf { contents.getOrNull(it)?.isIn(locator.href) == true } ?: byFile
    }

    // A file with no contents entry, such as a lone illustration, has no title of its own. In a file with
    // several chapters the book's title for the file is that of the first.
    private fun titleAt(locator: Locator, chapter: Int?, contents: List<TocEntry>): String? {
        val entry = chapter?.let { contents[it].title }
        return if (contents.hasAnchorsIn(locator.href)) entry ?: locator.title else locator.title ?: entry
    }

    private fun showChapterOf(shownPage: ShownPage) {
        val position = shown?.takeIf { it.href == shownPage.href } ?: return
        val anchors = shownPage.anchors ?: return
        val contents = state.value.contents
        // Gone to, and then read past.
        chosenChapter?.let { chosen ->
            val entry = contents.getOrNull(chosen)
            val anchor = entry?.anchor
            if (entry?.isIn(position.href) == true && anchor != null && anchor !in anchors.onScreen) {
                chosenChapter = null
            }
        }
        val chapter = chapterAt(position)
        val title = titleAt(position, chapter, contents)
        state.update { it.copy(chapterTitle = title, currentChapter = chapter) }
        unsaved = unsaved?.let { if (it.href == position.href) it.copy(title = title) else it }
    }

    fun onPageShown(shownPage: ShownPage) {
        page = shownPage
        showChapterOf(shownPage)
        val metrics = shownPage.metrics as? PageMetrics
        state.update { current ->
            current.copy(chapterPage = metrics?.let { ChapterPage(it.page + 1, it.pageCount) })
        }
        markPage()
    }

    private fun markPage() {
        val position = shown
        state.update { current ->
            val onPage = if (position == null) emptyList() else current.bookmarks.filter { it.isOn(position, page) }
            current.copy(pageBookmarks = onPage)
        }
    }

    fun onBookmarkToggled() {
        // A second tap before the first is stored must not add the page twice.
        if (bookmarkJob?.isActive == true) return
        val marked = state.value.pageBookmarks
        if (marked.isNotEmpty()) {
            remove(marked)
            return
        }
        val position = shown ?: return
        val chapter = state.value.chapterTitle
        // Taken now: the place is the one on screen when the button was tapped, whatever happens while the
        // note is written.
        pendingBookmark = PendingBookmark(
            position.copy(title = chapter),
            chapter,
            page?.takeIf { it.href == position.href }?.snippet
        )
        state.update { it.copy(isBookmarkNoteOpen = true) }
    }

    fun onBookmarkNoteSaved(note: String) {
        val pending = pendingBookmark ?: return
        pendingBookmark = null
        state.update { it.copy(isBookmarkNoteOpen = false) }
        bookmarkJob = viewModelScope.launch {
            bookmarkRepository.add(
                bookId,
                pending.locator,
                pending.chapter,
                pending.snippet,
                note.trim().ifEmpty {
                    null
                }
            )
        }
    }

    fun onBookmarkNoteDismissed() {
        pendingBookmark = null
        state.update { it.copy(isBookmarkNoteOpen = false) }
    }

    private class PendingBookmark(val locator: Locator, val chapter: String?, val snippet: String?)

    // The reader chose Highlight or Note on a selection. Note opens the highlight's sheet at once.
    fun onHighlightRequested(locator: Locator, text: String, withNote: Boolean) {
        if (text.isBlank()) return
        viewModelScope.launch {
            // Read from the store, which has the latest pick even before the screen has heard of it.
            val pen = readerPreferencesRepository.settings.first()
            val added = highlightRepository.add(
                bookId,
                locator,
                text.trim(),
                pen.highlightColor,
                style = pen.highlightStyle
            )
            state.update {
                when {
                    withNote -> it.copy(openHighlightId = added.id, focusesHighlightNote = true)

                    // Already marked: nothing was added, so there is nothing to take back.
                    !added.isNew -> it

                    else -> it.copy(highlightNotice = HighlightNotice.Added(added.id))
                }
            }
        }
    }

    // Goes to a highlight from the list, as to a bookmark.
    fun onHighlightSelected(highlight: Highlight) {
        seekJob?.cancel()
        rememberJumpOrigin()
        unsaved = highlight.locator
        save()
        goTo(highlight.locator, toContainingPage = true)
        state.update { it.copy(isContentsOpen = false) }
    }

    fun onHighlightTapped(id: Long) = state.update { it.copy(openHighlightId = id, focusesHighlightNote = false) }

    fun onHighlightNoteFocused() = state.update { it.copy(focusesHighlightNote = false) }

    fun onHighlightSheetDismissed() = state.update { it.copy(openHighlightId = null, focusesHighlightNote = false) }

    fun onHighlightColorSelected(id: Long, color: HighlightColor) {
        viewModelScope.launch {
            readerPreferencesRepository.setHighlightColor(color)
            highlightRepository.setColor(id, color)
        }
    }

    fun onHighlightStyleSelected(id: Long, style: HighlightStyle) {
        viewModelScope.launch {
            readerPreferencesRepository.setHighlightStyle(style)
            highlightRepository.setStyle(id, style)
        }
    }

    fun onHighlightNoteChanged(id: Long, note: String) {
        viewModelScope.launch { highlightRepository.setNote(id, note) }
    }

    fun onHighlightDeleted(highlight: Highlight) {
        state.update { it.copy(openHighlightId = null, highlightNotice = HighlightNotice.Removed(highlight)) }
        viewModelScope.launch { highlightRepository.delete(listOf(highlight)) }
    }

    // Takes back what the notice names: a highlight just made is removed, one just removed comes back.
    fun onHighlightNoticeUndone() {
        val notice = state.value.highlightNotice ?: return
        state.update { it.copy(highlightNotice = null) }
        viewModelScope.launch {
            when (notice) {
                is HighlightNotice.Added ->
                    state.value.highlights.firstOrNull { it.id == notice.highlightId }
                        ?.let { highlightRepository.delete(listOf(it)) }

                is HighlightNotice.Removed -> highlightRepository.restore(listOf(notice.highlight))
            }
        }
    }

    fun onHighlightNoticeDismissed() = state.update { it.copy(highlightNotice = null) }

    fun onBookmarkDeleted(bookmark: Bookmark) = remove(listOf(bookmark))

    private fun remove(bookmarks: List<Bookmark>) {
        // As in the library, a newer removal ends the previous one's chance to be undone.
        state.update { it.copy(removedBookmarks = bookmarks) }
        bookmarkJob = viewModelScope.launch { bookmarkRepository.delete(bookmarks) }
    }

    fun onRemovalUndone() {
        val removed = state.value.removedBookmarks
        if (removed.isEmpty()) return
        state.update { it.copy(removedBookmarks = emptyList()) }
        viewModelScope.launch { bookmarkRepository.restore(removed) }
    }

    fun onRemovalNoticeDismissed() = state.update { it.copy(removedBookmarks = emptyList()) }

    // The saved position becomes the bookmark at once, so the page that holds it is what gets restored and
    // checked, however the book is laid out now.
    fun onBookmarkSelected(bookmark: Bookmark) {
        seekJob?.cancel()
        rememberJumpOrigin()
        unsaved = bookmark.locator
        save()
        goTo(bookmark.locator, toContainingPage = true)
        state.update { it.copy(isContentsOpen = false) }
    }

    // The controls make way, so the page is visible while it changes.
    fun onSettingsClick() = state.update { it.copy(isSettingsOpen = true, areControlsVisible = false) }

    fun onSettingsDismissed() = state.update { it.copy(isSettingsOpen = false) }

    fun onThemeSelected(theme: ReaderTheme) = change { setTheme(theme) }

    fun onDayNightToggled(isPageDark: Boolean) = change {
        setTheme(if (isPageDark) ReaderTheme.DAY else ReaderTheme.NIGHT)
    }

    fun onColorsChanged(textColor: Int, pageColor: Int) {
        val current = readerSettings
        val isSame = current.theme == ReaderTheme.CUSTOM &&
            current.textColor == textColor && current.pageColor == pageColor
        if (!isSame) change { setColors(textColor, pageColor) }
    }

    fun onLookApplied(style: LookStyle) {
        if (readerSettings.isShowing(style)) return
        state.update { it.copy(lookNotice = LookNotice.Applied(readerSettings)) }
        change { setStyle(ReaderTheme.CUSTOM, style) }
    }

    // Saves the settings as they are, under a new name or over the look of that name. The colors are the
    // page's own, which the settings alone do not say while the theme is not custom.
    fun onLookSaved(name: String, textColor: Int, pageColor: Int) {
        val look = SavedLook(name.trim(), readerSettings.style(textColor, pageColor))
        if (look.name.isEmpty()) return
        change {
            setSavedLooks(readerSettings.savedLooks.withLook(look))
            setStyle(ReaderTheme.CUSTOM, look.style)
        }
    }

    fun onLookRenamed(name: String, newName: String) {
        val wanted = newName.trim()
        val looks = readerSettings.savedLooks
        if (wanted.isEmpty() || looks.any { it.name == wanted }) return
        change { setSavedLooks(looks.map { if (it.name == name) it.copy(name = wanted) else it }) }
    }

    fun onLookDeleted(name: String) {
        val looks = readerSettings.savedLooks
        val index = looks.indexOfFirst { it.name == name }
        if (index < 0) return
        state.update { it.copy(lookNotice = LookNotice.Deleted(looks[index], index)) }
        change { setSavedLooks(looks - looks[index]) }
    }

    fun onLookNoticeUndone() {
        val notice = state.value.lookNotice ?: return
        onLookNoticeShown()
        when (notice) {
            is LookNotice.Applied -> with(notice.previous) {
                change { setStyle(theme, style(textColor, pageColor)) }
            }

            is LookNotice.Deleted -> {
                val looks = readerSettings.savedLooks
                if (looks.any { it.name == notice.look.name }) return
                val restored = looks.toMutableList().apply { add(notice.index.coerceAtMost(size), notice.look) }
                change { setSavedLooks(restored) }
            }
        }
    }

    fun onLookNoticeShown() = state.update { it.copy(lookNotice = null) }

    // The status bar takes room from the page, which reflows.
    fun onStatusBarChanged(shown: Boolean) = change { setStatusBar(shown) }

    fun onStatusItemToggled(item: StatusItem) {
        val items = readerSettings.statusItems
        keep { setStatusItems(if (item in items) items - item else items + item) }
    }

    fun onBrightnessChanged(brightness: Float?) = keep { setBrightness(brightness) }

    fun onBrightnessSwipeChanged(enabled: Boolean) = keep { setBrightnessSwipe(enabled) }

    fun onWarmthChanged(warmth: Float) = keep { setWarmth(warmth) }

    // change is a share of the page's height, and from the brightness to start at if none is set yet.
    fun onBrightnessDragged(change: Float, from: Float) = state.update {
        val start = it.brightnessDrag ?: readerSettings.brightness ?: from
        it.copy(brightnessDrag = (start + change).coerceIn(MIN_BRIGHTNESS, 1f))
    }

    fun onBrightnessDragEnded() {
        val brightness = state.value.brightnessDrag ?: return
        viewModelScope.launch {
            readerPreferencesRepository.setBrightness(brightness)
            // Only now, so the screen does not flash back to what it was.
            state.update { it.copy(brightnessDrag = null) }
        }
    }

    fun onFontSizeChanged(size: Float) {
        val snapped = snapFontSize(size)
        if (snapped != readerSettings.fontSize) change { setFontSize(snapped) }
    }

    fun onFontSelected(font: ReaderFont) = change { setFont(font) }

    fun onValueChanged(value: ReaderValue, number: Float) {
        val snapped = value.snap(number)
        if (snapped == readerSettings[value]) return
        if (value.needsPublisherStylesOff) {
            changeIgnoredByPublisherStyles { setValue(value, snapped) }
        } else {
            change { setValue(value, snapped) }
        }
    }

    fun onHyphenationChanged(enabled: Boolean) = changeIgnoredByPublisherStyles { setHyphenation(enabled) }

    fun onGroupReset(group: SettingsGroup) = change { reset(group) }

    fun onAlignmentSelected(alignment: TextAlignment) {
        if (alignment != readerSettings.textAlignment) changeIgnoredByPublisherStyles { setTextAlignment(alignment) }
    }

    fun onReadingModeSelected(mode: ReadingMode) {
        if (!state.value.hasVeryLongChapter) {
            change { setReadingMode(mode) }
            return
        }
        // The page is about to reflow, and the new layout is opened at the position saved now.
        save()
        state.update { it.copy(readingModeOverride = mode, isLongChaptersNoticeGiven = true) }
    }

    fun onPublisherStylesChanged(enabled: Boolean) = change { setPublisherStyles(enabled) }

    fun onSettingsReset() {
        // Back to the defaults for this book too, whatever was picked for it.
        state.update { it.copy(readingModeOverride = null, isLongChaptersNoticeGiven = true) }
        change { resetToDefaults() }
    }

    fun onNoticeShown() = state.update { it.copy(showPublisherStylesNotice = false) }

    fun onLongChaptersNoticeShown() = state.update { it.copy(isLongChaptersNoticeGiven = true) }

    // For settings that leave the text where it is.
    private fun keep(write: suspend ReaderPreferencesRepository.() -> Unit) {
        viewModelScope.launch { readerPreferencesRepository.write() }
    }

    private fun change(write: suspend ReaderPreferencesRepository.() -> Unit) {
        // A notice about how the book opened is out of date once the reader changes settings themselves.
        state.update { it.copy(isLongChaptersNoticeGiven = true) }
        // The page is about to reflow, and the new layout is opened at the position saved now.
        save()
        viewModelScope.launch { readerPreferencesRepository.write() }
    }

    private fun changeIgnoredByPublisherStyles(write: suspend ReaderPreferencesRepository.() -> Unit) {
        val turnsStylesOff = readerSettings.publisherStyles
        if (turnsStylesOff) state.update { it.copy(showPublisherStylesNotice = true) }
        change {
            write()
            if (turnsStylesOff) setPublisherStyles(false)
        }
    }

    fun onContentsDismissed() = state.update { it.copy(isContentsOpen = false) }

    fun onSearchClick() = updateSearch { it.copy(isOpen = true) }

    fun onSearchDismissed() = updateSearch { it.copy(isOpen = false) }

    private fun updateSearch(change: (SearchState) -> SearchState) =
        state.update { it.copy(search = change(it.search)) }

    fun onSearchQueryChanged(query: String) {
        if (query == state.value.search.query) return
        updateSearch { it.copy(query = query) }
        val wanted = query.trim()
        if (wanted == searched) return
        clearResults()
        if (wanted.length < SEARCH_MIN_LENGTH) return
        searchJob = viewModelScope.launch {
            delay(SEARCH_DELAY_MILLIS)
            search(wanted)
        }
    }

    fun onSearchSubmitted() {
        val wanted = state.value.search.query.trim()
        if (wanted.isEmpty() || wanted == searched) return
        clearResults()
        searchJob = viewModelScope.launch { search(wanted) }
    }

    // Results of another query must not stay on show.
    private fun clearResults() {
        searchJob?.cancel()
        searched = ""
        updateSearch { SearchState(isOpen = it.isOpen, query = it.query, number = it.number) }
    }

    private suspend fun search(query: String) {
        val sessionId = state.value.sessionId ?: return
        searched = query
        updateSearch { it.copy(isSearching = true, number = it.number + 1) }
        val contents = state.value.contents
        val titleOf = { hit: SearchHit ->
            hit.locator.title ?: contents.indexOfChapter(hit.locator, readingOrder)?.let { contents[it].title }
        }
        try {
            // Stops reading the book once there are more matches than will be shown.
            readingRepository.search(sessionId, query)
                .transformWhile { hits ->
                    emit(hits)
                    state.value.search.count < SEARCH_RESULT_LIMIT
                }
                .collect { hits ->
                    updateSearch { current ->
                        val room = SEARCH_RESULT_LIMIT - current.count
                        current.copy(
                            groups = current.groups.adding(hits.take(room), titleOf),
                            isCapped = current.isCapped || hits.size >= room
                        )
                    }
                }
            updateSearch { it.copy(isSearching = false, isDone = true) }
        } catch (_: IOException) {
            searched = ""
            updateSearch { it.copy(isSearching = false, hasFailed = true) }
        }
    }

    // A plain jump: the navigator finds the matched text itself, so no page check may move it elsewhere.
    fun onSearchResultSelected(hit: SearchHit) {
        seekJob?.cancel()
        rememberJumpOrigin()
        // Saved at once, so a rotation before the page reports itself does not return to the old place. The
        // matched text is left out, for the saved position to be an ordinary one.
        unsaved = hit.locator.copy(text = Locator.Text())
        save()
        goTo(hit.locator)
        highlightJob?.cancel()
        state.update {
            it.copy(search = it.search.copy(isOpen = false), highlight = hit.locator, areControlsVisible = false)
        }
        highlightJob = viewModelScope.launch {
            delay(HIGHLIGHT_MILLIS)
            state.update { it.copy(highlight = null) }
        }
    }

    fun onChapterSelected(entry: TocEntry) {
        // A seek still pending from the slider must not override this jump.
        seekJob?.cancel()
        rememberJumpOrigin()
        chosenChapter = state.value.contents.indexOf(entry).takeIf { it >= 0 }
        goTo(entry.locator)
        state.update { it.copy(isContentsOpen = false) }
    }

    // The page follows the slider while it is dragged.
    fun onSliderMoved(progression: Float) {
        if (state.value.sliderProgression == null) rememberJumpOrigin()
        state.update { it.copy(sliderProgression = progression) }
        finishJob?.cancel()
        val sessionId = state.value.sessionId ?: return
        seekJob?.cancel()
        seekJob = viewModelScope.launch {
            readingRepository.locate(sessionId, progression)?.let { goTo(it) }
        }
    }

    fun onSliderReleased() {
        state.update { it.copy(sliderProgression = null) }
        confirmEnd()
    }

    fun onJumpBack() {
        val origin = jumpOrigin ?: return
        seekJob?.cancel()
        jumpOrigin = null
        state.update { it.copy(canJumpBack = false) }
        goTo(origin)
    }

    fun onJumpBackExpired() {
        jumpOrigin = null
        state.update { it.copy(canJumpBack = false) }
    }

    private fun rememberJumpOrigin() {
        jumpOrigin = shown
        state.update { it.copy(canJumpBack = jumpOrigin != null, jumpCount = it.jumpCount + 1) }
    }

    private fun goTo(locator: Locator, toContainingPage: Boolean = false) {
        stopFollowingSpeech()
        val id = ++commandCount
        state.update { it.copy(command = ReaderCommand.GoTo(id, locator, toContainingPage)) }
    }

    fun onFileLocated(uri: String) {
        viewModelScope.launch {
            val result = bookRepository.relocate(bookId, uri)
            if (result == RelocateResult.RELOCATED) {
                state.update { it.copy(status = ReaderStatus.LOADING, locateResult = null) }
                open()
            } else {
                state.update { it.copy(locateResult = result) }
            }
        }
    }

    fun onLocateResultShown() = state.update { it.copy(locateResult = null) }

    public override fun onCleared() {
        save()
        state.value.sessionId?.let { closeSession(it) }
    }

    // Leaving the book stops its being read aloud, which saves where it had got to.
    private fun closeSession(sessionId: String) {
        readAloud.stop(sessionId)
        readingRepository.close(sessionId)
    }

    private fun Locator?.progression(): Float = this?.locations?.totalProgression?.toFloat()?.coerceIn(0f, 1f) ?: 0f

    companion object {
        // Must match the property name in the Reader route.
        const val KEY_BOOK_ID = "bookId"
        const val KEY_OPEN_BOOKMARKS = "openBookmarks"
        const val KEY_BOOKMARK_ID = "bookmarkId"
        const val KEY_HIGHLIGHT_ID = "highlightId"
    }
}

private fun effectiveReadingMode(state: ReaderUiState, saved: ReaderSettings): ReadingMode =
    state.readingModeOverride ?: if (state.hasVeryLongChapter) ReadingMode.SCROLL else saved.readingMode
