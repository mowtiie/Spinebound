package com.mowtiie.spinebound.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

// For labels in places with no width for very large text, which would break their words apart.
@Composable
fun CappedFontScale(isCapped: Boolean = true, maxScale: Float = MAX_FONT_SCALE, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val fontScale = if (isCapped) density.fontScale.coerceAtMost(maxScale) else density.fontScale
    CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale), content = content)
}

private const val MAX_FONT_SCALE = 1.3f
