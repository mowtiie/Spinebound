package com.mowtiie.spinebound.ui.reader

import android.content.res.Configuration
import android.text.format.DateUtils
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.data.readaloud.ReadAloudState
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.theme.SpineboundTheme
import kotlinx.coroutines.delay

private const val FADE_AFTER_MILLIS = 3_000L
private const val FADED_ALPHA = 0.4f

// Stop, the sentences either side and the voice in a floating toolbar, with play and pause beside it.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ReadAloudBar(
    speech: ReadAloudState,
    isFollowing: Boolean,
    actions: ReaderActions,
    modifier: Modifier = Modifier
) {
    var isFaded by remember { mutableStateOf(false) }
    // Out of the way of the words once it has been left alone.
    LaunchedEffect(speech.isPlaying, isFollowing) {
        isFaded = false
        if (speech.isPlaying && isFollowing) {
            delay(FADE_AFTER_MILLIS)
            isFaded = true
        }
    }
    val alpha by animateFloatAsState(if (isFaded) FADED_ALPHA else 1f, label = "readAloudFade")
    val label = stringResource(if (speech.isPlaying) R.string.read_aloud_pause else R.string.read_aloud_play)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!isFollowing) {
            FilledTonalButton(onClick = actions.onBackToSpeech) {
                Text(stringResource(R.string.read_aloud_back))
            }
        }
        speech.sleepSeconds?.let { SleepTimeLeft(it) }
        HorizontalFloatingToolbar(
            expanded = true,
            floatingActionButton = {
                FloatingToolbarDefaults.VibrantFloatingActionButton(onClick = actions.onReadAloudPlayPause) {
                    Icon(
                        painterResource(if (speech.isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow),
                        label
                    )
                }
            },
            modifier = Modifier.alpha(alpha),
            colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors()
        ) {
            TooltipIconButton(R.drawable.ic_close, stringResource(R.string.read_aloud_stop), actions.onReadAloudStop)
            TooltipIconButton(
                icon = R.drawable.ic_skip_previous,
                label = stringResource(R.string.read_aloud_previous),
                onClick = actions.onReadAloudPrevious,
                enabled = !speech.isStarting
            )
            TooltipIconButton(
                icon = R.drawable.ic_skip_next,
                label = stringResource(R.string.read_aloud_next),
                onClick = actions.onReadAloudNext,
                enabled = !speech.isStarting
            )
            TooltipIconButton(
                icon = R.drawable.ic_record_voice_over,
                label = stringResource(R.string.read_aloud_voice_settings),
                onClick = actions.onVoiceSettingsClick,
                enabled = !speech.isStarting
            )
        }
    }
}

// Above the toolbar, which has no room for it on a narrow screen.
@Composable
private fun SleepTimeLeft(seconds: Int, modifier: Modifier = Modifier) {
    val time = DateUtils.formatElapsedTime(seconds.toLong())
    val spoken = stringResource(R.string.read_aloud_sleep_left, time)
    Surface(
        modifier = modifier.semantics { contentDescription = spoken },
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.large
    ) {
        Text(
            text = time,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ReadAloudBarPreview() {
    SpineboundTheme {
        ReadAloudBar(
            speech = ReadAloudState(sessionId = "preview", isPlaying = true, sleepSeconds = 754),
            isFollowing = false,
            actions = ReaderActions()
        )
    }
}
