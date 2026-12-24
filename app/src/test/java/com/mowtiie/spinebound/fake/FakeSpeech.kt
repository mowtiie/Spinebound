package com.mowtiie.spinebound.fake

import androidx.media3.common.Player
import com.mowtiie.spinebound.data.readaloud.FileStart
import com.mowtiie.spinebound.data.readaloud.ReadAloudHost
import com.mowtiie.spinebound.data.readaloud.Speech
import com.mowtiie.spinebound.data.readaloud.SpeechEngine
import com.mowtiie.spinebound.data.readaloud.SpeechOpening
import com.mowtiie.spinebound.data.readaloud.SpeechSession
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication

class FakeSpeechSession(first: Locator) : SpeechSession {
    override val speech = MutableStateFlow(Speech())
    override val sentence = MutableStateFlow(first)
    override val player: Player? = null
    override var fileStarts = emptyList<FileStart>()
    val calls = mutableListOf<String>()

    override fun play() {
        calls += "play"
        speech.value = Speech(isPlaying = true)
    }

    override fun pause() {
        calls += "pause"
        speech.value = Speech(isPlaying = false)
    }

    override fun previous() {
        calls += "previous"
    }

    override fun next() {
        calls += "next"
    }

    override fun close() {
        calls += "close"
    }
}

class FakeSpeechEngine(var opening: SpeechOpening) : SpeechEngine {
    var hidBook: Boolean? = null
    var stopRequest: () -> Unit = {}

    // Set to hold the engine back while it starts.
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun open(
        publication: Publication,
        from: Locator?,
        hidesBook: Boolean,
        onStopRequested: () -> Unit
    ): SpeechOpening {
        hidBook = hidesBook
        stopRequest = onStopRequested
        gate?.await()
        return opening
    }
}

class FakeReadAloudHost : ReadAloudHost {
    var shown = 0

    override fun show() {
        shown++
    }
}
