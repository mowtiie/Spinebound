package com.mowtiie.spinebound.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class TopLevelDestinationTest {
    // The drawer's screens fade through; a new one must be listed here to get the same motion.
    @Test
    fun `the drawer leads to the library, bookmarks, history and settings`() {
        assertEquals(
            listOf(Library::class, Bookmarks::class, History::class, Settings::class),
            TopLevelDestination.entries.map { it.routeClass }
        )
    }

    @Test
    fun `fade through is quick, the old screen gone before the new one comes in`() {
        assert(FADE_THROUGH_OUT_MILLIS + FADE_THROUGH_IN_MILLIS <= 300)
    }
}
