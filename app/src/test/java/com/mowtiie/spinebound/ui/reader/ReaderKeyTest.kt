package com.mowtiie.spinebound.ui.reader

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReaderKeyTest {
    private fun key(
        keyCode: Int,
        isCtrl: Boolean = false,
        isShift: Boolean = false,
        isRightToLeft: Boolean = false,
        canTurnPages: Boolean = true,
        areControlsShown: Boolean = false
    ) = readerKey(keyCode, isCtrl, isShift, isRightToLeft, canTurnPages, areControlsShown)

    @Test
    fun arrowsPageKeysAndSpaceTurnPages() {
        assertEquals(ReaderKey.NEXT_PAGE, key(KeyEvent.KEYCODE_DPAD_RIGHT))
        assertEquals(ReaderKey.PREVIOUS_PAGE, key(KeyEvent.KEYCODE_DPAD_LEFT))
        assertEquals(ReaderKey.NEXT_PAGE, key(KeyEvent.KEYCODE_PAGE_DOWN))
        assertEquals(ReaderKey.PREVIOUS_PAGE, key(KeyEvent.KEYCODE_PAGE_UP))
        assertEquals(ReaderKey.NEXT_PAGE, key(KeyEvent.KEYCODE_SPACE))
        assertEquals(ReaderKey.PREVIOUS_PAGE, key(KeyEvent.KEYCODE_SPACE, isShift = true))
    }

    @Test
    fun rightToLeftBooksMirrorTheArrowsOnly() {
        assertEquals(ReaderKey.PREVIOUS_PAGE, key(KeyEvent.KEYCODE_DPAD_RIGHT, isRightToLeft = true))
        assertEquals(ReaderKey.NEXT_PAGE, key(KeyEvent.KEYCODE_DPAD_LEFT, isRightToLeft = true))
        assertEquals(ReaderKey.NEXT_PAGE, key(KeyEvent.KEYCODE_PAGE_DOWN, isRightToLeft = true))
        assertEquals(ReaderKey.NEXT_PAGE, key(KeyEvent.KEYCODE_SPACE, isRightToLeft = true))
    }

    @Test
    fun arrowsAndSpaceBelongToTheControlsWhileTheyShow() {
        assertNull(key(KeyEvent.KEYCODE_DPAD_RIGHT, areControlsShown = true))
        assertNull(key(KeyEvent.KEYCODE_SPACE, areControlsShown = true))
        assertEquals(ReaderKey.NEXT_PAGE, key(KeyEvent.KEYCODE_PAGE_DOWN, areControlsShown = true))
    }

    @Test
    fun scrolledPagesAreLeftToScroll() {
        assertNull(key(KeyEvent.KEYCODE_PAGE_DOWN, canTurnPages = false))
        assertNull(key(KeyEvent.KEYCODE_SPACE, canTurnPages = false))
        assertEquals(ReaderKey.SEARCH, key(KeyEvent.KEYCODE_F, isCtrl = true, canTurnPages = false))
    }

    @Test
    fun otherKeysAreNotTaken() {
        assertNull(key(KeyEvent.KEYCODE_F))
        assertNull(key(KeyEvent.KEYCODE_DPAD_RIGHT, isCtrl = true))
        assertNull(key(KeyEvent.KEYCODE_ENTER))
    }
}
