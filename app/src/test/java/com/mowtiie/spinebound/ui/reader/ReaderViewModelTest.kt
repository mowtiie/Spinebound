package com.mowtiie.spinebound.ui.reader

import androidx.lifecycle.SavedStateHandle
import com.mowtiie.spinebound.MainDispatcherRule
import com.mowtiie.spinebound.data.readaloud.FileStart
import com.mowtiie.spinebound.data.readaloud.ReadAloudController
import com.mowtiie.spinebound.data.readaloud.ReadAloudError
import com.mowtiie.spinebound.data.readaloud.SpeechOpening
import com.mowtiie.spinebound.data.readium.ReaderSession
import com.mowtiie.spinebound.data.readium.ReaderSessionStore
import com.mowtiie.spinebound.data.repository.OpenResult
import com.mowtiie.spinebound.data.repository.RelocateResult
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.BuiltInLook
import com.mowtiie.spinebound.domain.model.ChapterAnchors
import com.mowtiie.spinebound.domain.model.ContentsTab
import com.mowtiie.spinebound.domain.model.HighlightColor
import com.mowtiie.spinebound.domain.model.HighlightStyle
import com.mowtiie.spinebound.domain.model.MIN_BRIGHTNESS
import com.mowtiie.spinebound.domain.model.ReaderAction
import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReaderValue
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.SearchHit
import com.mowtiie.spinebound.domain.model.SettingsGroup
import com.mowtiie.spinebound.domain.model.StatusItem
import com.mowtiie.spinebound.domain.model.TapZonePreset
import com.mowtiie.spinebound.domain.model.TextAlignment
import com.mowtiie.spinebound.domain.model.TocEntry
import com.mowtiie.spinebound.domain.model.indexOfChapter
import com.mowtiie.spinebound.domain.model.isShowing
import com.mowtiie.spinebound.fake.FakeAppPreferencesRepository
import com.mowtiie.spinebound.fake.FakeBookRepository
import com.mowtiie.spinebound.fake.FakeBookmarkRepository
import com.mowtiie.spinebound.fake.FakeHighlightRepository
import com.mowtiie.spinebound.fake.FakeReadAloudHost
import com.mowtiie.spinebound.fake.FakeReaderPreferencesRepository
import com.mowtiie.spinebound.fake.FakeReadingRepository
import com.mowtiie.spinebound.fake.FakeSpeechEngine
import com.mowtiie.spinebound.fake.FakeSpeechSession
import com.mowtiie.spinebound.fake.testBook
import com.mowtiie.spinebound.fake.testLocator
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.LocalizedString
import org.readium.r2.shared.publication.Manifest
import org.readium.r2.shared.publication.Metadata
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.Url
import org.robolectric.RobolectricTestRunner

