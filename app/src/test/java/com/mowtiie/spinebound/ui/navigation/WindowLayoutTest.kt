package com.mowtiie.spinebound.ui.navigation

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.ui.components.NavigationKind
import com.mowtiie.spinebound.ui.components.isAtLeastExpanded
import com.mowtiie.spinebound.ui.components.navigationKind
import com.mowtiie.spinebound.ui.components.paneWidth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowLayoutTest {
    private fun kind(width: Int, height: Int) = navigationKind(DpSize(width.dp, height.dp))

    @Test
    fun `navigation follows the window's width`() {
        assertEquals(NavigationKind.MODAL_DRAWER, kind(599, 900))
        assertEquals(NavigationKind.RAIL, kind(600, 900))
        assertEquals(NavigationKind.RAIL, kind(1199, 800))
        assertEquals(NavigationKind.WIDE_RAIL, kind(1200, 800))
    }

    @Test
    fun `a short window keeps the drawer however wide it is`() {
        assertEquals(NavigationKind.MODAL_DRAWER, kind(900, 479))
        assertEquals(NavigationKind.RAIL, kind(900, 480))
    }

    @Test
    fun `two panes start at expanded width and widen at large`() {
        assertFalse(isAtLeastExpanded(839.dp))
        assertTrue(isAtLeastExpanded(840.dp))
        assertEquals(360.dp, paneWidth(1199.dp))
        assertEquals(412.dp, paneWidth(1200.dp))
    }
}
