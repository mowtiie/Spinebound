package com.mowtiie.spinebound.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.mowtiie.spinebound.domain.model.HighlightColor
import com.mowtiie.spinebound.domain.model.HighlightStyle
import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.SpacingPreset
import com.mowtiie.spinebound.domain.model.TextAlignment
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

interface ReaderPreferencesRepository {
    val settings: Flow<ReaderSettings>

    suspend fun setTheme(theme: ReaderTheme)

    suspend fun setFontSize(fontSize: Float)

    suspend fun setFont(font: ReaderFont)

    suspend fun setLineSpacing(spacing: SpacingPreset)

    suspend fun setPageMargins(margins: SpacingPreset)

    suspend fun setTextAlignment(alignment: TextAlignment)

    suspend fun setReadingMode(mode: ReadingMode)

    suspend fun setPublisherStyles(enabled: Boolean)

    // Not part of the display settings, so resetting those leaves the pen.
    suspend fun setHighlightColor(color: HighlightColor)

    suspend fun setHighlightStyle(style: HighlightStyle)

    suspend fun resetToDefaults()
}

class DefaultReaderPreferencesRepository @Inject constructor(private val dataStore: DataStore<Preferences>) :
    ReaderPreferencesRepository {
    override val settings: Flow<ReaderSettings> = dataStore.safeData()
        .map { it.toReaderSettings() }
        .distinctUntilChanged()

    override suspend fun setTheme(theme: ReaderTheme) = set(READER_THEME, theme.name)

    override suspend fun setFontSize(fontSize: Float) = set(FONT_SIZE, fontSize)

    override suspend fun setFont(font: ReaderFont) = set(FONT_FAMILY, font.name)

    override suspend fun setLineSpacing(spacing: SpacingPreset) = set(LINE_SPACING, spacing.name)

    override suspend fun setPageMargins(margins: SpacingPreset) = set(PAGE_MARGINS, margins.name)

    override suspend fun setTextAlignment(alignment: TextAlignment) = set(TEXT_ALIGNMENT, alignment.name)

    override suspend fun setReadingMode(mode: ReadingMode) = set(READING_MODE, mode.name)

    override suspend fun setPublisherStyles(enabled: Boolean) = set(PUBLISHER_STYLES, enabled)

    override suspend fun setHighlightColor(color: HighlightColor) = set(HIGHLIGHT_COLOR, color.name)

    override suspend fun setHighlightStyle(style: HighlightStyle) = set(HIGHLIGHT_STYLE, style.name)

    // Removes only the reader's keys: the app preferences share the same store.
    override suspend fun resetToDefaults() {
        dataStore.edit { preferences -> ALL_KEYS.forEach { preferences.remove(it) } }
    }

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        dataStore.edit { it[key] = value }
    }

    private fun Preferences.toReaderSettings(): ReaderSettings {
        val defaults = ReaderSettings()
        return ReaderSettings(
            theme = enum(READER_THEME, defaults.theme),
            fontSize = this[FONT_SIZE] ?: defaults.fontSize,
            font = enum(FONT_FAMILY, defaults.font),
            lineSpacing = enum(LINE_SPACING, defaults.lineSpacing),
            pageMargins = enum(PAGE_MARGINS, defaults.pageMargins),
            textAlignment = enum(TEXT_ALIGNMENT, defaults.textAlignment),
            readingMode = enum(READING_MODE, defaults.readingMode),
            publisherStyles = this[PUBLISHER_STYLES] ?: defaults.publisherStyles,
            highlightColor = enum(HIGHLIGHT_COLOR, defaults.highlightColor),
            highlightStyle = enum(HIGHLIGHT_STYLE, defaults.highlightStyle)
        )
    }

    companion object {
        const val KEY_READER_THEME = "reader_theme"
        const val KEY_FONT_SIZE = "font_size"
        const val KEY_FONT_FAMILY = "font_family"
        const val KEY_LINE_SPACING = "line_spacing"
        const val KEY_PAGE_MARGINS = "page_margins"
        const val KEY_TEXT_ALIGNMENT = "text_alignment"
        const val KEY_READING_MODE = "reading_mode"
        const val KEY_PUBLISHER_STYLES = "publisher_styles"
        const val KEY_HIGHLIGHT_COLOR = "highlight_color"
        const val KEY_HIGHLIGHT_STYLE = "highlight_style"

        private val READER_THEME = stringPreferencesKey(KEY_READER_THEME)
        private val FONT_SIZE = floatPreferencesKey(KEY_FONT_SIZE)
        private val FONT_FAMILY = stringPreferencesKey(KEY_FONT_FAMILY)
        private val LINE_SPACING = stringPreferencesKey(KEY_LINE_SPACING)
        private val PAGE_MARGINS = stringPreferencesKey(KEY_PAGE_MARGINS)
        private val TEXT_ALIGNMENT = stringPreferencesKey(KEY_TEXT_ALIGNMENT)
        private val READING_MODE = stringPreferencesKey(KEY_READING_MODE)
        private val PUBLISHER_STYLES = booleanPreferencesKey(KEY_PUBLISHER_STYLES)
        private val HIGHLIGHT_COLOR = stringPreferencesKey(KEY_HIGHLIGHT_COLOR)
        private val HIGHLIGHT_STYLE = stringPreferencesKey(KEY_HIGHLIGHT_STYLE)

        private val ALL_KEYS = listOf(
            READER_THEME,
            FONT_SIZE,
            FONT_FAMILY,
            LINE_SPACING,
            PAGE_MARGINS,
            TEXT_ALIGNMENT,
            READING_MODE,
            PUBLISHER_STYLES
        )
    }
}
