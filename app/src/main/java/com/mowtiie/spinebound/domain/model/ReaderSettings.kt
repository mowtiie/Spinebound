package com.mowtiie.spinebound.domain.model

data class ReaderSettings(
    val theme: ReaderTheme = ReaderTheme.AUTO,
    // Multiplier of the publication's base font size.
    val fontSize: Float = 1f,
    val font: ReaderFont = ReaderFont.PUBLISHER_DEFAULT,
    val lineSpacing: SpacingPreset = SpacingPreset.NORMAL,
    val pageMargins: SpacingPreset = SpacingPreset.NORMAL,
    val textAlignment: TextAlignment = TextAlignment.START,
    val readingMode: ReadingMode = ReadingMode.PAGINATED,
    val publisherStyles: Boolean = true
)
