package com.mowtiie.spinebound.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Extra room below a list of search results. Full screen, it reaches the bottom of the window, under the
// navigation bar or the keyboard, which the search bar does not allow for. A docked one stops short of them.
@Composable
fun searchBottomInset(isDocked: Boolean): Dp = if (isDocked) {
    0.dp
} else {
    WindowInsets.navigationBars.union(WindowInsets.ime).asPaddingValues().calculateBottomPadding()
}
