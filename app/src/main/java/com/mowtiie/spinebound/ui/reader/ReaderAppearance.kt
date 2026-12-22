package com.mowtiie.spinebound.ui.reader

import com.mowtiie.spinebound.domain.model.MAX_FONT_SIZE
import com.mowtiie.spinebound.domain.model.MIN_FONT_SIZE
import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReaderValue
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.TextAlignment
import kotlin.math.roundToInt

const val FONT_SIZE_STEP = 0.1f

// Sizes are kept on the slider's steps, so repeated changes do not collect rounding errors.
fun snapFontSize(size: Float): Float =
    ((size / FONT_SIZE_STEP).roundToInt() / 10f).coerceIn(MIN_FONT_SIZE, MAX_FONT_SIZE)

// Readium's own themes. A custom page is laid over the day or the night one, whichever it is nearer.
enum class PageTheme(val pageColor: Int, val textColor: Int) {
    DAY(0xFFFFFFFF.toInt(), 0xFF121212.toInt()),
    SEPIA(0xFFFAF4E8.toInt(), 0xFF121212.toInt()),
    NIGHT(0xFF000000.toInt(), 0xFFFEFEFE.toInt())
}

// How the page is to be drawn: the reader settings resolved against the app theme and the window.
data class ReaderAppearance(
    val theme: PageTheme = PageTheme.DAY,
    val pageColor: Int = theme.pageColor,
    val textColor: Int = theme.textColor,
    val isCustomColors: Boolean = false,
    // Takes a strip under the page. Hidden with a screen reader, whose controls lie there.
    val hasStatusBar: Boolean = false,
    val fontSize: Float = 1f,
    val font: ReaderFont = ReaderFont.PUBLISHER_DEFAULT,
    // Null leaves the book's own value.
    val lineHeight: Float? = null,
    val letterSpacing: Float? = null,
    val paragraphSpacing: Float? = null,
    val paragraphIndent: Float? = null,
    val hyphens: Boolean? = null,
    // A multiple of the normal weight.
    val fontWeight: Float? = null,
    val alignment: TextAlignment? = null,
    val pageMargins: Float = 1f,
    // In dp.
    val verticalMargin: Float = ReaderValue.VERTICAL_MARGIN.default,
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
): ReaderAppearance {
    val theme = when (settings.theme) {
        ReaderTheme.AUTO -> if (isAppDark) PageTheme.NIGHT else PageTheme.DAY
        ReaderTheme.DAY -> PageTheme.DAY
        ReaderTheme.SEPIA -> PageTheme.SEPIA
        ReaderTheme.NIGHT -> PageTheme.NIGHT
        ReaderTheme.CUSTOM -> if (isDark(settings.pageColor)) PageTheme.NIGHT else PageTheme.DAY
    }
    val isCustom = settings.theme == ReaderTheme.CUSTOM
    return appearance(settings, theme, isCustom, isWideLandscape, isFixedLayout, isScreenReaderOn)
}

private fun appearance(
    settings: ReaderSettings,
    theme: PageTheme,
    isCustom: Boolean,
    isWideLandscape: Boolean,
    isFixedLayout: Boolean,
    isScreenReaderOn: Boolean
) = ReaderAppearance(
    theme = theme,
    pageColor = if (isCustom) settings.pageColor else theme.pageColor,
    textColor = if (isCustom) settings.textColor else theme.textColor,
    isCustomColors = isCustom,
    hasStatusBar = settings.statusBar && !isScreenReaderOn,
    fontSize = settings.fontSize,
    font = settings.font,
    fontWeight = settings.fontWeight.takeIf { it != ReaderValue.FONT_WEIGHT.default }
        ?.let { it / ReaderValue.FONT_WEIGHT.default },
    // Readium ignores these while the book's styles are on.
    lineHeight = settings.lineSpacing.takeUnless { settings.publisherStyles },
    letterSpacing = settings.letterSpacing.takeIf { it > 0f && !settings.publisherStyles },
    paragraphSpacing = settings.paragraphSpacing.takeIf { it > 0f && !settings.publisherStyles },
    paragraphIndent = settings.paragraphIndent.takeIf { it > 0f && !settings.publisherStyles },
    hyphens = settings.hyphenation.takeUnless { settings.publisherStyles },
    alignment = settings.textAlignment.takeUnless { settings.publisherStyles },
    pageMargins = settings.sideMargin,
    verticalMargin = settings.verticalMargin,
    isScrolling = settings.readingMode == ReadingMode.SCROLL && !isFixedLayout,
    publisherStyles = settings.publisherStyles,
    isWideLandscape = isWideLandscape,
    isScreenReaderOn = isScreenReaderOn
)
