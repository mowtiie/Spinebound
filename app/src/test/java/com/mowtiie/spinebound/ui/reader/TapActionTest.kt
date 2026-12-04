package com.mowtiie.spinebound.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class TapActionTest {
    @Test
    fun `thirds turn back, toggle and turn forward`() {
        assertEquals(TapAction.PREVIOUS_PAGE, tapAction(0.1f, isRightToLeft = false, zonesEnabled = true))
        assertEquals(TapAction.TOGGLE_CONTROLS, tapAction(0.5f, isRightToLeft = false, zonesEnabled = true))
        assertEquals(TapAction.NEXT_PAGE, tapAction(0.9f, isRightToLeft = false, zonesEnabled = true))
    }

    @Test
    fun `right to left books mirror the zones`() {
        assertEquals(TapAction.NEXT_PAGE, tapAction(0.1f, isRightToLeft = true, zonesEnabled = true))
        assertEquals(TapAction.PREVIOUS_PAGE, tapAction(0.9f, isRightToLeft = true, zonesEnabled = true))
    }

    @Test
    fun `with zones off every tap toggles the controls`() {
        assertEquals(TapAction.TOGGLE_CONTROLS, tapAction(0.1f, isRightToLeft = false, zonesEnabled = false))
        assertEquals(TapAction.TOGGLE_CONTROLS, tapAction(0.9f, isRightToLeft = false, zonesEnabled = false))
    }
}
