package com.mowtiie.spinebound.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutoScrollTest {
    @Test
    fun `reads the height and whether the file has ended`() {
        assertEquals(AutoScroll.State(832, isAtEnd = false), AutoScroll.parse("\"832 false\""))
        assertEquals(AutoScroll.State(832, isAtEnd = true), AutoScroll.parse("832 true"))
    }

    @Test
    fun `an answer that is not one is nothing`() {
        assertNull(AutoScroll.parse(null))
        assertNull(AutoScroll.parse("null"))
    }
}
