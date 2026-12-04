package com.mowtiie.spinebound.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PageMetricsTest {
    @Test
    fun `reads the page and page count from the web view's answer`() {
        assertEquals(PageMetrics(page = 3, pageCount = 12), PageMetrics.parse("\"1080 4320 360\""))
        assertEquals(PageMetrics(page = 3, pageCount = 12), PageMetrics.parse("\"-1080 4320 360\""))
    }

    @Test
    fun `is null while the page is not ready`() {
        assertNull(PageMetrics.parse(null))
        assertNull(PageMetrics.parse("null"))
        assertNull(PageMetrics.parse("\"0 0 360\""))
        assertNull(PageMetrics.parse("\"0 360 0\""))
    }

    @Test
    fun `wants the page holding the spot, not the nearest page start`() {
        val metrics = PageMetrics(page = 7, pageCount = 12)

        // Page starts, allowing for rounding, and a spot late in the page.
        assertTrue(metrics.shows(7.0 / 12))
        assertTrue(metrics.shows(7.0 / 12 - 0.0001))
        assertTrue(metrics.shows(7.8 / 12))
        assertFalse(metrics.shows(6.5 / 12))
        assertEquals(7.0 / 12, metrics.request(7.8 / 12), 0.0000001)
        assertTrue(PageMetrics(page = 11, pageCount = 12).shows(0.999))
    }

    @Test
    fun `reads a scrolled resource and compares its top with the progression`() {
        val metrics = checkNotNull(ScrollMetrics.parse("\"2000 10000 800\""))

        assertTrue(metrics.shows(0.2))
        assertFalse(metrics.shows(0.3))
        assertFalse(metrics.isAtEnd)
        assertNull(ScrollMetrics.parse("\"0 0 800\""))
    }

    @Test
    fun `the bottom of a scrolled resource is its end, and as far as a progression can go`() {
        val metrics = ScrollMetrics(top = 9199.0, height = 10000.0, viewport = 800.0)

        assertTrue(metrics.isAtEnd)
        assertTrue(metrics.shows(0.99))
    }

    @Test
    fun `finds the last page of a fixed layout book, alone or in a spread`() {
        assertTrue(isLastFixedPage(4, 5, hasTwoPages = false))
        assertFalse(isLastFixedPage(3, 5, hasTwoPages = false))
        // Pages 3 and 4 of five share the last spread; page 3 of four does not share one with page 2.
        assertTrue(isLastFixedPage(3, 5, hasTwoPages = true))
        assertFalse(isLastFixedPage(2, 4, hasTwoPages = true))
        assertFalse(isLastFixedPage(-1, 1, hasTwoPages = true))
    }
}
