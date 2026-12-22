package com.mowtiie.spinebound.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

// Material's window size classes.
private val MEDIUM_WIDTH = 600.dp
private val EXPANDED_WIDTH = 840.dp
private val LARGE_WIDTH = 1200.dp
private val MEDIUM_HEIGHT = 480.dp

private val PANE_WIDTH = 360.dp
private val LARGE_PANE_WIDTH = 412.dp

enum class NavigationKind {
    MODAL_DRAWER,

    // A slim rail that expands over the content.
    RAIL,

    // A rail that expands beside the content, and stays as it was left.
    WIDE_RAIL
}

// A short window, such as a phone held sideways, has no height for a rail's items.
fun navigationKind(window: DpSize): NavigationKind = when {
    window.width < MEDIUM_WIDTH || window.height < MEDIUM_HEIGHT -> NavigationKind.MODAL_DRAWER
    window.width < LARGE_WIDTH -> NavigationKind.RAIL
    else -> NavigationKind.WIDE_RAIL
}

fun isAtLeastMedium(width: Dp): Boolean = width >= MEDIUM_WIDTH

fun isAtLeastExpanded(width: Dp): Boolean = width >= EXPANDED_WIDTH

// The width of the pane that does not stretch, beside one that does.
fun paneWidth(width: Dp): Dp = if (width >= LARGE_WIDTH) LARGE_PANE_WIDTH else PANE_WIDTH

@Composable
fun windowSize(): DpSize {
    val size = LocalWindowInfo.current.containerSize
    return with(LocalDensity.current) { DpSize(size.width.toDp(), size.height.toDp()) }
}

@Composable
fun isAtLeastMedium(): Boolean = isAtLeastMedium(windowSize().width)

@Composable
fun isAtLeastExpanded(): Boolean = isAtLeastExpanded(windowSize().width)

// Expanded windows show a list and its detail side by side.
@Composable
fun hasRoomForTwoPanes(): Boolean = isAtLeastExpanded()

@Composable
fun screenMargin(): Dp = if (isAtLeastMedium()) 24.dp else 16.dp

// Centered, and no wider than can be read or scanned comfortably.
fun Modifier.capWidth(max: Dp): Modifier = fillMaxWidth().wrapContentWidth().widthIn(max = max).fillMaxWidth()
