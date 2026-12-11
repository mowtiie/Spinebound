package com.mowtiie.spinebound.ui.reader

import com.mowtiie.spinebound.domain.model.MAX_FONT_SIZE
import com.mowtiie.spinebound.domain.model.MIN_FONT_SIZE
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.SpacingPreset
import com.mowtiie.spinebound.domain.model.TextAlignment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderAppearanceTest {
    private fun appearance(settings: ReaderSettings, dark: Boolean = false, wide: Boolean = false) =
        readerAppearance(settings, isAppDark = dark, isWideLandscape = wide)

    @Test
    fun `auto follows the app and a chosen theme does not`() {
        assertEquals(PageTheme.DAY, appearance(ReaderSettings()).theme)
        assertEquals(PageTheme.NIGHT, appearance(ReaderSettings(), dark = true).theme)
        assertEquals(PageTheme.SEPIA, appearance(ReaderSettings(theme = ReaderTheme.SEPIA), dark = true).theme)
        assertEquals(PageTheme.DAY, appearance(ReaderSettings(theme = ReaderTheme.DAY), dark = true).theme)
    }

    @Test
    fun `spacing and alignment apply only without publisher styles, margins always`() {
        val chosen = ReaderSettings(
            lineSpacing = SpacingPreset.RELAXED,
            pageMargins = SpacingPreset.COMPACT,
            textAlignment = TextAlignment.JUSTIFIED
        )

        val styled = appearance(chosen)
        assertNull(styled.lineHeight)
        assertNull(styled.alignment)
        assertEquals(0.5f, styled.pageMargins)

        val plain = appearance(chosen.copy(publisherStyles = false))
        assertEquals(1.8f, plain.lineHeight)
        assertEquals(TextAlignment.JUSTIFIED, plain.alignment)
    }

    @Test
    fun `two pages only for paginated reading in wide landscape`() {
        assertTrue(appearance(ReaderSettings(), wide = true).hasTwoPages)
        assertFalse(appearance(ReaderSettings()).hasTwoPages)
        assertFalse(appearance(ReaderSettings(readingMode = ReadingMode.SCROLL), wide = true).hasTwoPages)
    }

    @Test
    fun `a fixed layout book is never scrolled`() {
        val scrolling = ReaderSettings(readingMode = ReadingMode.SCROLL)

        val comic = readerAppearance(scrolling, isAppDark = false, isWideLandscape = true, isFixedLayout = true)

        assertFalse(comic.isScrolling)
        assertTrue(comic.hasTwoPages)
    }

    @Test
    fun `font sizes stay on the steps and in range`() {
        assertEquals(1.2f, snapFontSize(1.1000001f + 0.1f))
        assertEquals(MIN_FONT_SIZE, snapFontSize(0.1f))
        assertEquals(MAX_FONT_SIZE, snapFontSize(5f))
    }
}
