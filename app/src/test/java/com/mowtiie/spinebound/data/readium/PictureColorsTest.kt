package com.mowtiie.spinebound.data.readium

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PictureColorsTest {
    @Test
    fun `adds the style at the end of the head and changes nothing else`() {
        val page = "<html><head><title>Méliès — 地図</title></HEAD ><body><img/></body></html>"

        val result = keepPictureColors(page.toByteArray()).toString(Charsets.UTF_8)

        val start = result.indexOf("<sb:style")
        val end = result.indexOf("</sb:style>") + "</sb:style>".length
        assertTrue(start > 0 && result.substring(end).startsWith("</HEAD >"))
        assertEquals(page, result.removeRange(start, end))
    }

    // These are what Readium looks for before deciding that a page needs its default stylesheet.
    @Test
    fun `does not make an unstyled page look styled to Readium`() {
        val result = keepPictureColors("<html><head></head><body/></html>".toByteArray()).toString(Charsets.UTF_8)

        assertFalse(result.contains("<link ", ignoreCase = true))
        assertFalse(result.contains(" style=", ignoreCase = true))
        val styleTag = Regex("<style.*?>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        assertFalse(styleTag.containsMatchIn(result))
    }

    @Test
    fun `leaves a page without a head alone`() {
        val page = "<svg xmlns=\"http://www.w3.org/2000/svg\"/>".toByteArray()

        assertArrayEquals(page, keepPictureColors(page))
    }
}
