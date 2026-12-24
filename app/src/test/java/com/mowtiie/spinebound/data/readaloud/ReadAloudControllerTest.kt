package com.mowtiie.spinebound.data.readaloud

import com.mowtiie.spinebound.data.readium.BookFacts
import com.mowtiie.spinebound.data.readium.ReaderSession
import com.mowtiie.spinebound.data.readium.ReaderSessionStore
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.TocEntry
import com.mowtiie.spinebound.fake.FakeAppPreferencesRepository
import com.mowtiie.spinebound.fake.FakeReadAloudHost
import com.mowtiie.spinebound.fake.FakeReadingRepository
import com.mowtiie.spinebound.fake.FakeSpeechEngine
import com.mowtiie.spinebound.fake.FakeSpeechSession
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.LocalizedString
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Manifest
import org.readium.r2.shared.publication.Metadata
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.mediatype.MediaType
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ReadAloudControllerTest {
    private val speech = FakeSpeechSession(sentence(0.0))
    private val engine = FakeSpeechEngine(SpeechOpening.Opened(speech))
    private val reading = FakeReadingRepository()
    private val preferences = FakeAppPreferencesRepository()
    private val host = FakeReadAloudHost()

    init {
        speech.fileStarts = listOf(file("a.xhtml", 0.0), file("b.xhtml", 0.4), file("c.xhtml", 0.8))
    }

    private fun TestScope.controller(facts: BookFacts? = null): ReadAloudController {
        val sessions = ReaderSessionStore(backgroundScope)
        val publication = Publication(Manifest(metadata = Metadata(localizedTitle = LocalizedString("Book"))))
        sessionId = sessions.add(ReaderSession(publication, null, facts = facts))
        return ReadAloudController(
            engine,
            sessions,
            reading,
            preferences,
            host,
            UnconfinedTestDispatcher(testScheduler)
        )
    }

    private var sessionId = ""

    private suspend fun TestScope.started(
        settings: AppSettings = AppSettings(),
        facts: BookFacts? = null
    ): ReadAloudController {
        val controller = controller(facts)
        preferences.emit(settings)
        controller.start(7, sessionId, null)
        runCurrent()
        return controller
    }

    private fun sentence(progression: Double, href: String = "b.xhtml") = Locator(
        href = checkNotNull(Url(href)),
        mediaType = MediaType.XHTML,
        locations = Locator.Locations(progression = progression)
    )

    @Test
    fun `starting plays and shows the notification`() = runTest {
        val controller = started()

        assertEquals(listOf("play"), speech.calls)
        assertEquals(1, host.shown)
        assertEquals(sessionId, controller.state.value.sessionId)
        assertTrue(controller.state.value.isPlaying)
    }

    @Test
    fun `play, pause and skipping reach the engine`() = runTest {
        val controller = started()

        controller.playPause()
        controller.playPause()
        controller.next()
        controller.previous()

        assertEquals(listOf("play", "pause", "play", "next", "previous"), speech.calls)
    }

    @Test
    fun `the book is hidden from the notification under app lock or blocked screenshots`() = runTest {
        started()
        assertEquals(false, engine.hidBook)

        started(AppSettings(appLock = true))
        assertEquals(true, engine.hidBook)

        started(AppSettings(blockScreenshots = true))
        assertEquals(true, engine.hidBook)
    }

    @Test
    fun `the place is saved about once a second with how far into the book it is`() = runTest {
        started()
        assertEquals(0.4, reading.saved.single().locations.totalProgression!!, 0.001)

        speech.sentence.value = sentence(0.25)
        speech.sentence.value = sentence(0.5)
        advanceTimeBy(PLACE_SAVE_INTERVAL_MILLIS + 1)

        // Only the latest of those gone by in between.
        assertEquals(2, reading.saved.size)
        assertEquals(0.6, reading.saved.last().locations.totalProgression!!, 0.001)
    }

    @Test
    fun `stopping saves where it got to and closes the engine`() = runTest {
        val controller = started()
        speech.sentence.value = sentence(0.5)

        controller.stop()

        assertEquals(0.5, reading.saved.last().locations.progression!!, 0.0)
        assertEquals("close", speech.calls.last())
        assertNull(controller.speech.value)
        assertEquals(ReadAloudState(), controller.state.value)
    }

    @Test
    fun `stopping while paused leaves a place read on to by hand`() = runTest {
        val controller = started()
        controller.playPause()
        reading.saved += sentence(0.9)

        controller.stop()

        assertEquals(0.9, reading.saved.last().locations.progression!!, 0.0)
    }

    @Test
    fun `resuming brings the notification back`() = runTest {
        val controller = started()

        controller.playPause()
        speech.play()

        assertEquals(2, host.shown)
    }

    @Test
    fun `the chapter's title is saved with the place`() = runTest {
        val order = listOf(checkNotNull(Url("a.xhtml")), checkNotNull(Url("b.xhtml")))
        val contents = listOf(TocEntry("Two", 0, sentence(0.0)))
        started(facts = BookFacts(contents, order, false, false, false))

        assertEquals("Two", reading.saved.single().title)
    }

    @Test
    fun `a sentence that cannot be placed in the book is not saved`() = runTest {
        speech.sentence.value = sentence(0.5, "elsewhere.xhtml")
        val controller = started()

        controller.stop()

        assertTrue(reading.saved.isEmpty())
    }

    @Test
    fun `only the book's own reader stops it by leaving`() = runTest {
        val controller = started()

        controller.stop("another")
        assertEquals(sessionId, controller.state.value.sessionId)

        controller.stop(sessionId)
        assertNull(controller.state.value.sessionId)
    }

    @Test
    fun `the notification's stop button stops`() = runTest {
        val controller = started()

        engine.stopRequest()

        assertNull(controller.speech.value)
    }

    @Test
    fun `reaching the end marks the book finished`() = runTest {
        val controller = started()

        speech.speech.value = Speech(isEnded = true)

        assertEquals(listOf(7L), reading.finished)
        assertNull(controller.speech.value)
    }

    @Test
    fun `a failure stops and says why, keeping the place`() = runTest {
        val controller = started()

        speech.speech.value = Speech(error = ReadAloudError.VOICE_MISSING)

        assertEquals(ReadAloudError.VOICE_MISSING, controller.state.value.error)
        assertNull(controller.speech.value)
        assertEquals("close", speech.calls.last())
        assertTrue(reading.finished.isEmpty())

        controller.onErrorShown()
        assertNull(controller.state.value.error)
    }

    @Test
    fun `says why when it cannot start`() = runTest {
        engine.opening = SpeechOpening.Failed(ReadAloudError.NO_ENGINE)

        val controller = started()

        assertEquals(ReadAloudState(error = ReadAloudError.NO_ENGINE), controller.state.value)
        assertEquals(0, host.shown)
    }

    @Test
    fun `stopped while the engine starts, the engine is closed and nothing plays`() = runTest {
        engine.gate = CompletableDeferred()
        val controller = started()

        controller.stop()
        engine.gate!!.complete(Unit)
        runCurrent()

        assertEquals(listOf("close"), speech.calls)
        assertEquals(0, host.shown)
    }

    private fun file(href: String, progression: Double) = FileStart(checkNotNull(Url(href)), progression)
}
