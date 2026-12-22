package com.mowtiie.spinebound.fake

import com.mowtiie.spinebound.data.preferences.ReaderPreferencesRepository
import com.mowtiie.spinebound.domain.model.HighlightColor
import com.mowtiie.spinebound.domain.model.HighlightStyle
import com.mowtiie.spinebound.domain.model.LookStyle
import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReaderValue
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.SavedLook
import com.mowtiie.spinebound.domain.model.SettingsGroup
import com.mowtiie.spinebound.domain.model.StatusItem
import com.mowtiie.spinebound.domain.model.TextAlignment
import com.mowtiie.spinebound.domain.model.with
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeReaderPreferencesRepository : ReaderPreferencesRepository {
    override val settings = MutableStateFlow(ReaderSettings())

    override suspend fun setTheme(theme: ReaderTheme) = settings.update { it.copy(theme = theme) }

    override suspend fun setColors(textColor: Int, pageColor: Int) = settings.update {
        it.copy(theme = ReaderTheme.CUSTOM, textColor = textColor, pageColor = pageColor)
    }

    override suspend fun setStyle(theme: ReaderTheme, style: LookStyle) = settings.update { it.with(style, theme) }

    override suspend fun setSavedLooks(looks: List<SavedLook>) = settings.update { it.copy(savedLooks = looks) }

    override suspend fun setStatusBar(shown: Boolean) = settings.update { it.copy(statusBar = shown) }

    override suspend fun setStatusItems(items: Set<StatusItem>) = settings.update { it.copy(statusItems = items) }

    override suspend fun setBrightness(brightness: Float?) = settings.update { it.copy(brightness = brightness) }

    override suspend fun setBrightnessSwipe(enabled: Boolean) = settings.update { it.copy(brightnessSwipe = enabled) }

    override suspend fun setWarmth(warmth: Float) = settings.update { it.copy(warmth = warmth) }

    override suspend fun setFontSize(fontSize: Float) = settings.update { it.copy(fontSize = fontSize) }

    override suspend fun setFont(font: ReaderFont) = settings.update { it.copy(font = font) }

    override suspend fun setValue(value: ReaderValue, number: Float) = settings.update { it.with(value, number) }

    override suspend fun setHyphenation(enabled: Boolean) = settings.update { it.copy(hyphenation = enabled) }

    override suspend fun reset(group: SettingsGroup) = settings.update { it.reset(group) }

    override suspend fun setTextAlignment(alignment: TextAlignment) =
        settings.update { it.copy(textAlignment = alignment) }

    override suspend fun setReadingMode(mode: ReadingMode) = settings.update { it.copy(readingMode = mode) }

    override suspend fun setPublisherStyles(enabled: Boolean) = settings.update { it.copy(publisherStyles = enabled) }

    override suspend fun setHighlightColor(color: HighlightColor) = settings.update { it.copy(highlightColor = color) }

    override suspend fun setHighlightStyle(style: HighlightStyle) = settings.update { it.copy(highlightStyle = style) }

    override suspend fun resetToDefaults() = settings.update {
        ReaderSettings(
            highlightColor = it.highlightColor,
            highlightStyle = it.highlightStyle,
            savedLooks = it.savedLooks
        )
    }
}
