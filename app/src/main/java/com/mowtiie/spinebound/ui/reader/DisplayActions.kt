package com.mowtiie.spinebound.ui.reader

import com.mowtiie.spinebound.domain.model.LookStyle
import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReaderValue
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.SettingsGroup
import com.mowtiie.spinebound.domain.model.StatusItem
import com.mowtiie.spinebound.domain.model.TextAlignment

// The display settings sheet's events.
data class DisplayActions(
    val onThemeSelected: (ReaderTheme) -> Unit = {},
    val onReaderControlsClick: () -> Unit = {},
    val onColorsChanged: (textColor: Int, pageColor: Int) -> Unit = { _, _ -> },
    val onLookApplied: (LookStyle) -> Unit = {},
    val onLookSaved: (name: String, textColor: Int, pageColor: Int) -> Unit = { _, _, _ -> },
    val onLookRenamed: (name: String, newName: String) -> Unit = { _, _ -> },
    val onLookDeleted: (name: String) -> Unit = {},
    val onBrightnessChanged: (Float?) -> Unit = {},
    val onBrightnessSwipeChanged: (Boolean) -> Unit = {},
    val onWarmthChanged: (Float) -> Unit = {},
    val onStatusBarChanged: (Boolean) -> Unit = {},
    val onStatusItemToggled: (StatusItem) -> Unit = {},
    val onFontSizeChanged: (Float) -> Unit = {},
    val onFontSelected: (ReaderFont) -> Unit = {},
    val onValueChanged: (ReaderValue, Float) -> Unit = { _, _ -> },
    val onHyphenationChanged: (Boolean) -> Unit = {},
    val onAlignmentSelected: (TextAlignment) -> Unit = {},
    val onReadingModeSelected: (ReadingMode) -> Unit = {},
    val onPublisherStylesChanged: (Boolean) -> Unit = {},
    val onGroupReset: (SettingsGroup) -> Unit = {},
    val onReset: () -> Unit = {}
)
