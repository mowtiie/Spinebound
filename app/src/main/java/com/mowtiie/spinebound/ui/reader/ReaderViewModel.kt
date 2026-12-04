package com.mowtiie.spinebound.ui.reader

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mowtiie.spinebound.core.STOP_TIMEOUT_MILLIS
import com.mowtiie.spinebound.data.preferences.AppPreferencesRepository
import com.mowtiie.spinebound.data.preferences.ReaderPreferencesRepository
import com.mowtiie.spinebound.data.repository.BookRepository
import com.mowtiie.spinebound.data.repository.OpenResult
import com.mowtiie.spinebound.data.repository.ReadingRepository
import com.mowtiie.spinebound.data.repository.RelocateResult
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.SpacingPreset
import com.mowtiie.spinebound.domain.model.TextAlignment
import com.mowtiie.spinebound.domain.model.TocEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url

private const val SAVE_INTERVAL_MILLIS = 1_000L

// The end has to stay on screen this long, so passing it or a half laid out chapter does not finish the book.
private const val FINISH_DELAY_MILLIS = 1_000L

@HiltViewModel
class ReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val readingRepository: ReadingRepository,
    private val bookRepository: BookRepository,
    appPreferencesRepository: AppPreferencesRepository,
    private val readerPreferencesRepository: ReaderPreferencesRepository
) : ViewModel() {
    private val bookId: Long = checkNotNull(savedStateHandle[KEY_BOOK_ID])
    private val state = MutableStateFlow(ReaderUiState())
    private var settings = AppSettings()
    private var readerSettings = ReaderSettings()

    // Where the page is, whoever moved it: the place a jump returns to.
    private var shown: Locator? = null
    private var readingOrder: List<Url> = emptyList()
    private var isAtEnd = false
    private var finishJob: Job? = null
    private var unsaved: Locator? = null
    private var saveJob: Job? = null
    private var jumpOrigin: Locator? = null
    private var seekJob: Job? = null
    private var commandCount = 0L
    private var isFinishReported = false

    val uiState: StateFlow<ReaderUiState> = combine(
        state,
        appPreferencesRepository.settings,
        readerPreferencesRepository.settings
    ) { current, app, reader ->
        settings = app
        readerSettings = reader
        current.copy(
            keepScreenOn = app.keepScreenOn,
            volumeKeysTurnPages = app.volumeKeysTurnPages,
            settings = reader
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ReaderUiState())

    init {
        open()
    }

    private fun open() {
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
                            isFixedLayout = result.isFixedLayout,
                            bookTitle = result.title,
                            contents = result.contents,
                            chapterTitle = result.position?.title ?: chapter?.let { i -> result.contents[i].title },
                            progression = result.position.progression(),
                            currentChapter = chapter
                        )
                    }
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
        shown = locator
        val contents = state.value.contents
        val chapter = contents.indexOfChapter(locator, readingOrder)
        // A file with no contents entry, such as a lone illustration, has no title of its own.
        val title = locator.title ?: chapter?.let { contents[it].title }
        state.update { it.copy(chapterTitle = title, progression = locator.progression(), currentChapter = chapter) }
        if (!byUser) return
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

    fun onStop() = save()

    private fun save() {
        val sessionId = state.value.sessionId ?: return
        val locator = unsaved ?: return
        unsaved = null
        readingRepository.savePosition(bookId, sessionId, locator)
    }

    // Reported with every page the reader moves to.
    fun onEndChanged(atEnd: Boolean) {
        isAtEnd = atEnd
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

    fun onPageTapped(x: Float, isRightToLeft: Boolean) {
        if (state.value.isSettingsOpen) {
            onSettingsDismissed()
            return
        }
        // Scrolled pages have nothing to turn, so any tap is for the controls.
        val isScrolling = readerSettings.readingMode == ReadingMode.SCROLL && !state.value.isFixedLayout
        val zones = settings.tapZonesEnabled && !isScrolling
        when (tapAction(x, isRightToLeft, zones)) {
            TapAction.NEXT_PAGE -> turnPage(forward = true)
            TapAction.PREVIOUS_PAGE -> turnPage(forward = false)
            TapAction.TOGGLE_CONTROLS -> state.update { it.copy(areControlsVisible = !it.areControlsVisible) }
        }
    }

    fun onVolumeKey(forward: Boolean) = turnPage(forward)

    private fun turnPage(forward: Boolean) {
        val id = ++commandCount
        state.update {
            it.copy(
                command = if (forward) ReaderCommand.NextPage(id) else ReaderCommand.PreviousPage(id),
                areControlsVisible = false
            )
        }
    }

    fun onCommandHandled(id: Long) = state.update { if (it.command?.id == id) it.copy(command = null) else it }

    fun onContentsClick() = state.update { it.copy(isContentsOpen = true) }

    // The controls make way, so the page is visible while it changes.
    fun onSettingsClick() = state.update { it.copy(isSettingsOpen = true, areControlsVisible = false) }

    fun onSettingsDismissed() = state.update { it.copy(isSettingsOpen = false) }

    fun onThemeSelected(theme: ReaderTheme) = change { setTheme(theme) }

    fun onDayNightToggled(isPageDark: Boolean) = change {
        setTheme(if (isPageDark) ReaderTheme.DAY else ReaderTheme.NIGHT)
    }

    fun onFontSizeChanged(size: Float) {
        val snapped = snapFontSize(size)
        if (snapped != readerSettings.fontSize) change { setFontSize(snapped) }
    }

    fun onFontSelected(font: ReaderFont) = change { setFont(font) }

    fun onPageMarginsSelected(margins: SpacingPreset) = change { setPageMargins(margins) }

    fun onLineSpacingSelected(spacing: SpacingPreset) {
        if (spacing != readerSettings.lineSpacing) changeIgnoredByPublisherStyles { setLineSpacing(spacing) }
    }

    fun onAlignmentSelected(alignment: TextAlignment) {
        if (alignment != readerSettings.textAlignment) changeIgnoredByPublisherStyles { setTextAlignment(alignment) }
    }

    fun onReadingModeSelected(mode: ReadingMode) = change { setReadingMode(mode) }

    fun onPublisherStylesChanged(enabled: Boolean) = change { setPublisherStyles(enabled) }

    fun onSettingsReset() = change { resetToDefaults() }

    fun onNoticeShown() = state.update { it.copy(showPublisherStylesNotice = false) }

    private fun change(write: suspend ReaderPreferencesRepository.() -> Unit) {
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

    fun onChapterSelected(entry: TocEntry) {
        // A seek still pending from the slider must not override this jump.
        seekJob?.cancel()
        rememberJumpOrigin()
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

    private fun rememberJumpOrigin() {
        jumpOrigin = shown
        state.update { it.copy(canJumpBack = jumpOrigin != null) }
    }

    private fun goTo(locator: Locator) {
        val id = ++commandCount
        state.update { it.copy(command = ReaderCommand.GoTo(id, locator)) }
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
        state.value.sessionId?.let { readingRepository.close(it) }
    }

    private fun Locator?.progression(): Float = this?.locations?.totalProgression?.toFloat()?.coerceIn(0f, 1f) ?: 0f

    companion object {
        // Must match the property name in the Reader route.
        const val KEY_BOOK_ID = "bookId"
    }
}

// Several entries can share a file, so the title decides between them when it matches. A file without an
// entry of its own belongs to the chapter that started last before it in reading order, which is not always
// the order the contents list uses.
internal fun List<TocEntry>.indexOfChapter(locator: Locator, readingOrder: List<Url> = emptyList()): Int? {
    val file = locator.href.removeFragment()
    val inSameFile = indices.filter { this[it].locator.href.removeFragment() == file }
    val own = inSameFile.lastOrNull { this[it].title == locator.title } ?: inSameFile.firstOrNull()
    if (own != null) return own
    val current = readingOrder.indexOf(file)
    val starts = indices.associateWith { readingOrder.indexOf(this[it].locator.href.removeFragment()) }
    return indices.reversed().filter { starts.getValue(it) in 0 until current }.maxByOrNull { starts.getValue(it) }
}
