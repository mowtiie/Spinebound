package com.mowtiie.spinebound.ui.reader

import com.mowtiie.spinebound.domain.model.MAX_FONT_SIZE
import com.mowtiie.spinebound.domain.model.MIN_FONT_SIZE
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.TextAlignment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val WHITE = 0xFFFFFFFF.toInt()
private const val BLACK = 0xFF000000.toInt()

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
            lineSpacing = 1.8f,
            letterSpacing = 0.1f,
            paragraphSpacing = 0.4f,
            paragraphIndent = 0.9f,
            hyphenation = true,
            sideMargin = 0.5f,
            verticalMargin = 32f,
            textAlignment = TextAlignment.JUSTIFIED
        )

        val styled = appearance(chosen)
        assertNull(styled.lineHeight)
        assertNull(styled.alignment)
        assertNull(styled.letterSpacing)
        assertNull(styled.paragraphSpacing)
        assertNull(styled.paragraphIndent)
        assertNull(styled.hyphens)
        assertEquals(0.5f, styled.pageMargins)
        assertEquals(32f, styled.verticalMargin)

        val plain = appearance(chosen.copy(publisherStyles = false))
        assertEquals(1.8f, plain.lineHeight)
        assertEquals(TextAlignment.JUSTIFIED, plain.alignment)
        assertEquals(0.1f, plain.letterSpacing)
        assertEquals(0.4f, plain.paragraphSpacing)
        assertEquals(0.9f, plain.paragraphIndent)
        assertEquals(true, plain.hyphens)
    }

    @Test
    fun `what is left at its default stays the book's own`() {
        val plain = appearance(ReaderSettings(publisherStyles = false))

        assertNull(plain.fontWeight)
        assertNull(plain.letterSpacing)
        assertNull(plain.paragraphSpacing)
        assertNull(plain.paragraphIndent)
        assertNull(plain.hyphens)
        assertEquals(1.5f, appearance(ReaderSettings(fontWeight = 600f)).fontWeight)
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

    @Test
    fun `a custom page takes its colors and the nearer of day and night`() {
        val dark = appearance(ReaderSettings(theme = ReaderTheme.CUSTOM, textColor = WHITE, pageColor = BLACK))

        assertEquals(PageTheme.NIGHT, dark.theme)
        assertTrue(dark.isCustomColors)
        assertEquals(BLACK, dark.pageColor)
        assertEquals(PageTheme.DAY, appearance(ReaderSettings(theme = ReaderTheme.CUSTOM)).theme)
        assertFalse(appearance(ReaderSettings(theme = ReaderTheme.SEPIA, pageColor = BLACK)).isCustomColors)
    }

    @Test
    fun `contrast runs from one to twenty one`() {
        assertEquals(1f, contrast(WHITE, WHITE), 0.01f)
        assertEquals(21f, contrast(BLACK, WHITE), 0.01f)
    }

    @Test
    fun `the status bar takes room only when on and no screen reader is`() {
        assertFalse(appearance(ReaderSettings()).hasStatusBar)
        assertTrue(appearance(ReaderSettings(statusBar = true)).hasStatusBar)
        val spoken = readerAppearance(
            ReaderSettings(statusBar = true),
            isAppDark = false,
            isWideLandscape = false,
            isFixedLayout = false,
            isScreenReaderOn = true
        )
        assertFalse(spoken.hasStatusBar)
    }
}
