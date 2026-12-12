package com.mowtiie.spinebound.fake

import com.mowtiie.spinebound.data.preferences.ReaderPreferencesRepository
import com.mowtiie.spinebound.domain.model.HighlightColor
import com.mowtiie.spinebound.domain.model.HighlightStyle
import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.SpacingPreset
import com.mowtiie.spinebound.domain.model.TextAlignment
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeReaderPreferencesRepository : ReaderPreferencesRepository {
    override val settings = MutableStateFlow(ReaderSettings())

    override suspend fun setTheme(theme: ReaderTheme) = settings.update { it.copy(theme = theme) }

    override suspend fun setFontSize(fontSize: Float) = settings.update { it.copy(fontSize = fontSize) }

    override suspend fun setFont(font: ReaderFont) = settings.update { it.copy(font = font) }

    override suspend fun setLineSpacing(spacing: SpacingPreset) = settings.update { it.copy(lineSpacing = spacing) }

    override suspend fun setPageMargins(margins: SpacingPreset) = settings.update { it.copy(pageMargins = margins) }

    override suspend fun setTextAlignment(alignment: TextAlignment) =
        settings.update { it.copy(textAlignment = alignment) }

    override suspend fun setReadingMode(mode: ReadingMode) = settings.update { it.copy(readingMode = mode) }

    override suspend fun setPublisherStyles(enabled: Boolean) = settings.update { it.copy(publisherStyles = enabled) }

    override suspend fun setHighlightColor(color: HighlightColor) = settings.update { it.copy(highlightColor = color) }

    override suspend fun setHighlightStyle(style: HighlightStyle) = settings.update { it.copy(highlightStyle = style) }

    override suspend fun resetToDefaults() = settings.update {
        ReaderSettings(highlightColor = it.highlightColor, highlightStyle = it.highlightStyle)
    }
}
