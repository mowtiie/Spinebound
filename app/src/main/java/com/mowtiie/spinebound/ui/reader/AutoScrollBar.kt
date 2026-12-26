package com.mowtiie.spinebound.ui.reader

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.AUTO_SCROLL_SPEEDS
import com.mowtiie.spinebound.ui.components.TooltipIconButton

// Stop and speed in a floating toolbar, with play and pause on a button of its own beside it.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AutoScrollBar(
    state: AutoScrollState,
    speed: Int,
    actions: ReaderActions,
    modifier: Modifier = Modifier,
    pageTaps: Int = 0
) {
    val isShrunk = rememberIsBarShrunk(!state.isPaused, speed, pageTaps)
    val label = stringResource(if (state.isPaused) R.string.auto_scroll_play else R.string.auto_scroll_pause)

    HorizontalFloatingToolbar(
        expanded = !isShrunk,
        floatingActionButton = {
            FloatingToolbarDefaults.VibrantFloatingActionButton(
                onClick = actions.onAutoScrollPlayPause,
                modifier = Modifier.requiredSize(BarButtonSize)
            ) {
                Icon(painterResource(if (state.isPaused) R.drawable.ic_play_arrow else R.drawable.ic_pause), label)
            }
        },
        modifier = modifier,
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
