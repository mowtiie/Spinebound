package com.mowtiie.spinebound.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ToolbarItemTest {
    @Test
    fun `unknown and repeated names are dropped`() {
        assertEquals(
            listOf(ToolbarItem.SEARCH, ToolbarItem.ROTATE),
            toolbarOf(listOf("SEARCH", "NOPE", "SEARCH", "ROTATE"))
        )
    }

    @Test
    fun `no more than the limit is kept`() {
        assertEquals(ToolbarItem.entries.take(TOOLBAR_PINS.last), toolbarOf(ToolbarItem.entries.map { it.name }))
    }

    @Test
    fun `a list with nothing in it is no list`() {
        assertNull(toolbarOf(listOf("NOPE")))
        assertNull(toolbarOf(emptyList()))
    }
}
