package com.mowtiie.spinebound.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.ui.components.rememberTouchExploration
import kotlinx.coroutines.delay

private const val SHRINK_AFTER_MILLIS = 3_000L

// The play/pause button's size, which it keeps: left to itself the toolbar makes a lone button larger.
internal val BarButtonSize = 56.dp

// Whether a floating bar is down to its play/pause button, out of the way of the words: once it has been left
// alone for a while with something running. A change in any of touches brings it back for that long again. Never
// with a screen reader, which needs the buttons to stay where they are.
@Composable
internal fun rememberIsBarShrunk(isRunning: Boolean, vararg touches: Any): Boolean {
    val isScreenReaderOn = rememberTouchExploration()
    var isShrunk by remember { mutableStateOf(false) }
    LaunchedEffect(isRunning, isScreenReaderOn, *touches) {
        isShrunk = false
        if (isRunning && !isScreenReaderOn) {
            delay(SHRINK_AFTER_MILLIS)
            isShrunk = true
        }
    }
    return isRunning && isShrunk
}
