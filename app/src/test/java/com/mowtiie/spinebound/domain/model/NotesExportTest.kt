package com.mowtiie.spinebound.domain.model

import com.mowtiie.spinebound.fake.testLocator
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NotesExportTest {
    private val labels = NotesLabels(
        colorName = { it.name.lowercase() },
        styleName = { mapOf(HighlightStyle.UNDERLINE to "underlined")[it] },
        bookmark = "Bookmark",
        date = { "day $it" }
    )

    private fun highlight(progression: Float, text: String, note: String? = null, chapter: String? = null) = Highlight(
        id = 1,
        bookId = 1,
        locator = testLocator(progression = progression.toDouble(), title = chapter),
        text = text,
        color = HighlightColor.GREEN,
        note = note,
        progression = progression,
        createdAt = 2
    )

    private val bookmark = Bookmark(
        id = 1,
        bookId = 1,
        locator = testLocator(progression = 0.5),
        chapterTitle = "Two",
        snippet = "Around here",
        progression = 0.5f,
        createdAt = 3,
        note = "Come back"
    )

    @Test
    fun `passages and bookmarks are listed in reading order under their chapters`() {
        val markdown = notesMarkdown(
            title = "Emma",
            author = "Jane Austen",
            bookmarks = listOf(bookmark),
            highlights = listOf(
                highlight(0.9f, "Last", chapter = "Two").copy(style = HighlightStyle.UNDERLINE),
                highlight(0.1f, "First\nsecond line", note = "Mine", chapter = "One")
            ),
            labels = labels
        )

        assertEquals(
            """
            |# Emma
            |
            |Jane Austen
            |
            |## One
            |
            |> First
            |> second line
            |
            |Mine
            |
            |*green · day 2*
            |
            |## Two
            |
            |> Around here
            |
            |Come back
            |
            |*Bookmark · day 3*
            |
            |> Last
            |
            |*green, underlined · day 2*
            |
            """.trimMargin(),
            markdown
        )
    }

    @Test
    fun `what is missing is left out`() {
        val markdown = notesMarkdown("Emma", null, emptyList(), listOf(highlight(0.1f, "Words")), labels)

        assertEquals("# Emma\n\n> Words\n\n*green · day 2*\n", markdown)
    }

    @Test
    fun `the file name has no characters a file system refuses`() {
        assertEquals("A B C notes.md", notesFileName("A/B:  C?", "%s notes.md"))
    }
}
