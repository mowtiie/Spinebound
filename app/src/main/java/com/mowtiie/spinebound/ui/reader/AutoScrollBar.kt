package com.mowtiie.spinebound.ui.reader

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.AUTO_SCROLL_SPEEDS
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import kotlinx.coroutines.delay

private const val FADE_AFTER_MILLIS = 3_000L
private const val FADED_ALPHA = 0.4f

// Stop and speed in a floating toolbar, with play and pause on a button of its own beside it.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AutoScrollBar(state: AutoScrollState, speed: Int, actions: ReaderActions, modifier: Modifier = Modifier) {
    var isFaded by remember { mutableStateOf(false) }
    // Out of the way of the words once it has been left alone.
    LaunchedEffect(state.isPaused, speed) {
        isFaded = false
        if (!state.isPaused) {
            delay(FADE_AFTER_MILLIS)
            isFaded = true
        }
    }
    val alpha by animateFloatAsState(if (isFaded) FADED_ALPHA else 1f, label = "autoScrollFade")
    val label = stringResource(if (state.isPaused) R.string.auto_scroll_play else R.string.auto_scroll_pause)

    HorizontalFloatingToolbar(
        expanded = true,
        floatingActionButton = {
            FloatingToolbarDefaults.VibrantFloatingActionButton(onClick = actions.onAutoScrollPlayPause) {
                Icon(painterResource(if (state.isPaused) R.drawable.ic_play_arrow else R.drawable.ic_pause), label)
            }
        },
        modifier = modifier.alpha(alpha),
        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors()
    ) {
        TooltipIconButton(R.drawable.ic_close, stringResource(R.string.auto_scroll_stop), actions.onAutoScrollStop)
        TooltipIconButton(
            icon = R.drawable.ic_remove,
            label = stringResource(R.string.auto_scroll_slower),
            onClick = { actions.onAutoScrollSpeedChanged(speed - 1) },
            enabled = speed > AUTO_SCROLL_SPEEDS.first
        )
        Text(
            text = stringResource(R.string.auto_scroll_speed_value, speed),
            modifier = Modifier.align(Alignment.CenterVertically),
            style = MaterialTheme.typography.labelLarge
        )
        TooltipIconButton(
            icon = R.drawable.ic_add,
            label = stringResource(R.string.auto_scroll_faster),
            onClick = { actions.onAutoScrollSpeedChanged(speed + 1) },
            enabled = speed < AUTO_SCROLL_SPEEDS.last
        )
    }
}
