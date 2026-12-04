package com.mowtiie.spinebound.ui.reader

import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.SpacingPreset
import com.mowtiie.spinebound.domain.model.TextAlignment

// The display settings sheet's events.
data class DisplayActions(
    val onThemeSelected: (ReaderTheme) -> Unit = {},
    val onFontSizeChanged: (Float) -> Unit = {},
    val onFontSelected: (ReaderFont) -> Unit = {},
    val onLineSpacingSelected: (SpacingPreset) -> Unit = {},
    val onPageMarginsSelected: (SpacingPreset) -> Unit = {},
    val onAlignmentSelected: (TextAlignment) -> Unit = {},
    val onReadingModeSelected: (ReadingMode) -> Unit = {},
    val onPublisherStylesChanged: (Boolean) -> Unit = {},
    val onReset: () -> Unit = {}
)
