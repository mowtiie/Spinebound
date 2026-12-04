package com.mowtiie.spinebound.ui.reader

import com.mowtiie.spinebound.domain.model.Bookmark
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Locator
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ShownPageTest {
    private fun locator(progression: Double?, href: String = "c0.xhtml"): Locator {
        val locations = JSONObject()
        progression?.let { locations.put("progression", it) }
        val json = JSONObject().put("href", href).put("type", "application/xhtml+xml").put("locations", locations)
        return checkNotNull(Locator.fromJSON(json))
    }

    private fun bookmark(progression: Double?, href: String = "c0.xhtml") =
        Bookmark(1, 1, locator(progression, href), null, null, 0f, 0)

    private fun page(metrics: ViewMetrics?, href: String = "c0.xhtml") =
        ShownPage(locator(0.0, href).href, metrics, null)

    @Test
    fun `a bookmark is on the page that holds its spot, whatever page it was made on`() {
        // The third of four pages runs from 0.5 to 0.75.
        val page = page(PageMetrics(page = 2, pageCount = 4))

        assertTrue(bookmark(0.5).isOn(locator(0.5), page))
        assertTrue(bookmark(0.7).isOn(locator(0.5), page))
        assertFalse(bookmark(0.25).isOn(locator(0.5), page))
        assertFalse(bookmark(0.75).isOn(locator(0.5), page))
        assertFalse(bookmark(0.5, "c1.xhtml").isOn(locator(0.5), page))
    }

    @Test
    fun `scrolled text covers from the top of the screen to its foot`() {
        val page = page(ScrollMetrics(top = 2000.0, height = 10000.0, viewport = 1000.0))

        assertTrue(bookmark(0.2).isOn(locator(0.2), page))
        assertTrue(bookmark(0.28).isOn(locator(0.2), page))
        assertFalse(bookmark(0.31).isOn(locator(0.2), page))
        assertFalse(bookmark(0.15).isOn(locator(0.2), page))
    }

    @Test
    fun `without measurements of this file the two positions must nearly agree`() {
        val elsewhere = page(PageMetrics(page = 0, pageCount = 1), "c1.xhtml")

        assertTrue(bookmark(0.5).isOn(locator(0.501), elsewhere))
        assertFalse(bookmark(0.5).isOn(locator(0.52), null))
        // A drawn page has no position within its file.
        assertTrue(bookmark(null).isOn(locator(null), null))
    }

    @Test
    fun `both pages of a spread are on screen`() {
        val href = locator(null, "p1.xhtml").href
        val spread = ShownPage(href, null, null, facing = locator(null, "p2.xhtml").href)

        assertTrue(bookmark(null, "p2.xhtml").isOn(locator(null, "p1.xhtml"), spread))
        assertFalse(bookmark(null, "p3.xhtml").isOn(locator(null, "p1.xhtml"), spread))

        assertEquals(2, facingFixedPage(1, 5, isRightToLeft = false))
        assertEquals(1, facingFixedPage(2, 5, isRightToLeft = true))
        assertNull(facingFixedPage(0, 5, isRightToLeft = false))
        assertNull(facingFixedPage(3, 4, isRightToLeft = false))
    }

    @Test
    fun `the snippet is unquoted, tidied and shortened`() {
        assertEquals("He said \"no\".", parseSnippet("\"  He said\\n  \\\"no\\\".  \""))
        assertNull(parseSnippet("\"\""))
        assertNull(parseSnippet("null"))
        assertNull(parseSnippet(null))
        assertEquals(160, tidySnippet("a".repeat(400))?.length)
    }
}
