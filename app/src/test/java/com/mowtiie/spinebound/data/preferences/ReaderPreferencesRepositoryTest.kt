package com.mowtiie.spinebound.data.preferences

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.mowtiie.spinebound.domain.model.BuiltInLook
import com.mowtiie.spinebound.domain.model.MAX_FONT_SIZE
import com.mowtiie.spinebound.domain.model.MIN_BRIGHTNESS
import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReaderValue
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.SavedLook
import com.mowtiie.spinebound.domain.model.SettingsGroup
import com.mowtiie.spinebound.domain.model.TextAlignment
import com.mowtiie.spinebound.domain.model.isShowing
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderPreferencesRepositoryTest : PreferencesTest() {
    @Test
    fun `starts with the defaults`() = runTest {
        val repository = DefaultReaderPreferencesRepository(createDataStore())

        assertEquals(ReaderSettings(), repository.settings.first())
    }

    @Test
    fun `every setter is reflected in the flow`() = runTest {
        val repository = DefaultReaderPreferencesRepository(createDataStore())

        repository.setTheme(ReaderTheme.SEPIA)
        repository.setFontSize(1.4f)
        repository.setFont(ReaderFont.SERIF)
        repository.setValue(ReaderValue.LINE_SPACING, 1.7f)
        repository.setValue(ReaderValue.LETTER_SPACING, 0.1f)
        repository.setValue(ReaderValue.PARAGRAPH_SPACING, 0.4f)
        repository.setValue(ReaderValue.PARAGRAPH_INDENT, 0.9f)
        repository.setValue(ReaderValue.FONT_WEIGHT, 500f)
        repository.setValue(ReaderValue.SIDE_MARGIN, 1.3f)
        repository.setValue(ReaderValue.VERTICAL_MARGIN, 24f)
        repository.setHyphenation(true)
        repository.setTextAlignment(TextAlignment.JUSTIFIED)
        repository.setReadingMode(ReadingMode.SCROLL)
        repository.setPublisherStyles(false)

        assertEquals(
            ReaderSettings(
                theme = ReaderTheme.SEPIA,
                fontSize = 1.4f,
                font = ReaderFont.SERIF,
                lineSpacing = 1.7f,
                letterSpacing = 0.1f,
                paragraphSpacing = 0.4f,
                paragraphIndent = 0.9f,
                fontWeight = 500f,
                sideMargin = 1.3f,
                verticalMargin = 24f,
                hyphenation = true,
                textAlignment = TextAlignment.JUSTIFIED,
                readingMode = ReadingMode.SCROLL,
                publisherStyles = false
            ),
            repository.settings.first()
        )
    }

    @Test
    fun `the names saved before the numbers still count, until a number or a reset replaces them`() = runTest {
        val dataStore = createDataStore()
        val repository = DefaultReaderPreferencesRepository(dataStore)
        dataStore.edit {
            it[stringPreferencesKey("line_spacing")] = "RELAXED"
            it[stringPreferencesKey("page_margins")] = "COMPACT"
        }

        assertEquals(ReaderSettings(lineSpacing = 1.8f, sideMargin = 0.5f), repository.settings.first())

        repository.setValue(ReaderValue.LINE_SPACING, 1.3f)
        assertEquals(1.3f, repository.settings.first().lineSpacing)

        repository.reset(SettingsGroup.SPACING)
        repository.reset(SettingsGroup.MARGINS)
        assertEquals(ReaderSettings(), repository.settings.first())
    }

    @Test
    fun `numbers are kept on their steps and in range`() = runTest {
        val repository = DefaultReaderPreferencesRepository(createDataStore())

        repository.setValue(ReaderValue.LINE_SPACING, 9f)
        repository.setValue(ReaderValue.FONT_WEIGHT, 449f)
        repository.setValue(ReaderValue.VERTICAL_MARGIN, 0f)

        val settings = repository.settings.first()
        assertEquals(2f, settings.lineSpacing)
        assertEquals(400f, settings.fontWeight)
        assertEquals(16f, settings.verticalMargin)
    }

    @Test
    fun `resetting a group leaves the others`() = runTest {
        val repository = DefaultReaderPreferencesRepository(createDataStore())
        repository.setFontSize(1.5f)
        repository.setValue(ReaderValue.SIDE_MARGIN, 1.5f)
        repository.setValue(ReaderValue.LINE_SPACING, 1.6f)

        repository.reset(SettingsGroup.SPACING)

        assertEquals(ReaderSettings(fontSize = 1.5f, sideMargin = 1.5f), repository.settings.first())
    }

    @Test
    fun `reset restores the defaults and leaves app preferences alone`() = runTest {
        val dataStore = createDataStore()
        val repository = DefaultReaderPreferencesRepository(dataStore)
        val app = DefaultAppPreferencesRepository(dataStore)
        repository.setTheme(ReaderTheme.NIGHT)
        repository.setFontSize(1.5f)
        repository.setPublisherStyles(false)
        app.setKeepScreenOn(false)

        repository.resetToDefaults()

        assertEquals(ReaderSettings(), repository.settings.first())
        assertEquals(false, app.settings.first().keepScreenOn)
    }

    @Test
    fun `a saved look and the custom colors are kept, and a reset leaves the looks`() = runTest {
        val repository = DefaultReaderPreferencesRepository(createDataStore())
        val look = SavedLook("Evening", BuiltInLook.SLATE.style)

        repository.setSavedLooks(listOf(look))
        repository.setStyle(ReaderTheme.CUSTOM, look.style)

        assertTrue(repository.settings.first().isShowing(look.style))

        repository.resetToDefaults()

        assertEquals(ReaderSettings(savedLooks = listOf(look)), repository.settings.first())
    }

    @Test
    fun `looks that cannot be read are dropped or put in range`() = runTest {
        val dataStore = createDataStore()
        val repository = DefaultReaderPreferencesRepository(dataStore)
        val key = stringPreferencesKey(DefaultReaderPreferencesRepository.KEY_SAVED_LOOKS)

        dataStore.edit { it[key] = "not json" }
        assertEquals(emptyList<SavedLook>(), repository.settings.first().savedLooks)

        dataStore.edit {
            it[key] = """[{"name":" ","textColor":0,"pageColor":0},
                {"name":"Big","textColor":0,"pageColor":0,"fontSize":99,"lineSpacing":9,"font":"COMIC"}]"""
        }
        val style = repository.settings.first().savedLooks.single().style
        assertEquals(MAX_FONT_SIZE, style.fontSize)
        assertEquals(ReaderValue.LINE_SPACING.max, style.lineSpacing)
        assertEquals(ReaderFont.PUBLISHER_DEFAULT, style.font)
        assertEquals(0xFF000000.toInt(), style.pageColor)
    }

    @Test
    fun `the status bar, brightness and warmth are kept in range, and a reset clears them`() = runTest {
        val repository = DefaultReaderPreferencesRepository(createDataStore())

        repository.setStatusBar(true)
        repository.setStatusItems(emptySet())
        repository.setBrightness(0f)
        repository.setBrightnessSwipe(true)
        repository.setWarmth(3f)

        assertEquals(
            ReaderSettings(
                statusBar = true,
                statusItems = emptySet(),
                brightness = MIN_BRIGHTNESS,
                brightnessSwipe = true,
                warmth = 1f
            ),
            repository.settings.first()
        )

        repository.setBrightness(null)
        assertNull(repository.settings.first().brightness)

        repository.resetToDefaults()
        assertEquals(ReaderSettings(), repository.settings.first())
    }
}
