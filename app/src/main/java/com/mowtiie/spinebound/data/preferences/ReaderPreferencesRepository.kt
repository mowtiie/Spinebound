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
import com.mowtiie.spinebound.domain.model.ReaderValue
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.SettingsGroup
import com.mowtiie.spinebound.domain.model.TextAlignment
import com.mowtiie.spinebound.domain.model.lineSpacingNamed
import com.mowtiie.spinebound.domain.model.sideMarginNamed
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

interface ReaderPreferencesRepository {
    val settings: Flow<ReaderSettings>

    suspend fun setTheme(theme: ReaderTheme)

    suspend fun setFontSize(fontSize: Float)

    suspend fun setFont(font: ReaderFont)

    suspend fun setValue(value: ReaderValue, number: Float)

    suspend fun setHyphenation(enabled: Boolean)

    suspend fun reset(group: SettingsGroup)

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

    override suspend fun setValue(value: ReaderValue, number: Float) = set(value.key, value.snap(number))

    override suspend fun setHyphenation(enabled: Boolean) = set(HYPHENATION, enabled)

    override suspend fun reset(group: SettingsGroup) = remove(group.keys)

    override suspend fun setTextAlignment(alignment: TextAlignment) = set(TEXT_ALIGNMENT, alignment.name)

    override suspend fun setReadingMode(mode: ReadingMode) = set(READING_MODE, mode.name)

    override suspend fun setPublisherStyles(enabled: Boolean) = set(PUBLISHER_STYLES, enabled)

    override suspend fun setHighlightColor(color: HighlightColor) = set(HIGHLIGHT_COLOR, color.name)

    override suspend fun setHighlightStyle(style: HighlightStyle) = set(HIGHLIGHT_STYLE, style.name)

    // Removes only the reader's keys: the app preferences share the same store.
    override suspend fun resetToDefaults() =
        remove(SettingsGroup.entries.flatMap { it.keys } + listOf(READER_THEME, READING_MODE, PUBLISHER_STYLES))

    private suspend fun remove(keys: List<Preferences.Key<*>>) {
        dataStore.edit { preferences -> keys.forEach { preferences.remove(it) } }
    }

    private val ReaderValue.key: Preferences.Key<Float>
        get() = VALUE_KEYS.getValue(this)

    private val SettingsGroup.keys: List<Preferences.Key<*>>
        get() = when (this) {
            SettingsGroup.FONT -> listOf(FONT_SIZE, FONT_FAMILY)

            SettingsGroup.SPACING -> listOf(
                ReaderValue.LINE_SPACING.key,
                OLD_LINE_SPACING,
                ReaderValue.LETTER_SPACING.key,
                ReaderValue.PARAGRAPH_SPACING.key,
                ReaderValue.PARAGRAPH_INDENT.key,
                ReaderValue.FONT_WEIGHT.key,
                HYPHENATION,
                TEXT_ALIGNMENT
            )

            SettingsGroup.MARGINS ->
                listOf(ReaderValue.SIDE_MARGIN.key, OLD_PAGE_MARGINS, ReaderValue.VERTICAL_MARGIN.key)
        }

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        dataStore.edit { it[key] = value }
    }

    private fun Preferences.toReaderSettings(): ReaderSettings {
        val defaults = ReaderSettings()
        fun number(value: ReaderValue, old: Float? = null) = value.snap(this[value.key] ?: old ?: value.default)
        return ReaderSettings(
            theme = enum(READER_THEME, defaults.theme),
            fontSize = this[FONT_SIZE] ?: defaults.fontSize,
            font = enum(FONT_FAMILY, defaults.font),
            lineSpacing = number(ReaderValue.LINE_SPACING, lineSpacingNamed(this[OLD_LINE_SPACING])),
            letterSpacing = number(ReaderValue.LETTER_SPACING),
            paragraphSpacing = number(ReaderValue.PARAGRAPH_SPACING),
            paragraphIndent = number(ReaderValue.PARAGRAPH_INDENT),
            fontWeight = number(ReaderValue.FONT_WEIGHT),
            sideMargin = number(ReaderValue.SIDE_MARGIN, sideMarginNamed(this[OLD_PAGE_MARGINS])),
            verticalMargin = number(ReaderValue.VERTICAL_MARGIN),
            hyphenation = this[HYPHENATION],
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

        // Written up to 1.2, and still read where the number that replaced them is absent.
        const val KEY_OLD_LINE_SPACING = "line_spacing"
        const val KEY_OLD_PAGE_MARGINS = "page_margins"
        const val KEY_LINE_HEIGHT = "line_height"
        const val KEY_LETTER_SPACING = "letter_spacing"
        const val KEY_PARAGRAPH_SPACING = "paragraph_spacing"
        const val KEY_PARAGRAPH_INDENT = "paragraph_indent"
        const val KEY_FONT_WEIGHT = "font_weight"
        const val KEY_SIDE_MARGIN = "side_margin"
        const val KEY_VERTICAL_MARGIN = "vertical_margin"
        const val KEY_HYPHENATION = "hyphenation"
        const val KEY_TEXT_ALIGNMENT = "text_alignment"
        const val KEY_READING_MODE = "reading_mode"
        const val KEY_PUBLISHER_STYLES = "publisher_styles"
        const val KEY_HIGHLIGHT_COLOR = "highlight_color"
        const val KEY_HIGHLIGHT_STYLE = "highlight_style"

        private val READER_THEME = stringPreferencesKey(KEY_READER_THEME)
        private val FONT_SIZE = floatPreferencesKey(KEY_FONT_SIZE)
        private val FONT_FAMILY = stringPreferencesKey(KEY_FONT_FAMILY)
        private val OLD_LINE_SPACING = stringPreferencesKey(KEY_OLD_LINE_SPACING)
        private val OLD_PAGE_MARGINS = stringPreferencesKey(KEY_OLD_PAGE_MARGINS)
        private val VALUE_KEYS = mapOf(
            ReaderValue.LINE_SPACING to floatPreferencesKey(KEY_LINE_HEIGHT),
            ReaderValue.LETTER_SPACING to floatPreferencesKey(KEY_LETTER_SPACING),
            ReaderValue.PARAGRAPH_SPACING to floatPreferencesKey(KEY_PARAGRAPH_SPACING),
            ReaderValue.PARAGRAPH_INDENT to floatPreferencesKey(KEY_PARAGRAPH_INDENT),
            ReaderValue.FONT_WEIGHT to floatPreferencesKey(KEY_FONT_WEIGHT),
            ReaderValue.SIDE_MARGIN to floatPreferencesKey(KEY_SIDE_MARGIN),
            ReaderValue.VERTICAL_MARGIN to floatPreferencesKey(KEY_VERTICAL_MARGIN)
        )
        private val HYPHENATION = booleanPreferencesKey(KEY_HYPHENATION)
        private val TEXT_ALIGNMENT = stringPreferencesKey(KEY_TEXT_ALIGNMENT)
        private val READING_MODE = stringPreferencesKey(KEY_READING_MODE)
        private val PUBLISHER_STYLES = booleanPreferencesKey(KEY_PUBLISHER_STYLES)
        private val HIGHLIGHT_COLOR = stringPreferencesKey(KEY_HIGHLIGHT_COLOR)
        private val HIGHLIGHT_STYLE = stringPreferencesKey(KEY_HIGHLIGHT_STYLE)
    }
}
