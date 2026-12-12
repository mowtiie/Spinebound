package com.mowtiie.spinebound.ui.reader

import androidx.annotation.ColorInt
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.HighlightColor

// Highlighter pens: the same on every page theme, since they are drawn translucent over the text and read well on
// light, sepia and dark pages alike. They are the book's content, not the app's theme.
private val YELLOW = Color(0xFFFFD54F)
private val GREEN = Color(0xFF81C784)
private val BLUE = Color(0xFF64B5F6)
private val PINK = Color(0xFFF48FB1)

internal fun HighlightColor.color(): Color = when (this) {
    HighlightColor.YELLOW -> YELLOW
    HighlightColor.GREEN -> GREEN
    HighlightColor.BLUE -> BLUE
    HighlightColor.PINK -> PINK
}

@ColorInt
internal fun HighlightColor.tint(): Int = color().toArgb()

@StringRes
internal fun HighlightColor.label(): Int = when (this) {
    HighlightColor.YELLOW -> R.string.highlight_color_yellow
    HighlightColor.GREEN -> R.string.highlight_color_green
    HighlightColor.BLUE -> R.string.highlight_color_blue
    HighlightColor.PINK -> R.string.highlight_color_pink
}