private const val WHITE = 0xFFFFFFFF.toInt()
private const val BLACK = 0xFF000000.toInt()

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ReaderViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(dispatcher)

    private val reading = FakeReadingRepository()
    private val books = FakeBookRepository()
    private val preferences = FakeAppPreferencesRepository()
    private val readerPreferences = FakeReaderPreferencesRepository()
    private val bookmarks = FakeBookmarkRepository()
    private val highlights = FakeHighlightRepository()

    private val contents = listOf(
        TocEntry("One", 0, testLocator("c0.xhtml")),
        TocEntry("Two", 0, testLocator("c1.xhtml", 0.5))
    )

    private val speech = FakeSpeechSession(testLocator("c0.xhtml", 0.1))
    private val engine = FakeSpeechEngine(SpeechOpening.Opened(speech))
    private var sessions: ReaderSessionStore? = null

    private fun TestScope.sessions() = sessions ?: ReaderSessionStore(backgroundScope).also { sessions = it }

    // Nothing is being read aloud unless started.
    private fun TestScope.readAloud() = ReadAloudController(
        engine,
        sessions(),
        reading,
        preferences,
        FakeReadAloudHost(),
        UnconfinedTestDispatcher(testScheduler)
    )

    // A view model on a book that can be read aloud.
    private fun TestScope.speakableViewModel(settings: AppSettings = AppSettings()): ReaderViewModel {
        val publication = Publication(Manifest(metadata = Metadata(localizedTitle = LocalizedString("Book"))))
        val sessionId = sessions().add(ReaderSession(publication, null))
        reading.result = OpenResult.Opened(sessionId, "Middlemarch", contents, testLocator(progression = 0.2))
        speech.fileStarts = listOf(FileStart(checkNotNull(Url("c0.xhtml")), 0.0))
        return viewModel(settings)
    }

    @Test
    fun `reading aloud starts from the top of the page and the button stops it`() = runTest(dispatcher) {
        val viewModel = speakableViewModel()

        viewModel.onReadAloudClick()
        assertTrue(state(viewModel).command is ReaderCommand.ReadAloud)
        viewModel.onReadAloudFrom(testLocator("c0.xhtml"))

        assertTrue(state(viewModel).isReadingAloud)
        assertEquals("c0.xhtml", state(viewModel).speech?.sentence?.href.toString())

        viewModel.onReadAloudClick()

        assertNull(state(viewModel).speech)
    }

    @Test
    fun `reading aloud and auto-scroll stop each other`() = runTest(dispatcher) {
        readerPreferences.settings.value = ReaderSettings(readingMode = ReadingMode.SCROLL)
        val viewModel = speakableViewModel()
        viewModel.onAutoScrollToggled()

        viewModel.onReadAloudFrom(null)
        assertNull(state(viewModel).autoScroll)

        viewModel.onAutoScrollToggled()
        assertNull(state(viewModel).speech)
        assertNotNull(state(viewModel).autoScroll)
    }

    @Test
    fun `turning the page stops following without moving the place listened to`() = runTest(dispatcher) {
        val viewModel = speakableViewModel()
        viewModel.onReadAloudFrom(null)
        runCurrent()
        val saved = reading.saved.size

        viewModel.onPositionChanged(testLocator("c1.xhtml", 0.5), byUser = true)
        viewModel.onStop()

        assertFalse(state(viewModel).isFollowingSpeech)
        assertEquals(saved, reading.saved.size)

        viewModel.onBackToSpeech()
        assertTrue(state(viewModel).isFollowingSpeech)
    }

    @Test
    fun `the page reported again after listening paused is not saved over the sentence`() = runTest(dispatcher) {
        val viewModel = speakableViewModel()
        viewModel.onReadAloudFrom(null)
        viewModel.onPositionChanged(testLocator("c1.xhtml", 0.5), byUser = true)
        viewModel.onReadAloudPlayPause()
        val saved = reading.saved.size

        viewModel.onPositionChanged(testLocator("c1.xhtml", 0.5), byUser = true)
        viewModel.onCleared()

        assertEquals(saved, reading.saved.size)
    }

    @Test
    fun `reading ending by itself closes the voice sheet`() = runTest(dispatcher) {
        val viewModel = speakableViewModel()
        viewModel.onReadAloudFrom(null)
        viewModel.onVoiceSettingsClick()
        assertTrue(state(viewModel).isVoiceSettingsOpen)

        engine.stopRequest()

        assertFalse(state(viewModel).isVoiceSettingsOpen)
    }

    @Test
    fun `while paused a page turned by hand is the place kept`() = runTest(dispatcher) {
        val viewModel = speakableViewModel()
        viewModel.onReadAloudFrom(null)
        viewModel.onReadAloudPlayPause()

        viewModel.onPositionChanged(testLocator("c1.xhtml", 0.5), byUser = true)
        viewModel.onCleared()

        assertEquals("c1.xhtml", reading.saved.last().href.toString())
    }

    @Test
    fun `reading ahead by eye while listening does not finish the book`() = runTest(dispatcher) {
        val viewModel = speakableViewModel()
        viewModel.onReadAloudFrom(null)

        viewModel.onEndChanged(atEnd = true)
        advanceTimeBy(5_000)

        assertTrue(reading.finished.isEmpty())
    }

    @Test
    fun `a screen reader stops reading aloud and keeps it from starting`() = runTest(dispatcher) {
        val viewModel = speakableViewModel()
        viewModel.onReadAloudFrom(null)

        viewModel.onScreenReaderChanged(true)
        viewModel.onReadAloudClick()

        assertNull(state(viewModel).speech)
        assertNull(state(viewModel).command)
    }

    @Test
    fun `the voice picked is kept for the book's language`() = runTest(dispatcher) {
        val viewModel = speakableViewModel()
        viewModel.onReadAloudFrom(null)

        viewModel.onReadAloudVoiceSelected("two")
        viewModel.onReadAloudSpeedChanged(1.5f)

        assertEquals(mapOf("en" to "two"), state(viewModel).readAloudVoices)
        assertEquals(1.5f, state(viewModel).readAloudSpeed)
    }

    private fun TestScope.viewModel(
        settings: AppSettings = AppSettings(),
        handle: SavedStateHandle = SavedStateHandle(mapOf(ReaderViewModel.KEY_BOOK_ID to 7L))
    ): ReaderViewModel {
        val viewModel = ReaderViewModel(
            handle,
            reading,
            books,
            preferences,
            readerPreferences,
            bookmarks,
            highlights,
            readAloud()
        )
        backgroundScope.launch { viewModel.uiState.collect {} }
        backgroundScope.launch { preferences.emit(settings) }
        runCurrent()
        return viewModel
    }

    private fun TestScope.openViewModel(
        settings: AppSettings = AppSettings(),
        handle: SavedStateHandle = SavedStateHandle(mapOf(ReaderViewModel.KEY_BOOK_ID to 7L))
    ): ReaderViewModel {
        reading.result = OpenResult.Opened("session", "Middlemarch", contents, testLocator(progression = 0.2))
        return viewModel(settings, handle)
    }

    private fun TestScope.state(viewModel: ReaderViewModel): ReaderUiState {
        runCurrent()
        return viewModel.uiState.value
    }

    @Test
    fun `opens at the saved position`() = runTest(dispatcher) {
        val state = state(openViewModel())

        assertEquals(ReaderStatus.READING, state.status)
        assertEquals("session", state.sessionId)
        assertEquals(0.2f, state.progression)
        assertTrue(state.keepScreenOn)
        assertFalse(state.areControlsVisible)
    }

    @Test
    fun `the page counts as not drawn until the host says so, and the host can say it again`() = runTest(dispatcher) {
        val viewModel = openViewModel()

        assertFalse(state(viewModel).isPageDrawn)
        viewModel.onPageDrawnChanged(true)
        assertTrue(state(viewModel).isPageDrawn)

        viewModel.onPageDrawnChanged(false)
        assertFalse(state(viewModel).isPageDrawn)
    }

    @Test
    fun `locating a missing file starts again with no page drawn`() = runTest(dispatcher) {
        reading.result = OpenResult.Missing
        val viewModel = viewModel()
        viewModel.onPageDrawnChanged(true)
        books.relocateResult = RelocateResult.RELOCATED
        reading.result = OpenResult.Opened("session", "Middlemarch", contents, null)

        viewModel.onFileLocated("content://right")

        assertFalse(state(viewModel).isPageDrawn)
    }

    private fun TestScope.openLongChapterViewModel(): ReaderViewModel {
        reading.result = OpenResult.Opened("session", "Middlemarch", contents, null, hasVeryLongChapter = true)
        return viewModel()
    }

    @Test
    fun `a book with a very long chapter opens scrolled, says so once, and leaves the saved setting alone`() =
        runTest(dispatcher) {
            val viewModel = openLongChapterViewModel()

            val state = state(viewModel)
            assertEquals(ReadingMode.SCROLL, state.settings.readingMode)
            assertTrue(state.showLongChaptersNotice)
            assertEquals(ReadingMode.PAGINATED, readerPreferences.settings.value.readingMode)

            viewModel.onLongChaptersNoticeShown()
            assertFalse(state(viewModel).showLongChaptersNotice)
        }

    @Test
    fun `choosing paginated in a very long chapter book lasts for the session only`() = runTest(dispatcher) {
        val viewModel = openLongChapterViewModel()

        viewModel.onReadingModeSelected(ReadingMode.PAGINATED)

        val state = state(viewModel)
        assertEquals(ReadingMode.PAGINATED, state.settings.readingMode)
        assertFalse(state.showLongChaptersNotice)
        assertEquals(ReadingMode.PAGINATED, readerPreferences.settings.value.readingMode)

        // A new reader for the same book starts scrolled again.
        assertEquals(ReadingMode.SCROLL, state(openLongChapterViewModel()).settings.readingMode)
    }

    @Test
    fun `resetting settings clears what was picked for a very long chapter book`() = runTest(dispatcher) {
        val viewModel = openLongChapterViewModel()
        viewModel.onReadingModeSelected(ReadingMode.PAGINATED)

        viewModel.onSettingsReset()

        val state = state(viewModel)
        assertEquals(ReadingMode.SCROLL, state.settings.readingMode)
        assertFalse(state.showLongChaptersNotice)
    }

    @Test
    fun `a settings change by the reader ends the opening notice`() = runTest(dispatcher) {
        readerPreferences.settings.value = ReaderSettings(readingMode = ReadingMode.SCROLL)
        val viewModel = openLongChapterViewModel()

        viewModel.onSettingsReset()

        assertFalse(state(viewModel).showLongChaptersNotice)
    }

    @Test
    fun `a very long chapter book changes nothing when the saved mode is already scrolling`() = runTest(dispatcher) {
        readerPreferences.settings.value = ReaderSettings(readingMode = ReadingMode.SCROLL)

        val state = state(openLongChapterViewModel())

        assertEquals(ReadingMode.SCROLL, state.settings.readingMode)
        assertFalse(state.showLongChaptersNotice)
    }

    @Test
    fun `an ordinary book follows the saved reading mode`() = runTest(dispatcher) {
        val viewModel = openViewModel()

        viewModel.onReadingModeSelected(ReadingMode.SCROLL)

        val state = state(viewModel)
        assertEquals(ReadingMode.SCROLL, state.settings.readingMode)
        assertFalse(state.showLongChaptersNotice)
        assertEquals(ReadingMode.SCROLL, readerPreferences.settings.value.readingMode)
    }

    @Test
    fun `reports missing, unreadable and removed books`() = runTest(dispatcher) {
        val expected = mapOf(
            OpenResult.Missing to ReaderStatus.MISSING,
            OpenResult.Unreadable to ReaderStatus.UNREADABLE,
            OpenResult.Gone to ReaderStatus.GONE
        )
        expected.forEach { (result, status) ->
            reading.result = result
            assertEquals(status, state(viewModel()).status)
        }
    }

    @Test
    fun `saves at most once an interval, with the newest position`() = runTest(dispatcher) {
        val viewModel = openViewModel()

        viewModel.onPositionChanged(testLocator(progression = 0.3), byUser = true)
        advanceTimeBy(600)
        viewModel.onPositionChanged(testLocator(progression = 0.4), byUser = true)
        assertTrue(reading.saved.isEmpty())
        advanceTimeBy(600)

        // Saved under its chapter's name, since the page has none of its own.
        assertEquals(listOf(testLocator(progression = 0.4, title = "One")), reading.saved)
    }

    @Test
    fun `what the navigator reports by itself is shown but not saved`() = runTest(dispatcher) {
        val viewModel = openViewModel()

        viewModel.onPositionChanged(testLocator(progression = 0.19), byUser = false)
        advanceTimeBy(2_000)
        viewModel.onStop()

        assertEquals(0.19f, state(viewModel).progression)
        assertTrue(reading.saved.isEmpty())
    }

    @Test
    fun `saves at once on stop, and closes the book when cleared`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        viewModel.onPositionChanged(testLocator(progression = 0.3), byUser = true)

        viewModel.onStop()
        assertEquals(1, reading.saved.size)
        advanceTimeBy(2_000)
        viewModel.onCleared()

        assertEquals(1, reading.saved.size)
        assertEquals(listOf("session"), reading.closed)
    }

    @Test
    fun `follows the chapter as the position moves`() = runTest(dispatcher) {
        val viewModel = openViewModel()

        viewModel.onPositionChanged(testLocator("c1.xhtml", 0.6, title = "Two"), byUser = true)

        val state = state(viewModel)
        assertEquals("Two", state.chapterTitle)
        assertEquals(1, state.currentChapter)
        assertEquals(0.6f, state.progression)
    }

    @Test
    fun `a page without a title takes its chapter's name, and is saved with it`() = runTest(dispatcher) {
        reading.result = OpenResult.Opened(
            "session",
            "Middlemarch",
            contents,
            null,
            listOf("c0.xhtml", "art.xhtml", "c1.xhtml").map { checkNotNull(Url(it)) }
        )
        val viewModel = viewModel()

        viewModel.onPositionChanged(testLocator("art.xhtml", 0.4), byUser = true)
        viewModel.onStop()

        assertEquals("One", state(viewModel).chapterTitle)
        assertEquals("One", reading.saved.single().title)
    }

    @Test
    fun `the chapter is chosen by reading order, not by where the contents list it`() {
        val listedLast = listOf(
            TocEntry("Prologue", 0, testLocator("c1.xhtml")),
            TocEntry("Color Illustrations", 0, testLocator("colour.xhtml"))
        )
        val order = listOf("colour.xhtml", "c1.xhtml", "art.xhtml").map { checkNotNull(Url(it)) }

        assertEquals(0, listedLast.indexOfChapter(testLocator("art.xhtml"), order))
    }

    @Test
    fun `settings changes are stored and shown, saving the position first`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        viewModel.onPositionChanged(testLocator(progression = 0.3), byUser = true)

        viewModel.onThemeSelected(ReaderTheme.SEPIA)
        assertEquals(1, reading.saved.size)
        viewModel.onFontSizeChanged(1.34f)
        viewModel.onFontSelected(ReaderFont.SERIF)
        viewModel.onValueChanged(ReaderValue.SIDE_MARGIN, 2f)
        viewModel.onReadingModeSelected(ReadingMode.SCROLL)

        val settings = state(viewModel).settings
        assertEquals(ReaderTheme.SEPIA, settings.theme)
        assertEquals(1.3f, settings.fontSize)
        assertEquals(ReaderFont.SERIF, settings.font)
        assertEquals(2f, settings.sideMargin)
        assertEquals(ReadingMode.SCROLL, settings.readingMode)
        assertTrue(settings.publisherStyles)

        viewModel.onSettingsReset()
        assertEquals(ReaderSettings(), state(viewModel).settings)
    }

    @Test
    fun `spacing and alignment switch publisher styles off, saying so once`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        runCurrent()

        viewModel.onValueChanged(ReaderValue.LINE_SPACING, 1.8f)
        var state = state(viewModel)
        assertFalse(state.settings.publisherStyles)
        assertTrue(state.showPublisherStylesNotice)

        viewModel.onNoticeShown()
        viewModel.onAlignmentSelected(TextAlignment.JUSTIFIED)
        state = state(viewModel)
        assertEquals(TextAlignment.JUSTIFIED, state.settings.textAlignment)
        assertFalse(state.showPublisherStylesNotice)
    }

    @Test
    fun `hyphenation switches publisher styles off, and a group reset does not`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        runCurrent()

        viewModel.onValueChanged(ReaderValue.FONT_WEIGHT, 500f)
        assertTrue(state(viewModel).settings.publisherStyles)

        viewModel.onHyphenationChanged(true)
        assertFalse(state(viewModel).settings.publisherStyles)
        assertTrue(state(viewModel).showPublisherStylesNotice)

        viewModel.onGroupReset(SettingsGroup.SPACING)
        assertEquals(ReaderSettings(publisherStyles = false), state(viewModel).settings)
    }

    @Test
    fun `choosing what is already chosen leaves publisher styles on`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        runCurrent()

        viewModel.onValueChanged(ReaderValue.LINE_SPACING, 1.4f)
        viewModel.onAlignmentSelected(TextAlignment.START)

        assertTrue(state(viewModel).settings.publisherStyles)
        assertFalse(state(viewModel).showPublisherStylesNotice)
    }

    @Test
    fun `a fixed layout book keeps its tap zones when scrolling is chosen`() = runTest(dispatcher) {
        readerPreferences.settings.value = ReaderSettings(readingMode = ReadingMode.SCROLL)
        reading.result = OpenResult.Opened("session", "Comic", emptyList(), null, isFixedLayout = true)
        val viewModel = viewModel()
        runCurrent()

        viewModel.onPageTapped(0.9f, 0.5f, isRightToLeft = false)

        assertTrue(state(viewModel).command is ReaderCommand.NextPage)
    }

    @Test
    fun `day and night switches to the opposite of what is showing`() = runTest(dispatcher) {
        val viewModel = openViewModel()

        viewModel.onDayNightToggled(isPageDark = false)
        assertEquals(ReaderTheme.NIGHT, state(viewModel).settings.theme)
        viewModel.onDayNightToggled(isPageDark = true)
        assertEquals(ReaderTheme.DAY, state(viewModel).settings.theme)
    }

    @Test
    fun `opening the settings hides the controls, and a tap on the page closes them`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        viewModel.onPageTapped(0.5f, 0.5f, isRightToLeft = false)

        viewModel.onSettingsClick()
        var state = state(viewModel)
        assertTrue(state.isSettingsOpen)
        assertFalse(state.areControlsVisible)

        viewModel.onPageTapped(0.9f, 0.5f, isRightToLeft = false)
        state = state(viewModel)
        assertFalse(state.isSettingsOpen)
        assertNull(state.command)
    }

    @Test
    fun `in scroll mode every tap is for the controls`() = runTest(dispatcher) {
        readerPreferences.settings.value = ReaderSettings(readingMode = ReadingMode.SCROLL)
        val viewModel = openViewModel()
        runCurrent()

        viewModel.onPageTapped(0.9f, 0.5f, isRightToLeft = false)

        assertNull(state(viewModel).command)
        assertTrue(state(viewModel).areControlsVisible)
    }

    @Test
    fun `side taps turn pages and the middle toggles controls`() = runTest(dispatcher) {
        val viewModel = openViewModel()

        viewModel.onPageTapped(0.9f, 0.5f, isRightToLeft = false)
        val command = state(viewModel).command
        assertTrue(command is ReaderCommand.NextPage)
        viewModel.onCommandHandled(checkNotNull(command).id)
        assertNull(state(viewModel).command)

        viewModel.onPageTapped(0.5f, 0.5f, isRightToLeft = false)
        assertTrue(state(viewModel).areControlsVisible)
    }

    @Test
    fun `tap zones can be turned off, and volume keys still turn`() = runTest(dispatcher) {
        val viewModel = openViewModel(
            AppSettings(tapZones = TapZonePreset.OFF.zones, volumeUpAction = ReaderAction.PREVIOUS_PAGE)
        )

        viewModel.onPageTapped(0.9f, 0.5f, isRightToLeft = false)
        assertNull(state(viewModel).command)
        assertTrue(state(viewModel).areControlsVisible)

        viewModel.onVolumeKey(isVolumeDown = false)
        assertTrue(state(viewModel).command is ReaderCommand.PreviousPage)
        assertEquals(ReaderAction.PREVIOUS_PAGE, state(viewModel).volumeUpAction)
    }

    @Test
    fun `a swipe and a status bar long press run their actions`() = runTest(dispatcher) {
        val viewModel = openViewModel(AppSettings(swipeUpAction = ReaderAction.CONTENTS))

        viewModel.onPageSwiped(up = false)
        assertFalse(state(viewModel).isContentsOpen)
        viewModel.onPageSwiped(up = true)
        assertTrue(state(viewModel).isContentsOpen)

        // The middle of the status bar opens the display settings unless changed.
        viewModel.onStatusBarHeld(1)
        assertTrue(state(viewModel).isSettingsOpen)
    }

    @Test
    fun `auto-scroll starts only on scrolled pages, and says so otherwise`() = runTest(dispatcher) {
        val viewModel = openViewModel()

        viewModel.onAutoScrollToggled()
        assertNull(state(viewModel).autoScroll)
        assertTrue(state(viewModel).showAutoScrollNotice)

        viewModel.onAutoScrollModeAccepted()
        assertEquals(AutoScrollState(), state(viewModel).autoScroll)
        assertEquals(ReadingMode.SCROLL, state(viewModel).settings.readingMode)
    }

    @Test
    fun `auto-scroll pauses on leaving and ends when something covers the page`() = runTest(dispatcher) {
        readerPreferences.settings.value = ReaderSettings(readingMode = ReadingMode.SCROLL)
        val viewModel = openViewModel()
        runCurrent()

        viewModel.onAutoScrollToggled()
        viewModel.onStop()
        assertEquals(AutoScrollState(isPaused = true), state(viewModel).autoScroll)
        viewModel.onAutoScrollPlayPause()
        assertEquals(AutoScrollState(), state(viewModel).autoScroll)

        viewModel.onContentsClick()
        runCurrent()
        assertNull(state(viewModel).autoScroll)
    }

    @Test
    fun `holding a volume key repeats only page turns`() = runTest(dispatcher) {
        val viewModel = openViewModel(
            AppSettings(volumeUpAction = ReaderAction.CONTROLS, volumeDownAction = ReaderAction.NEXT_PAGE)
        )

        viewModel.onVolumeKey(isVolumeDown = false)
        viewModel.onVolumeKey(isVolumeDown = false, isRepeat = true)
        assertTrue(state(viewModel).areControlsVisible)

        viewModel.onVolumeKey(isVolumeDown = true, isRepeat = true)
        assertTrue(state(viewModel).command is ReaderCommand.NextPage)
    }

    @Test
    fun `choosing a chapter goes there and offers the way back`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        viewModel.onContentsClick()

        viewModel.onChapterSelected(contents[1])

        var state = state(viewModel)
        assertFalse(state.isContentsOpen)
        assertTrue(state.canJumpBack)
        assertEquals(contents[1].locator, (state.command as ReaderCommand.GoTo).locator)

        viewModel.onJumpBack()
        state = state(viewModel)
        assertFalse(state.canJumpBack)
        assertEquals(testLocator(progression = 0.2), (state.command as ReaderCommand.GoTo).locator)
    }

    @Test
    fun `dragging the slider moves the page and remembers where the drag began`() = runTest(dispatcher) {
        val viewModel = openViewModel()

        viewModel.onSliderMoved(0.6f)
        runCurrent()
        viewModel.onPositionChanged(testLocator(progression = 0.6), byUser = true)
        viewModel.onSliderMoved(0.8f)

        var state = state(viewModel)
        assertEquals(0.8f, state.sliderProgression)
        assertEquals(0.8, (state.command as ReaderCommand.GoTo).locator.locations.totalProgression!!, 0.001)

        viewModel.onSliderReleased()
        viewModel.onJumpBack()
        state = state(viewModel)
        assertNull(state.sliderProgression)
        assertEquals(testLocator(progression = 0.2), (state.command as ReaderCommand.GoTo).locator)
    }

    @Test
    fun `marks the book finished once the end has stayed on screen`() = runTest(dispatcher) {
        val viewModel = openViewModel()

        viewModel.onEndChanged(true)
        advanceTimeBy(500)
        viewModel.onEndChanged(false)
        advanceTimeBy(2_000)
        assertTrue(reading.finished.isEmpty())

        viewModel.onEndChanged(true)
        advanceTimeBy(1_500)
        viewModel.onEndChanged(true)
        advanceTimeBy(1_500)
        assertEquals(listOf(7L), reading.finished)
    }

    @Test
    fun `dragging past the end does not finish the book until released there`() = runTest(dispatcher) {
        val viewModel = openViewModel()

        viewModel.onSliderMoved(1f)
        viewModel.onEndChanged(true)
        advanceTimeBy(3_000)
        assertTrue(reading.finished.isEmpty())

        viewModel.onSliderReleased()
        advanceTimeBy(1_500)
        assertEquals(listOf(7L), reading.finished)
    }

    @Test
    fun `a jump in a book not read before can still be undone`() = runTest(dispatcher) {
        reading.result = OpenResult.Opened("session", "Middlemarch", contents, null)
        val viewModel = viewModel()
        viewModel.onPositionChanged(testLocator("c0.xhtml"), byUser = false)

        viewModel.onChapterSelected(contents[1])

        assertTrue(state(viewModel).canJumpBack)
    }

    @Test
    fun `a file without a contents entry belongs to the chapter before it`() {
        val order = listOf("c0.xhtml", "c0b.xhtml", "c1.xhtml").map { checkNotNull(Url(it)) }

        assertEquals(0, contents.indexOfChapter(testLocator("c0b.xhtml"), order))
        assertEquals(1, contents.indexOfChapter(testLocator("c1.xhtml"), order))
        assertNull(contents.indexOfChapter(testLocator("elsewhere.xhtml"), order))
    }

    @Test
    fun `the chapter in a file of several follows what is on screen`() {
        val order = listOf("a.xhtml", "b.xhtml").map { checkNotNull(Url(it)) }
        val toc =
            listOf(
                anchored("One", "a.xhtml", "c1"),
                anchored("Two", "b.xhtml", "c2"),
                anchored("Three", "b.xhtml", "c3")
            )
        val here = testLocator("b.xhtml")
        fun find(before: String, vararg shown: String, chosen: Int? = null) =
            toc.indexOfChapter(here, order, ChapterAnchors(before, shown.toList()), chosen)

        assertEquals(1, find("", "c2"))
        assertEquals(1, find("c2"))
        assertEquals(2, find("c2", "c3"))
        // Ahead of the first heading of the file, the chapter before is still being read.
        assertEquals(0, find(""))
        // Gone to by name, it stays while its heading shows, though a later one shows too.
        assertEquals(1, find("", "c2", "c3", chosen = 1))
        assertEquals(2, find("c2", "c3", chosen = 1))
    }

    private fun anchored(title: String, href: String, id: String): TocEntry {
        val locator = testLocator(href)
        return TocEntry(title, 0, locator.copy(locations = locator.locations.copy(fragments = listOf(id))))
    }

    @Test
    fun `locating a missing file opens it`() = runTest(dispatcher) {
        reading.result = OpenResult.Missing
        val viewModel = viewModel()

        books.relocateResult = RelocateResult.FAILED
        viewModel.onFileLocated("content://wrong")
        assertEquals(RelocateResult.FAILED, state(viewModel).locateResult)
        assertEquals(ReaderStatus.MISSING, state(viewModel).status)

        books.relocateResult = RelocateResult.RELOCATED
        reading.result = OpenResult.Opened("session", "Middlemarch", contents, null)
        viewModel.onFileLocated("content://right")
        assertEquals(ReaderStatus.READING, state(viewModel).status)
    }

    @Test
    fun `the button adds the page with its chapter and words, then takes it away again`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        val position = testLocator("c1.xhtml", 0.6, "Two")
        viewModel.onPositionChanged(position, byUser = true)
        viewModel.onPageShown(ShownPage(position.href, null, "Some words"))

        viewModel.onBookmarkToggled()
        assertTrue(state(viewModel).isBookmarkNoteOpen)
        viewModel.onBookmarkNoteSaved("  ")
        var state = state(viewModel)
        assertFalse(state.isBookmarkNoteOpen)
        val added = state.bookmarks.single()
        assertEquals("Two", added.chapterTitle)
        assertEquals("Some words", added.snippet)
        // An empty note is no note.
        assertNull(added.note)
        assertEquals(listOf(added), state.pageBookmarks)

        viewModel.onBookmarkToggled()
        state = state(viewModel)
        assertTrue(state.bookmarks.isEmpty())
        assertTrue(state.pageBookmarks.isEmpty())
        assertEquals(listOf(added), state.removedBookmarks)

        viewModel.onRemovalUndone()
        state = state(viewModel)
        assertEquals(listOf(added), state.pageBookmarks)
        assertTrue(state.removedBookmarks.isEmpty())
    }

    @Test
    fun `two quick saves add one bookmark, and turning the page unmarks the button`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        viewModel.onPositionChanged(testLocator("c0.xhtml", 0.2), byUser = true)

        viewModel.onBookmarkToggled()
        viewModel.onBookmarkNoteSaved("")
        viewModel.onBookmarkNoteSaved("")
        viewModel.onBookmarkToggled()
        assertEquals(1, state(viewModel).bookmarks.size)
        assertFalse(state(viewModel).isBookmarkNoteOpen)

        viewModel.onPositionChanged(testLocator("c1.xhtml", 0.6), byUser = true)
        assertTrue(state(viewModel).pageBookmarks.isEmpty())
    }

    @Test
    fun `a bookmark keeps its note and the place it was asked for`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        val position = testLocator("c1.xhtml", 0.6, "Two")
        viewModel.onPositionChanged(position, byUser = true)

        viewModel.onBookmarkToggled()
        // The page moving while the note is written does not move the bookmark.
        viewModel.onPositionChanged(testLocator("c1.xhtml", 0.7), byUser = true)
        viewModel.onBookmarkNoteSaved("  Read this again  ")

        val added = state(viewModel).bookmarks.single()
        assertEquals("Read this again", added.note)
        assertEquals(0.6, added.locator.locations.totalProgression!!, 0.0)
    }

    @Test
    fun `cancelling the note adds no bookmark`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        viewModel.onPositionChanged(testLocator("c0.xhtml", 0.2), byUser = true)

        viewModel.onBookmarkToggled()
        viewModel.onBookmarkNoteDismissed()

        assertFalse(state(viewModel).isBookmarkNoteOpen)
        assertTrue(state(viewModel).bookmarks.isEmpty())
    }

    @Test
    fun `measurements of the page just left do not mark the new one`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        fun at(progression: Double) = testLocator("c0.xhtml").copyWithLocations(progression = progression)
        viewModel.onPositionChanged(at(0.0), byUser = true)
        viewModel.onPageShown(ShownPage(at(0.0).href, PageMetrics(page = 0, pageCount = 4), "First page"))
        viewModel.onBookmarkToggled()
        viewModel.onBookmarkNoteSaved("")
        assertEquals(1, state(viewModel).pageBookmarks.size)

        viewModel.onPositionChanged(at(0.5), byUser = true)

        assertTrue(state(viewModel).pageBookmarks.isEmpty())
    }

    @Test
    fun `going to a bookmark saves it, asks for its page and offers the way back`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        bookmarks.add(7, testLocator("c1.xhtml", 0.6), "Two", null)
        val bookmark = state(viewModel).bookmarks.single()
        viewModel.onContentsClick()

        viewModel.onBookmarkSelected(bookmark)

        val state = state(viewModel)
        val command = state.command as ReaderCommand.GoTo
        assertEquals(bookmark.locator, command.locator)
        assertTrue(command.toContainingPage)
        assertEquals(bookmark.locator, reading.saved.last())
        assertTrue(state.canJumpBack)
        assertFalse(state.isContentsOpen)
    }

    @Test
    fun `the way back goes when its time is up, and each jump is counted`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        viewModel.onChapterSelected(contents[1])
        val first = state(viewModel).jumpCount
        viewModel.onChapterSelected(contents[0])
        assertEquals(first + 1, state(viewModel).jumpCount)

        viewModel.onJumpBackExpired()
        val state = state(viewModel)
        assertFalse(state.canJumpBack)
        val command = state.command
        viewModel.onJumpBack()
        assertEquals(command, state(viewModel).command)
    }

    private fun hit(file: String, title: String?, progression: Double = 0.0) =
        SearchHit(testLocator(file, progression, title), "before ", "word", " after")

    @Test
    fun `search waits for typing to pause and needs two characters unless submitted`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        viewModel.onSearchClick()

        viewModel.onSearchQueryChanged("w")
        advanceTimeBy(1_000)
        assertTrue(reading.searches.isEmpty())
        viewModel.onSearchQueryChanged("wo")
        advanceTimeBy(300)
        viewModel.onSearchQueryChanged("wor ")
        advanceTimeBy(600)
        assertEquals(listOf("wor"), reading.searches)

        viewModel.onSearchQueryChanged("x")
        viewModel.onSearchSubmitted()
        viewModel.onSearchSubmitted()
        runCurrent()
        assertEquals(listOf("wor", "x"), reading.searches)
        assertTrue(state(viewModel).search.isDone)
    }

    @Test
    fun `results are grouped by chapter as they arrive, and kept while search is closed`() = runTest(dispatcher) {
        reading.matches = {
            flowOf(listOf(hit("c0.xhtml", "One")), listOf(hit("c1.xhtml", null), hit("c1.xhtml", "Two")))
        }
        val viewModel = openViewModel()
        viewModel.onSearchClick()
        viewModel.onSearchQueryChanged("word")
        advanceTimeBy(600)

        viewModel.onSearchDismissed()
        viewModel.onSearchClick()

        val search = state(viewModel).search
        assertEquals("word", search.query)
        assertEquals(listOf("One", "Two"), search.groups.map { it.title })
        assertEquals(3, search.count)
        assertFalse(search.isSearching)
    }

    @Test
    fun `search stops at the limit and stops reading the book`() = runTest(dispatcher) {
        var batches = 0
        reading.matches = {
            flow {
                repeat(10) {
                    batches++
                    emit(List(200) { hit("c0.xhtml", "One") })
                }
            }
        }
        val viewModel = openViewModel()
        viewModel.onSearchQueryChanged("word")
        advanceTimeBy(600)

        val search = state(viewModel).search
        assertEquals(SEARCH_RESULT_LIMIT, search.count)
        assertTrue(search.isCapped)
        assertEquals(3, batches)
    }

    @Test
    fun `a new query drops the old results, and a failure can be tried again`() = runTest(dispatcher) {
        reading.matches = { flow { throw IOException("unreadable") } }
        val viewModel = openViewModel()
        viewModel.onSearchQueryChanged("word")
        advanceTimeBy(600)
        assertTrue(state(viewModel).search.hasFailed)

        reading.matches = { flowOf(listOf(hit("c0.xhtml", "One"))) }
        viewModel.onSearchSubmitted()
        assertEquals(1, state(viewModel).search.count)
        assertFalse(state(viewModel).search.hasFailed)

        viewModel.onSearchQueryChanged("")
        assertEquals(0, state(viewModel).search.count)
        assertFalse(state(viewModel).search.isDone)
    }

    @Test
    fun `results of a query that was replaced mid search never appear`() = runTest(dispatcher) {
        reading.matches = { query ->
            flow {
                emit(listOf(hit("c0.xhtml", query)))
                delay(5_000)
                emit(listOf(hit("c1.xhtml", query)))
            }
        }
        val viewModel = openViewModel()
        viewModel.onSearchQueryChanged("old")
        advanceTimeBy(600)

        viewModel.onSearchQueryChanged("new")
        advanceTimeBy(10_000)

        assertEquals(listOf("new"), state(viewModel).search.groups.map { it.title })
        assertEquals(2, state(viewModel).search.count)
    }

    @Test
    fun `opening a result goes to it, offers the way back and marks it for a while`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        viewModel.onSearchClick()
        val found = hit("c1.xhtml", "Two", 0.6)

        viewModel.onSearchResultSelected(found)

        var state = state(viewModel)
        val command = state.command as ReaderCommand.GoTo
        assertEquals(found.locator, command.locator)
        assertFalse(command.toContainingPage)
        assertEquals(found.locator.href, reading.saved.last().href)
        assertNull(reading.saved.last().text.highlight)
        assertFalse(state.search.isOpen)
        assertTrue(state.canJumpBack)
        assertEquals(found.locator, state.highlight)

        advanceTimeBy(5_000)
        state = state(viewModel)
        assertNull(state.highlight)
    }

    @Test
    fun `coming from Book details opens the bookmarks once`() = runTest(dispatcher) {
        val handle = SavedStateHandle(
            mapOf(ReaderViewModel.KEY_BOOK_ID to 7L, ReaderViewModel.KEY_OPEN_BOOKMARKS to true)
        )
        val first = state(viewModel(handle = handle))
        assertTrue(first.isContentsOpen)
        assertEquals(ContentsTab.BOOKMARKS, first.contentsTab)

        assertFalse(state(viewModel(handle = handle)).isContentsOpen)
    }

    @Test
    fun `coming from the Bookmarks screen goes to that bookmark once, and ignores a deleted one`() =
        runTest(dispatcher) {
            val target = testLocator("c1.xhtml", 0.5)
            bookmarks.add(7, target, "Two", null)
            val id = bookmarks.bookmarks.value.single().id
            val handle = SavedStateHandle(
                mapOf(ReaderViewModel.KEY_BOOK_ID to 7L, ReaderViewModel.KEY_BOOKMARK_ID to id)
            )

            val command = state(openViewModel(handle = handle)).command
            assertTrue(command is ReaderCommand.GoTo && command.locator == target)
            // Rotation or process death must not jump again.
            assertFalse(handle.contains(ReaderViewModel.KEY_BOOKMARK_ID))

            bookmarks.delete(bookmarks.bookmarks.value)
            val deleted = SavedStateHandle(
                mapOf(ReaderViewModel.KEY_BOOK_ID to 7L, ReaderViewModel.KEY_BOOKMARK_ID to id)
            )
            assertNull(state(openViewModel(handle = deleted)).command)
        }

    @Test
    fun `each tab of the contents keeps its own search, and opening starts clean`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        viewModel.onContentsClick()
        viewModel.onContentsQueryChanged(ContentsTab.CHAPTERS, "two")
        viewModel.onContentsQueryChanged(ContentsTab.BOOKMARKS, "note")
        viewModel.onContentsQueryChanged(ContentsTab.HIGHLIGHTS, "words")

        val typed = state(viewModel)
        assertEquals("two", typed.chaptersQuery)
        assertEquals("note", typed.bookmarksQuery)
        assertEquals("words", typed.highlightsQuery)

        viewModel.onContentsDismissed()
        viewModel.onContentsClick()
        val reopened = state(viewModel)
        assertEquals("", reopened.chaptersQuery)
        assertEquals("", reopened.bookmarksQuery)
        assertEquals("", reopened.highlightsQuery)
    }

    @Test
    fun `highlighting a passage adds it in the last color, with a notice that undoes it`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        val passage = testLocator("c0.xhtml", 0.3)

        viewModel.onHighlightRequested(passage, " Some words ", withNote = false)
        val added = state(viewModel)

        assertEquals(listOf("Some words"), added.highlights.map { it.text })
        assertEquals(HighlightColor.YELLOW, added.highlights.single().color)
        assertTrue(added.highlightNotice is HighlightNotice.Added)
        assertNull(added.openHighlightId)

        viewModel.onHighlightNoticeUndone()
        assertTrue(state(viewModel).highlights.isEmpty())
        assertNull(state(viewModel).highlightNotice)
    }

    @Test
    fun `a note opens the sheet of the new highlight, and blank words are not marked`() = runTest(dispatcher) {
        val viewModel = openViewModel()

        viewModel.onHighlightRequested(testLocator("c0.xhtml", 0.1), "   ", withNote = true)
        assertTrue(state(viewModel).highlights.isEmpty())

        viewModel.onHighlightRequested(testLocator("c0.xhtml", 0.3), "Some words", withNote = true)
        val state = state(viewModel)

        assertEquals(state.highlights.single().id, state.openHighlightId)
        assertNull(state.highlightNotice)
        assertTrue(state.focusesHighlightNote)

        viewModel.onHighlightNoteFocused()
        assertFalse(state(viewModel).focusesHighlightNote)
    }

    @Test
    fun `tapping a highlight opens its sheet without the keyboard`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        viewModel.onHighlightRequested(testLocator("c0.xhtml", 0.3), "Some words", withNote = true)
        viewModel.onHighlightSheetDismissed()

        viewModel.onHighlightTapped(state(viewModel).highlights.single().id)

        assertFalse(state(viewModel).focusesHighlightNote)
    }

    @Test
    fun `color, note and removal of a highlight, and the color chosen last is used next`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        viewModel.onHighlightRequested(testLocator("c0.xhtml", 0.3), "First", withNote = false)
        val first = state(viewModel).highlights.single()

        viewModel.onHighlightColorSelected(first.id, HighlightColor.PINK)
        viewModel.onHighlightNoteChanged(first.id, "  Remember  ")
        viewModel.onHighlightRequested(testLocator("c0.xhtml", 0.6), "Second", withNote = false)
        val marked = state(viewModel)

        assertEquals(HighlightColor.PINK, marked.highlights.first { it.text == "First" }.color)
        assertEquals("Remember", marked.highlights.first { it.text == "First" }.note)
        assertEquals(HighlightColor.PINK, marked.highlights.first { it.text == "Second" }.color)

        viewModel.onHighlightTapped(first.id)
        assertEquals(first.id, state(viewModel).openHighlightId)
        viewModel.onHighlightDeleted(state(viewModel).highlights.first { it.id == first.id })
        val removed = state(viewModel)
        assertNull(removed.openHighlightId)
        assertEquals(listOf("Second"), removed.highlights.map { it.text })

        viewModel.onHighlightNoticeUndone()
        assertEquals(setOf("First", "Second"), state(viewModel).highlights.map { it.text }.toSet())
    }

    @Test
    fun `the style and color picked last are used for the next highlight`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        viewModel.onHighlightRequested(testLocator("c0.xhtml", 0.3), "First", withNote = false)
        val first = state(viewModel).highlights.single()

        viewModel.onHighlightStyleSelected(first.id, HighlightStyle.SQUIGGLY)
        viewModel.onHighlightColorSelected(first.id, HighlightColor.BLUE)
        viewModel.onHighlightRequested(testLocator("c0.xhtml", 0.6), "Second", withNote = false)

        val marked = state(viewModel).highlights
        assertEquals(
            listOf(HighlightStyle.SQUIGGLY, HighlightStyle.SQUIGGLY),
            marked.map { it.style }
        )
        assertEquals(listOf(HighlightColor.BLUE, HighlightColor.BLUE), marked.map { it.color })
    }

    @Test
    fun `choosing a highlight in the list goes to it and closes the sheet`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        val passage = testLocator("c1.xhtml", 0.6)
        viewModel.onHighlightRequested(passage, "Some words", withNote = false)
        viewModel.onContentsClick()

        viewModel.onHighlightSelected(state(viewModel).highlights.single())

        val command = state(viewModel).command
        assertTrue(command is ReaderCommand.GoTo && command.locator == passage)
        assertFalse(state(viewModel).isContentsOpen)
    }

    @Test
    fun `coming from the Bookmarks screen goes to that highlight once`() = runTest(dispatcher) {
        val target = testLocator("c1.xhtml", 0.5)
        val id = highlights.add(7, target, "Some words", HighlightColor.YELLOW).id
        val handle = SavedStateHandle(mapOf(ReaderViewModel.KEY_BOOK_ID to 7L, ReaderViewModel.KEY_HIGHLIGHT_ID to id))

        val command = state(openViewModel(handle = handle)).command

        assertTrue(command is ReaderCommand.GoTo && command.locator == target)
        assertFalse(handle.contains(ReaderViewModel.KEY_HIGHLIGHT_ID))
    }

    @Test
    fun `each tab of the contents is turned around by itself`() = runTest(dispatcher) {
        val viewModel = openViewModel()

        viewModel.onContentsOrderToggled(ContentsTab.BOOKMARKS)

        assertEquals(setOf(ContentsTab.BOOKMARKS), state(viewModel).reversedContentsTabs)

        viewModel.onContentsOrderToggled(ContentsTab.CHAPTERS)
        viewModel.onContentsOrderToggled(ContentsTab.BOOKMARKS)

        assertEquals(setOf(ContentsTab.CHAPTERS), state(viewModel).reversedContentsTabs)
    }

    @Test
    fun `the contents button always opens on contents`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        viewModel.onContentsClick()
        viewModel.onContentsTabSelected(ContentsTab.BOOKMARKS)
        viewModel.onContentsDismissed()

        viewModel.onContentsClick()

        assertEquals(ContentsTab.CHAPTERS, state(viewModel).contentsTab)
    }

    @Test
    fun `a screen reader keeps the controls up, even after a page turn`() = runTest {
        val viewModel = openViewModel()
        runCurrent()

        viewModel.onScreenReaderChanged(true)
        assertTrue(state(viewModel).showsControls)

        viewModel.onPageButtonClick(forward = true)
        runCurrent()
        assertTrue(state(viewModel).command is ReaderCommand.NextPage)
        assertTrue(state(viewModel).showsControls)

        viewModel.onScreenReaderChanged(false)
        runCurrent()
        assertFalse(state(viewModel).showsControls)
    }

    @Test
    fun `taps on the page do nothing while a screen reader is on`() = runTest {
        val viewModel = openViewModel()
        runCurrent()
        viewModel.onScreenReaderChanged(true)

        viewModel.onPageTapped(0.9f, 0.5f, isRightToLeft = false)
        viewModel.onPageTapped(0.5f, 0.5f, isRightToLeft = false)
        runCurrent()

        assertNull(state(viewModel).command)
        assertFalse(state(viewModel).areControlsVisible)
    }

    @Test
    fun `reopens the book when its file changes or goes missing while it is being read`() = runTest {
        val viewModel = openViewModel()
        books.emit(listOf(testBook(id = 7)))
        assertEquals(ReaderStatus.READING, state(viewModel).status)

        // Found again somewhere else, from the details over the reader.
        reading.result = OpenResult.Opened("second", "Middlemarch", contents, null)
        books.emit(listOf(testBook(id = 7).copy(uri = "content://moved")))
        assertEquals("second", state(viewModel).sessionId)
        assertEquals(listOf("session"), reading.closed)

        reading.result = OpenResult.Missing
        books.emit(listOf(testBook(id = 7).copy(uri = "content://moved", isMissing = true)))
        assertEquals(ReaderStatus.MISSING, state(viewModel).status)
        assertEquals(listOf("session", "second"), reading.closed)
    }

    @Test
    fun `applying a look sets everything at once and can be undone`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        runCurrent()
        viewModel.onThemeSelected(ReaderTheme.SEPIA)
        val before = state(viewModel).settings

        viewModel.onLookApplied(BuiltInLook.MIDNIGHT.style)

        assertTrue(state(viewModel).settings.isShowing(BuiltInLook.MIDNIGHT.style))
        assertEquals(LookNotice.Applied(before), state(viewModel).lookNotice)

        viewModel.onLookNoticeUndone()

        assertEquals(before, state(viewModel).settings)
        assertNull(state(viewModel).lookNotice)
    }

    @Test
    fun `a look is saved, renamed, deleted and brought back where it was`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        runCurrent()

        viewModel.onLookSaved(" First ", BLACK, WHITE)
        runCurrent()
        viewModel.onLookSaved("Second", WHITE, BLACK)
        runCurrent()
        viewModel.onLookRenamed("First", "Second")
        viewModel.onLookRenamed("First", "Morning")
        runCurrent()

        assertEquals(listOf("Morning", "Second"), state(viewModel).settings.savedLooks.map { it.name })

        viewModel.onLookDeleted("Morning")
        assertEquals(listOf("Second"), state(viewModel).settings.savedLooks.map { it.name })

        viewModel.onLookNoticeUndone()
        assertEquals(listOf("Morning", "Second"), state(viewModel).settings.savedLooks.map { it.name })
    }

    @Test
    fun `picking colors picks the custom page`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        runCurrent()

        viewModel.onColorsChanged(WHITE, BLACK)

        val settings = state(viewModel).settings
        assertEquals(ReaderTheme.CUSTOM, settings.theme)
        assertEquals(WHITE to BLACK, settings.textColor to settings.pageColor)
    }

    @Test
    fun `a brightness swipe shows as it moves and is kept when the finger lifts`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        runCurrent()

        viewModel.onBrightnessDragged(0.25f, from = 0.5f)
        viewModel.onBrightnessDragged(-5f, from = 0.9f)

        assertEquals(MIN_BRIGHTNESS, state(viewModel).brightnessDrag)
        assertNull(readerPreferences.settings.value.brightness)

        viewModel.onBrightnessDragEnded()

        assertNull(state(viewModel).brightnessDrag)
        assertEquals(MIN_BRIGHTNESS, state(viewModel).settings.brightness)
    }

    @Test
    fun `status bar items are switched one at a time`() = runTest(dispatcher) {
        val viewModel = openViewModel()
        runCurrent()

        viewModel.onStatusItemToggled(StatusItem.CLOCK)
        assertFalse(StatusItem.CLOCK in state(viewModel).settings.statusItems)

        viewModel.onStatusItemToggled(StatusItem.CLOCK)
        assertTrue(StatusItem.CLOCK in state(viewModel).settings.statusItems)
    }
}
