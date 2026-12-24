package com.mowtiie.spinebound.data.readaloud

import com.mowtiie.spinebound.core.MainDispatcher
import com.mowtiie.spinebound.data.preferences.AppPreferencesRepository
import com.mowtiie.spinebound.data.readium.ReaderSession
import com.mowtiie.spinebound.data.readium.ReaderSessionStore
import com.mowtiie.spinebound.data.repository.ReadingRepository
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.SleepTimer
import com.mowtiie.spinebound.domain.model.SpeechVoice
import com.mowtiie.spinebound.domain.model.TocEntry
import com.mowtiie.spinebound.domain.model.anchor
import com.mowtiie.spinebound.domain.model.indexOfChapter
import com.mowtiie.spinebound.domain.model.isIn
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.readium.r2.shared.publication.Locator

// How often the place is saved while sentences go by.
internal const val PLACE_SAVE_INTERVAL_MILLIS = 1_000L

data class ReadAloudState(
    // The reader's session of the book being read, or being started.
    val sessionId: String? = null,
    val isStarting: Boolean = false,
    val isPlaying: Boolean = false,
    val sentence: Locator? = null,
    val language: String? = null,
    val voices: List<SpeechVoice> = emptyList(),
    val sleepTimer: SleepTimer = SleepTimer.OFF,
    // Left of a timer that counts minutes; it only counts while reading.
    val sleepSeconds: Int? = null,
    // Why it did not start, or stopped.
    val error: ReadAloudError? = null
) {
    fun isReading(sessionId: String?): Boolean = sessionId != null && this.sessionId == sessionId && error == null
}

// Far more than a paragraph holds, so that a place never found cannot keep skipping.
private const val SKIP_LIMIT = 200
private const val SKIP_TIMEOUT_MILLIS = 1_000L
private const val HEADING_PART_LENGTH = 6

