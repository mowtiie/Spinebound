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

// The note icon's ink, chosen to stand out from each page color.
private val NOTE_INK_DAY = Color(0xFF5F6368)
private val NOTE_INK_SEPIA = Color(0xFF6B5844)
private val NOTE_INK_NIGHT = Color(0xFFC4C7C5)

// A custom page takes its own text color, which the reader chose to stand out from it.
@ColorInt
internal fun noteMarkTint(appearance: ReaderAppearance): Int = if (appearance.isCustomColors) {
    appearance.textColor
} else {
    when (appearance.theme) {
        PageTheme.DAY -> NOTE_INK_DAY
        PageTheme.SEPIA -> NOTE_INK_SEPIA
        PageTheme.NIGHT -> NOTE_INK_NIGHT
    }.toArgb()
}

@StringRes
internal fun HighlightColor.label(): Int = when (this) {
    HighlightColor.YELLOW -> R.string.highlight_color_yellow
    HighlightColor.GREEN -> R.string.highlight_color_green
    HighlightColor.BLUE -> R.string.highlight_color_blue
    HighlightColor.PINK -> R.string.highlight_color_pink
}
