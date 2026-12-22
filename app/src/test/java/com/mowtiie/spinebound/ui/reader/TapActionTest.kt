package com.mowtiie.spinebound.ui.reader

import com.mowtiie.spinebound.domain.model.ReaderAction
import com.mowtiie.spinebound.domain.model.TapZonePreset
import org.junit.Assert.assertEquals
import org.junit.Test

class TapActionTest {
    private val thirds = TapZonePreset.THIRDS.zones

    @Test
    fun `the sides turn pages and the middle shows the controls`() {
        assertEquals(ReaderAction.PREVIOUS_PAGE, tapAction(0.1f, 0.5f, isRightToLeft = false, thirds))
        assertEquals(ReaderAction.CONTROLS, tapAction(0.5f, 0.5f, isRightToLeft = false, thirds))
        assertEquals(ReaderAction.NEXT_PAGE, tapAction(0.9f, 0.5f, isRightToLeft = false, thirds))
    }

    @Test
    fun `right-to-left books turn the other way`() {
        assertEquals(ReaderAction.NEXT_PAGE, tapAction(0.1f, 0.5f, isRightToLeft = true, thirds))
        assertEquals(ReaderAction.PREVIOUS_PAGE, tapAction(0.9f, 0.5f, isRightToLeft = true, thirds))
        assertEquals(ReaderAction.CONTROLS, tapAction(0.5f, 0.5f, isRightToLeft = true, thirds))
    }

    @Test
    fun `the tap's height picks the row`() {
        val zones = TapZonePreset.ONE_HAND.zones

        assertEquals(ReaderAction.PREVIOUS_PAGE, tapAction(0.9f, 0.1f, isRightToLeft = false, zones))
        assertEquals(ReaderAction.NEXT_PAGE, tapAction(0.9f, 0.9f, isRightToLeft = false, zones))
    }
}