// Reads one book aloud at a time, and keeps its place whether or not the page is drawn.
@Singleton
class ReadAloudController @Inject constructor(
    private val engine: SpeechEngine,
    private val sessions: ReaderSessionStore,
    private val readingRepository: ReadingRepository,
    private val preferences: AppPreferencesRepository,
    private val host: ReadAloudHost,
    @MainDispatcher dispatcher: CoroutineDispatcher
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val mutableState = MutableStateFlow(ReadAloudState())
    val state: StateFlow<ReadAloudState> = mutableState.asStateFlow()

    private val current = MutableStateFlow<SpeechSession?>(null)

    // For the service, which holds the notification while there is one.
    val speech: StateFlow<SpeechSession?> = current.asStateFlow()

    private var job: Job? = null
    private var bookId = 0L

    // So that stopping a paused reading does not put back a place the reader has since moved on from.
    private var saved: Locator? = null

    // Reading starts with the paragraph holding from, and moves on to the sentence where its text begins.
    fun start(bookId: Long, sessionId: String, from: Locator?) {
        stop()
        val session = sessions.get(sessionId) ?: return
        if (session.facts?.isFixedLayout == true) return
        val publication = session.publication
        this.bookId = bookId
        saved = null
        mutableState.value = ReadAloudState(sessionId = sessionId, isStarting = true)
        job = scope.launch {
            val settings = preferences.settings.first()
            // Not cancelled half way, which would leave an engine running that nothing closes.
            val opening = withContext(NonCancellable) {
                val hidesBook = settings.appLock || settings.blockScreenshots
                engine.open(publication, from, hidesBook, settings.speechPreferences(), ::stop)
            }
            if (!isActive) {
                (opening as? SpeechOpening.Opened)?.session?.close()
                return@launch
            }
            when (opening) {
                is SpeechOpening.Failed ->
                    mutableState.value = ReadAloudState(sessionId = sessionId, error = opening.error)

                is SpeechOpening.Opened -> {
                    try {
                        from?.let { skipTo(opening.session, it) }
                    } catch (e: CancellationException) {
                        opening.session.close()
                        throw e
                    }
                    read(opening.session)
                }
            }
        }
    }

    fun playPause() {
        val speech = current.value ?: return
        if (speech.speech.value.isPlaying) speech.pause() else speech.play()
    }

    fun setSleepTimer(timer: SleepTimer) {
        if (state.value.sessionId == null) return
        mutableState.update { it.copy(sleepTimer = timer, sleepSeconds = timer.minutes?.times(60)) }
    }

    fun previous() {
        current.value?.previous()
    }

    fun next() {
        current.value?.next()
    }

    fun stop() = end(error = null)

    // For the reader of this book, which leaves another book's reading alone.
    fun stop(sessionId: String) {
        if (state.value.sessionId == sessionId) stop()
    }

    fun onErrorShown() {
        if (state.value.error != null) mutableState.value = ReadAloudState()
    }

    // The engine starts at the head of a paragraph, which may be well before the words asked for.
    private suspend fun skipTo(speech: SpeechSession, from: Locator) {
        // A place without words cannot be told apart from the head of its paragraph.
        if (from.text.highlight.isNullOrBlank()) return
        val element = speech.sentence.value.cssSelector
        repeat(SKIP_LIMIT) {
            val sentence = speech.sentence.value
            if (sentence.holdsStartOf(from)) return
            speech.next()
            val moved = withTimeoutOrNull(SKIP_TIMEOUT_MILLIS) { speech.sentence.first { it != sentence } }
            if (moved == null) return
            // Past the paragraph without finding it: its end is the closest there is.
            if (moved.cssSelector != element) {
                speech.previous()
                return
            }
        }
    }

    private suspend fun read(speech: SpeechSession): Unit = coroutineScope {
        current.value = speech
        mutableState.update { it.copy(language = speech.language, voices = speech.voices) }
        speech.play()
        launch {
            preferences.settings.map { it.speechPreferences() }.distinctUntilChanged().collect(speech::submit)
        }
        launch { watchSleepTimer(speech) }
        launch {
            // Only the latest of the sentences that went by during the wait is taken.
            speech.sentence.collect { sentence ->
                save(speech, sentence)
                delay(PLACE_SAVE_INTERVAL_MILLIS)
            }
        }
        launch { speech.sentence.collect { raw -> mutableState.update { it.copy(sentence = raw.usableOnPage()) } } }
        var wasPlaying = false
        speech.speech.collect { now ->
            // At every resume, from wherever it came: a long pause can have taken the service away.
            if (now.isPlaying && !wasPlaying) host.show()
            wasPlaying = now.isPlaying
            mutableState.update { it.copy(isStarting = false, isPlaying = now.isPlaying) }
            if (now.isEnded) {
                val finished = bookId
                stop()
                readingRepository.markFinished(finished)
            } else if (now.error != null) {
                end(now.error)
            }
        }
    }

    private suspend fun watchSleepTimer(speech: SpeechSession) = coroutineScope {
        launch {
            // Counts while reading, and starts over when another time is picked.
            state.map { it.isPlaying && it.sleepSeconds != null }.distinctUntilChanged().collectLatest { counts ->
                while (counts) {
                    delay(1_000)
                    val left = (state.value.sleepSeconds ?: break) - 1
                    if (left > 0) {
                        mutableState.update { it.copy(sleepSeconds = left) }
                    } else {
                        sleep(speech)
                    }
                }
            }
        }
        state.map { it.sleepTimer == SleepTimer.END_OF_CHAPTER }.distinctUntilChanged().collectLatest { isSet ->
            if (!isSet) return@collectLatest
            val contents = state.value.sessionId?.let { sessions.get(it) }?.facts?.contents.orEmpty()
            val start = speech.sentence.value
            val entered = start.anchorsAround(contents)
            speech.sentence.first {
                it.href != start.href || !entered.containsAll(it.anchorsAround(contents))
            }
            sleep(speech)
        }
    }

    // Paused, so that the place is kept and play carries on from it.
    private fun sleep(speech: SpeechSession) {
        speech.pause()
        mutableState.update { it.copy(sleepTimer = SleepTimer.OFF, sleepSeconds = null) }
    }

    // The chapters starting partway down the sentence's file that the sentence is inside of, or heads. An anchor
    // on an empty or inline element is in no selector, so the heading's words count as well.
    private fun Locator.anchorsAround(contents: List<TocEntry>): Set<String> {
        val selector = cssSelector.orEmpty()
        val words = text.highlight?.letters().orEmpty()
        return contents.filter { it.isIn(href) }
            .mapNotNull { entry ->
                entry.anchor?.takeIf { anchor ->
                    Regex("#" + Regex.escape(anchor) + "($|[ >:.])").containsMatchIn(selector) ||
                        words.isHeadingOf(entry.title.letters())
                }
            }
            .toSet()
    }

    private fun String.letters() = filter { it.isLetterOrDigit() }.lowercase()

    // A heading can be spoken as two sentences.
    private fun String.isHeadingOf(title: String) =
        isNotEmpty() && (this == title || (length >= HEADING_PART_LENGTH && title.endsWith(this)))

    private val Locator.cssSelector: String? get() = locations.otherLocations["cssSelector"] as? String

    private fun AppSettings.speechPreferences() = SpeechPreferences(readAloudSpeed, readAloudPitch, readAloudVoices)

    private fun end(error: ReadAloudError?) {
        val speech = current.value
        val running = job
        job = null
        if (speech != null) {
            if (speech.sentence.value != saved) save(speech, speech.sentence.value)
            // Before closing, so that the service lets go of the player first.
            current.value = null
            speech.close()
        }
        val sessionId = state.value.sessionId
        mutableState.value =
            if (error == null) ReadAloudState() else ReadAloudState(sessionId = sessionId, error = error)
        running?.cancel()
    }

    private fun save(speech: SpeechSession, sentence: Locator) {
        val sessionId = state.value.sessionId ?: return
        val session = sessions.get(sessionId) ?: return
        val place = sentence.usableOnPage().withTotalProgression(speech.fileStarts)
        // Saving without it would put the book back to 0%.
        if (place.locations.totalProgression == null) return
        saved = sentence
        readingRepository.savePosition(bookId, sessionId, place.copy(title = session.chapterTitle(place)))
    }

    // Saved as the reader saves it, for Book details to show beside the progress. A sentence cannot say which of
    // several chapters in one file it is in, so the title last saved for that file stands.
    private fun ReaderSession.chapterTitle(place: Locator): String? = position?.takeIf { it.href == place.href }?.title
        ?: place.title
        ?: facts?.let { it.contents.indexOfChapter(place, it.readingOrder)?.let { i -> it.contents[i].title } }
}

// A spoken sentence can say how far into its file it is but not how far into the book, which saving would take
// for the very start.
internal fun Locator.withTotalProgression(files: List<FileStart>): Locator {
    if (locations.totalProgression != null) return this
    val index = files.indexOfFirst { it.href.isEquivalent(href) }
    if (index < 0) return this
    val start = files[index].progression
    val end = files.getOrNull(index + 1)?.progression ?: 1.0
    val total = start + (end - start) * (locations.progression ?: 0.0)
    return copyWithLocations(totalProgression = total.coerceIn(0.0, 1.0))
}
