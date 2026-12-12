package com.mowtiie.spinebound.domain

import com.mowtiie.spinebound.domain.model.Bookmark
import com.mowtiie.spinebound.domain.model.Highlight
import com.mowtiie.spinebound.domain.model.HighlightColor
import com.mowtiie.spinebound.domain.model.TocEntry
import com.mowtiie.spinebound.domain.model.bookmarksMatching
import com.mowtiie.spinebound.domain.model.chaptersMatching
import com.mowtiie.spinebound.domain.model.highlightsMatching
import com.mowtiie.spinebound.domain.model.matches
import com.mowtiie.spinebound.fake.testLocator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ContentsSearchTest {
    private val chapters = listOf(
        TocEntry("Chapter One", 0, testLocator("c1.xhtml")),
        TocEntry("The Garden", 1, testLocator("c2.xhtml")),
        TocEntry("Epilogue", 0, testLocator("c3.xhtml"))
    )

    private fun bookmark(chapter: String?, note: String?, snippet: String?) = Bookmark(
        id = 1,
        bookId = 1,
        locator = testLocator(),
        chapterTitle = chapter,
        snippet = snippet,
        progression = 0f,
        createdAt = 1,
        note = note
    )

    @Test
    fun `chapters match by title, ignoring case and surrounding spaces`() {
        assertEquals(listOf(chapters[1]), chapters.chaptersMatching("  GARDEN "))
        assertEquals(emptyList<TocEntry>(), chapters.chaptersMatching("sea"))
    }

    @Test
    fun `no text keeps every chapter`() {
        assertEquals(chapters, chapters.chaptersMatching(""))
        assertEquals(chapters, chapters.chaptersMatching("   "))
    }

    @Test
    fun `a bookmark matches by chapter, note or snippet`() {
        val bookmark = bookmark("Epilogue", "Come back to this", "The end of the road")

        assertTrue(bookmark.matches("epilog"))
        assertTrue(bookmark.matches("COME BACK"))
        assertTrue(bookmark.matches("road"))
        assertFalse(bookmark.matches("garden"))
        assertTrue(bookmark.matches(""))
    }

    @Test
    fun `a highlight matches by its words or its note`() {
        val highlight = Highlight(1, 1, testLocator(), "The quick fox", HighlightColor.YELLOW, "Remember this", 0f, 1)

        assertTrue(highlight.matches("QUICK"))
        assertTrue(highlight.matches("remember"))
        assertTrue(highlight.matches(" "))
        assertFalse(highlight.matches("slow"))
        assertEquals(listOf(highlight), listOf(highlight).highlightsMatching("fox"))
        assertEquals(emptyList<Highlight>(), listOf(highlight).highlightsMatching("dog"))
    }

    @Test
    fun `a bookmark with nothing to read matches only an empty search`() {
        val bare = bookmark(null, null, null)

        assertTrue(bare.matches(""))
        assertFalse(bare.matches("a"))
        assertEquals(listOf(bare), listOf(bare).bookmarksMatching(" "))
    }
}
