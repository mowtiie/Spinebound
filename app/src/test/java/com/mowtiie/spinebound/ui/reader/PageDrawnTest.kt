package com.mowtiie.spinebound.ui.reader

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PageDrawnTest {
    @Test
    fun `only a yes answer counts as drawn`() {
        assertTrue(PageDrawn.isDrawn("\"yes\""))
        assertFalse(PageDrawn.isDrawn("\"no\""))
        assertFalse(PageDrawn.isDrawn("null"))
        assertFalse(PageDrawn.isDrawn(null))
    }
}
