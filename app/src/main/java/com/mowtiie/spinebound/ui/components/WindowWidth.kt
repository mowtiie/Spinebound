package com.mowtiie.spinebound.ui.components

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass

// Width a permanent navigation drawer takes from the screens beside it.
val LocalReservedWidth = compositionLocalOf { 0.dp }

private val TWO_PANES_MIN_WIDTH = WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND.dp

// Expanded windows (840dp and up) show a list and its detail side by side, once the permanent drawer, when there
// is one, has taken its share.
@Composable
fun hasRoomForTwoPanes(): Boolean {
    val reserved = LocalReservedWidth.current
    if (reserved == 0.dp) {
        return currentWindowAdaptiveInfoV2().windowSizeClass
            .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)
    }
    val width = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    return width - reserved >= TWO_PANES_MIN_WIDTH
}
