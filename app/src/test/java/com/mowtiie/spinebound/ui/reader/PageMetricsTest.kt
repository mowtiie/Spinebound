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
    fun `matches a progression the way Readium picks pages`() {
        val metrics = PageMetrics(page = 7, pageCount = 12)

        assertTrue(metrics.shows(0.5834))
        assertTrue(metrics.shows(0.6))
        assertFalse(metrics.shows(0.5))
        assertTrue(PageMetrics(page = 11, pageCount = 12).shows(0.999))
    }
}
