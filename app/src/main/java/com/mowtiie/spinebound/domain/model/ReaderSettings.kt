package com.mowtiie.spinebound.domain.model

const val MIN_FONT_SIZE = 0.7f
const val MAX_FONT_SIZE = 2.0f

data class ReaderSettings(
    val theme: ReaderTheme = ReaderTheme.AUTO,
    // Multiplier of the publication's base font size.
    val fontSize: Float = 1f,
    val font: ReaderFont = ReaderFont.PUBLISHER_DEFAULT,
    val lineSpacing: SpacingPreset = SpacingPreset.NORMAL,
    val pageMargins: SpacingPreset = SpacingPreset.NORMAL,
    val textAlignment: TextAlignment = TextAlignment.START,
    val readingMode: ReadingMode = ReadingMode.PAGINATED,
    val publisherStyles: Boolean = true,
    // The pen the next highlight is made with: the one last picked.
    val highlightColor: HighlightColor = HighlightColor.YELLOW,
    val highlightStyle: HighlightStyle = HighlightStyle.HIGHLIGHT
)
