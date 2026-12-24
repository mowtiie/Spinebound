package com.mowtiie.spinebound.data.readaloud

import com.mowtiie.spinebound.core.MainDispatcher
import com.mowtiie.spinebound.data.preferences.AppPreferencesRepository
import com.mowtiie.spinebound.data.readium.ReaderSession
import com.mowtiie.spinebound.data.readium.ReaderSessionStore
import com.mowtiie.spinebound.data.repository.ReadingRepository
import com.mowtiie.spinebound.domain.model.indexOfChapter
import javax.inject.Inject
import javax.inject.Singleton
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.readium.r2.shared.publication.Locator

// How often the place is saved while sentences go by.
internal const val PLACE_SAVE_INTERVAL_MILLIS = 1_000L

data class ReadAloudState(
    // The reader's session of the book being read, or being started.
    val sessionId: String? = null,
    val isStarting: Boolean = false,
    val isPlaying: Boolean = false,
    val sentence: Locator? = null,
    // Why it did not start, or stopped.
    val error: ReadAloudError? = null
)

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

    fun start(bookId: Long, sessionId: String, from: Locator?) {
        stop()
        val publication = sessions.get(sessionId)?.publication ?: return
        this.bookId = bookId
        saved = null
        mutableState.value = ReadAloudState(sessionId = sessionId, isStarting = true)
        job = scope.launch {
            val settings = preferences.settings.first()
            // Not cancelled half way, which would leave an engine running that nothing closes.
            val opening = withContext(NonCancellable) {
                engine.open(publication, from, settings.appLock || settings.blockScreenshots, ::stop)
            }
            if (!isActive) {
                (opening as? SpeechOpening.Opened)?.session?.close()
                return@launch
            }
            when (opening) {
                is SpeechOpening.Failed -> mutableState.value = ReadAloudState(error = opening.error)
                is SpeechOpening.Opened -> read(opening.session)
            }
        }
    }

    fun playPause() {
        val speech = current.value ?: return
        if (speech.speech.value.isPlaying) speech.pause() else speech.play()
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

    fun onErrorShown() = mutableState.update { it.copy(error = null) }

    private suspend fun read(speech: SpeechSession): Unit = coroutineScope {
        current.value = speech
        speech.play()
        launch {
            // Only the latest of the sentences that went by during the wait is taken.
            speech.sentence.collect { sentence ->
                mutableState.update { it.copy(sentence = sentence) }
                save(speech, sentence)
                delay(PLACE_SAVE_INTERVAL_MILLIS)
            }
        }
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
        mutableState.value = ReadAloudState(error = error)
        running?.cancel()
    }

    private fun save(speech: SpeechSession, sentence: Locator) {
        val sessionId = state.value.sessionId ?: return
        val session = sessions.get(sessionId) ?: return
        val place = sentence.withTotalProgression(speech.fileStarts)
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
