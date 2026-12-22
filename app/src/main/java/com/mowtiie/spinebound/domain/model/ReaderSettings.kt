package com.mowtiie.spinebound.domain.model

import kotlin.math.roundToInt

const val MIN_FONT_SIZE = 0.7f
const val MAX_FONT_SIZE = 2.0f

// The custom page as it is before any color is chosen.
const val DEFAULT_CUSTOM_TEXT_COLOR = 0xFF3A2F26.toInt()
const val DEFAULT_CUSTOM_PAGE_COLOR = 0xFFF3E9D2.toInt()

// Never quite dark, or there would be no seeing how to undo it.
const val MIN_BRIGHTNESS = 0.05f

// The numbers the reader picks for the page, each on its own steps.
enum class ReaderValue(
    val min: Float,
    val max: Float,
    val step: Float,
    val default: Float,
    // Readium ignores these while the book's styles are on.
    val needsPublisherStylesOff: Boolean = false
) {
    LINE_SPACING(1f, 2f, 0.1f, 1.4f, needsPublisherStylesOff = true),
    LETTER_SPACING(0f, 0.5f, 0.05f, 0f, needsPublisherStylesOff = true),

    // Zero leaves the book's own spacing and indent.
    PARAGRAPH_SPACING(0f, 2f, 0.2f, 0f, needsPublisherStylesOff = true),
    PARAGRAPH_INDENT(0f, 3f, 0.3f, 0f, needsPublisherStylesOff = true),
    FONT_WEIGHT(300f, 700f, 100f, 400f),

    // A multiple of Readium's own side margin.
    SIDE_MARGIN(0.5f, 2f, 0.1f, 1f),

    // In dp, above and below the page. The faint progress needs the smallest of these to stay clear of the text.
    VERTICAL_MARGIN(16f, 64f, 4f, 16f);

    val count: Int get() = ((max - min) / step).roundToInt() + 1

    fun valueAt(index: Int): Float = ((min + index.coerceIn(0, count - 1) * step) * 100).roundToInt() / 100f

    fun indexOf(number: Float): Int = ((number.coerceIn(min, max) - min) / step).roundToInt()

    // Keeps a number on the steps, so none collects rounding errors or falls outside what can be drawn.
    fun snap(number: Float): Float = if (number.isFinite()) valueAt(indexOf(number)) else default
}

// The settings that are reset together.
enum class SettingsGroup { FONT, SPACING, MARGINS }

data class ReaderSettings(
    val theme: ReaderTheme = ReaderTheme.AUTO,
    // Multiplier of the publication's base font size.
    val fontSize: Float = 1f,
    val font: ReaderFont = ReaderFont.PUBLISHER_DEFAULT,
    val lineSpacing: Float = ReaderValue.LINE_SPACING.default,
    val letterSpacing: Float = ReaderValue.LETTER_SPACING.default,
    val paragraphSpacing: Float = ReaderValue.PARAGRAPH_SPACING.default,
    val paragraphIndent: Float = ReaderValue.PARAGRAPH_INDENT.default,
    val fontWeight: Float = ReaderValue.FONT_WEIGHT.default,
    val sideMargin: Float = ReaderValue.SIDE_MARGIN.default,
    val verticalMargin: Float = ReaderValue.VERTICAL_MARGIN.default,
    // Null follows the alignment: justified text is hyphenated.
    val hyphenation: Boolean? = null,
    val textAlignment: TextAlignment = TextAlignment.START,
    val readingMode: ReadingMode = ReadingMode.PAGINATED,
    val publisherStyles: Boolean = true,
    // The pen the next highlight is made with: the one last picked.
    val highlightColor: HighlightColor = HighlightColor.YELLOW,
    val highlightStyle: HighlightStyle = HighlightStyle.HIGHLIGHT,
    // Used while the theme is custom.
    val textColor: Int = DEFAULT_CUSTOM_TEXT_COLOR,
    val pageColor: Int = DEFAULT_CUSTOM_PAGE_COLOR,
    val savedLooks: List<SavedLook> = emptyList(),
    val statusBar: Boolean = false,
    val statusItems: Set<StatusItem> = StatusItem.entries.toSet(),
    // How bright the reader is, from MIN_BRIGHTNESS to 1. Null leaves it to the system.
    val brightness: Float? = null,
    val brightnessSwipe: Boolean = false,
    // How much amber is laid over the reader, from 0 to 1.
    val warmth: Float = 0f
) {
    val isHyphenated: Boolean
        get() = !publisherStyles && (hyphenation ?: (textAlignment == TextAlignment.JUSTIFIED))

    operator fun get(value: ReaderValue): Float = when (value) {
        ReaderValue.LINE_SPACING -> lineSpacing
        ReaderValue.LETTER_SPACING -> letterSpacing
        ReaderValue.PARAGRAPH_SPACING -> paragraphSpacing
        ReaderValue.PARAGRAPH_INDENT -> paragraphIndent
        ReaderValue.FONT_WEIGHT -> fontWeight
        ReaderValue.SIDE_MARGIN -> sideMargin
        ReaderValue.VERTICAL_MARGIN -> verticalMargin
    }

    fun with(value: ReaderValue, number: Float): ReaderSettings {
        val snapped = value.snap(number)
        return when (value) {
            ReaderValue.LINE_SPACING -> copy(lineSpacing = snapped)
            ReaderValue.LETTER_SPACING -> copy(letterSpacing = snapped)
            ReaderValue.PARAGRAPH_SPACING -> copy(paragraphSpacing = snapped)
            ReaderValue.PARAGRAPH_INDENT -> copy(paragraphIndent = snapped)
            ReaderValue.FONT_WEIGHT -> copy(fontWeight = snapped)
            ReaderValue.SIDE_MARGIN -> copy(sideMargin = snapped)
            ReaderValue.VERTICAL_MARGIN -> copy(verticalMargin = snapped)
        }
    }

    fun reset(group: SettingsGroup): ReaderSettings {
        val defaults = ReaderSettings()
        return when (group) {
            SettingsGroup.FONT -> copy(fontSize = defaults.fontSize, font = defaults.font)

            SettingsGroup.SPACING -> copy(
                lineSpacing = defaults.lineSpacing,
                letterSpacing = defaults.letterSpacing,
                paragraphSpacing = defaults.paragraphSpacing,
                paragraphIndent = defaults.paragraphIndent,
                fontWeight = defaults.fontWeight,
                hyphenation = defaults.hyphenation,
                textAlignment = defaults.textAlignment
            )

            SettingsGroup.MARGINS -> copy(sideMargin = defaults.sideMargin, verticalMargin = defaults.verticalMargin)
        }
    }

    fun isChanged(group: SettingsGroup): Boolean = reset(group) != this
}

// Up to 1.2 line spacing and margins were one of three names. Settings and backups may still hold them.
fun lineSpacingNamed(name: String?): Float? = when (name) {
    "COMPACT" -> 1.2f
    "NORMAL" -> 1.4f
    "RELAXED" -> 1.8f
    else -> null
}

fun sideMarginNamed(name: String?): Float? = when (name) {
    "COMPACT" -> 0.5f
    "NORMAL" -> 1f
    "RELAXED" -> 2f
    else -> null
}
