package com.mowtiie.spinebound.data.preferences

import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.SpacingPreset
import com.mowtiie.spinebound.domain.model.TextAlignment
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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
        repository.setLineSpacing(SpacingPreset.RELAXED)
        repository.setPageMargins(SpacingPreset.COMPACT)
        repository.setTextAlignment(TextAlignment.JUSTIFIED)
        repository.setReadingMode(ReadingMode.SCROLL)
        repository.setPublisherStyles(false)

        assertEquals(
            ReaderSettings(
                theme = ReaderTheme.SEPIA,
                fontSize = 1.4f,
                font = ReaderFont.SERIF,
                lineSpacing = SpacingPreset.RELAXED,
                pageMargins = SpacingPreset.COMPACT,
                textAlignment = TextAlignment.JUSTIFIED,
                readingMode = ReadingMode.SCROLL,
                publisherStyles = false
            ),
            repository.settings.first()
        )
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
}
