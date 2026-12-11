package com.mowtiie.spinebound.ui.reader

import com.mowtiie.spinebound.domain.model.MAX_FONT_SIZE
import com.mowtiie.spinebound.domain.model.MIN_FONT_SIZE
import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.SpacingPreset
import com.mowtiie.spinebound.domain.model.TextAlignment
import kotlin.math.roundToInt

const val FONT_SIZE_STEP = 0.1f

// Sizes are kept on the slider's steps, so repeated changes do not collect rounding errors.
fun snapFontSize(size: Float): Float =
    ((size / FONT_SIZE_STEP).roundToInt() / 10f).coerceIn(MIN_FONT_SIZE, MAX_FONT_SIZE)

enum class PageTheme { DAY, SEPIA, NIGHT }

// How the page is to be drawn: the reader settings resolved against the app theme and the window.
data class ReaderAppearance(
    val theme: PageTheme = PageTheme.DAY,
    val fontSize: Float = 1f,
    val font: ReaderFont = ReaderFont.PUBLISHER_DEFAULT,
    // Null leaves the book's own value.
    val lineHeight: Float? = null,
    val alignment: TextAlignment? = null,
    val pageMargins: Float = 1f,
    val isScrolling: Boolean = false,
    val publisherStyles: Boolean = true,
    val isWideLandscape: Boolean = false,
    // The page is laid out between the controls, and moves made by the screen reader are the reader's.
    val isScreenReaderOn: Boolean = false
) {
    // Only pages come in pairs; a scrolled book is always one column.
    val hasTwoPages: Boolean get() = isWideLandscape && !isScrolling
}

fun readerAppearance(
    settings: ReaderSettings,
    isAppDark: Boolean,
    isWideLandscape: Boolean,
    isFixedLayout: Boolean = false,
    isScreenReaderOn: Boolean = false
) = ReaderAppearance(
    theme = when (settings.theme) {
        ReaderTheme.AUTO -> if (isAppDark) PageTheme.NIGHT else PageTheme.DAY
        ReaderTheme.DAY -> PageTheme.DAY
        ReaderTheme.SEPIA -> PageTheme.SEPIA
        ReaderTheme.NIGHT -> PageTheme.NIGHT
    },
    fontSize = settings.fontSize,
    font = settings.font,
    // Readium ignores these two while the book's styles are on.
    lineHeight = when (settings.lineSpacing) {
        SpacingPreset.COMPACT -> 1.2f
        SpacingPreset.NORMAL -> 1.4f
        SpacingPreset.RELAXED -> 1.8f
    }.takeUnless { settings.publisherStyles },
    alignment = settings.textAlignment.takeUnless { settings.publisherStyles },
    pageMargins = when (settings.pageMargins) {
        SpacingPreset.COMPACT -> 0.5f
        SpacingPreset.NORMAL -> 1f
        SpacingPreset.RELAXED -> 2f
    },
    isScrolling = settings.readingMode == ReadingMode.SCROLL && !isFixedLayout,
    publisherStyles = settings.publisherStyles,
    isWideLandscape = isWideLandscape,
    isScreenReaderOn = isScreenReaderOn
)
