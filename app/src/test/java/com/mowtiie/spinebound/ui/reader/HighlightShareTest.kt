package com.mowtiie.spinebound.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class HighlightShareTest {
    @Test
    fun `the passage, its book and the note are shared`() {
        assertEquals(
            "“Some words”\n\nEmma, Jane Austen\n\nRemember this",
            shareText("Some words", "Emma", "Jane Austen", "  Remember this ")
        )
    }

    @Test
    fun `what is missing is left out`() {
        assertEquals("“Some words”\n\nEmma", shareText("Some words", "Emma", null, "  "))
        assertEquals("“Some words”", shareText("Some words", "", null, null))
    }
}
