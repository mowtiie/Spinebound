package com.mowtiie.spinebound.data.readaloud

import android.app.Application
import android.content.Context
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import com.mowtiie.spinebound.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.readium.navigator.media.common.DefaultMediaMetadataProvider
import org.readium.navigator.media.common.MediaMetadataFactory
import org.readium.navigator.media.common.MediaMetadataProvider
import org.readium.navigator.media.common.MediaNavigator
import org.readium.navigator.media.tts.AndroidTtsNavigator
import org.readium.navigator.media.tts.AndroidTtsNavigatorFactory
import org.readium.navigator.media.tts.TtsNavigator
import org.readium.navigator.media.tts.TtsNavigatorFactory
import org.readium.navigator.media.tts.android.AndroidTtsEngine
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.positionsByReadingOrder
import org.readium.r2.shared.util.getOrElse

@OptIn(ExperimentalReadiumApi::class)
class ReadiumSpeechEngine @Inject constructor(@param:ApplicationContext private val context: Context) : SpeechEngine {
    override suspend fun open(
        publication: Publication,
        from: Locator?,
        hidesBook: Boolean,
        onStopRequested: () -> Unit
    ): SpeechOpening {
        val factory = AndroidTtsNavigatorFactory(
            context as Application,
            publication,
            metadataProvider = if (hidesBook) hiddenMetadata() else DefaultMediaMetadataProvider()
        ) ?: return SpeechOpening.Failed(ReadAloudError.NOT_SUPPORTED)
        val listener = object : TtsNavigator.Listener {
            override fun onStopRequested() = onStopRequested()
        }
        val navigator = factory.createNavigator(listener, from).getOrElse { error ->
            return SpeechOpening.Failed(
                when (error) {
                    is TtsNavigatorFactory.Error.UnsupportedPublication -> ReadAloudError.NOT_SUPPORTED
                    is TtsNavigatorFactory.Error.EngineInitialization -> ReadAloudError.NO_ENGINE
                }
            )
        }
        val fileStarts = publication.readingOrder.zip(publication.positionsByReadingOrder())
            .mapNotNull { (link, positions) ->
                positions.firstOrNull()?.locations?.totalProgression?.let { FileStart(link.url(), it) }
            }
        return SpeechOpening.Opened(NavigatorSpeechSession(navigator, fileStarts))
    }

    // Only the app's name, for someone who locks the app or blocks screenshots.
    private fun hiddenMetadata() = MediaMetadataProvider {
        val metadata = MediaMetadata.Builder().setTitle(context.getString(R.string.app_name)).build()
        object : MediaMetadataFactory {
            override suspend fun publicationMetadata() = metadata

            override suspend fun resourceMetadata(index: Int) = metadata
        }
    }
}

@OptIn(ExperimentalReadiumApi::class)
private class NavigatorSpeechSession(
    private val navigator: AndroidTtsNavigator,
    override val fileStarts: List<FileStart>
) : SpeechSession {
    private val scope: CoroutineScope = MainScope()

    override val speech: StateFlow<Speech> = navigator.playback
        .map { it.toSpeech() }
        .stateIn(scope, SharingStarted.Eagerly, navigator.playback.value.toSpeech())

    override val sentence: StateFlow<Locator> = navigator.location
        .map { it.utteranceLocator }
        .stateIn(scope, SharingStarted.Eagerly, navigator.location.value.utteranceLocator)

    override val player: Player = navigator.asMedia3Player()

    override fun play() = navigator.play()

    override fun pause() = navigator.pause()

    override fun previous() = navigator.skipToPreviousUtterance()

    override fun next() = navigator.skipToNextUtterance()

    override fun close() {
        scope.cancel()
        navigator.close()
    }

    private fun TtsNavigator.Playback.toSpeech(): Speech {
        val failure = (state as? TtsNavigator.State.Failure)?.error
        return Speech(
            isPlaying = playWhenReady && state is MediaNavigator.State.Ready,
            isEnded = state is MediaNavigator.State.Ended,
            error = failure?.let { it.toReadAloudError() }
        )
    }

    private fun TtsNavigator.Error.toReadAloudError() =
        if ((this as? TtsNavigator.Error.EngineError<*>)?.cause is AndroidTtsEngine.Error.LanguageMissingData) {
            ReadAloudError.VOICE_MISSING
        } else {
            ReadAloudError.FAILED
        }
}
