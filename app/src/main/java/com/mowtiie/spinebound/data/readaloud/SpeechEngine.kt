package com.mowtiie.spinebound.data.readaloud

import androidx.media3.common.Player
import com.mowtiie.spinebound.domain.model.SpeechVoice
import kotlinx.coroutines.flow.StateFlow
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.Url

enum class ReadAloudError {
    // The book has no text that can be spoken.
    NOT_SUPPORTED,

    // The device has no text-to-speech engine that works.
    NO_ENGINE,

    // The voice for the book's language is not installed.
    VOICE_MISSING,
    FAILED
}

data class Speech(val isPlaying: Boolean = false, val isEnded: Boolean = false, val error: ReadAloudError? = null)

// Where one of the book's files starts, as a part 0..1 of the whole book.
data class FileStart(val href: Url, val progression: Double)

// How it is to sound.
data class SpeechPreferences(val speed: Float, val pitch: Float, val voices: Map<String, String>)

// One book being read aloud. Everything here is called on the main thread.
interface SpeechSession {
    val speech: StateFlow<Speech>

    // The sentence being spoken, or about to be.
    val sentence: StateFlow<Locator>

    // For the notification and headset buttons.
    val player: Player?

    // In reading order.
    val fileStarts: List<FileStart>

    // The book's language, as a code without a region, and the voices the device has for it.
    val language: String?

    val voices: List<SpeechVoice>

    fun submit(preferences: SpeechPreferences)

    fun play()

    fun pause()

    fun previous()

    fun next()

    fun close()
}

sealed interface SpeechOpening {
    data class Opened(val session: SpeechSession) : SpeechOpening

    data class Failed(val error: ReadAloudError) : SpeechOpening
}

interface SpeechEngine {
    // hidesBook keeps the title and cover out of the notification.
    suspend fun open(
        publication: Publication,
        from: Locator?,
        hidesBook: Boolean,
        preferences: SpeechPreferences,
        onStopRequested: () -> Unit
    ): SpeechOpening
}
