package com.mowtiie.spinebound.ui.reader

import android.view.KeyEvent

enum class ReaderKey { PREVIOUS_PAGE, NEXT_PAGE, SEARCH }

// What a key does in the reader, or null where it is left to whatever has focus.
fun readerKey(
    keyCode: Int,
    isCtrlPressed: Boolean,
    isShiftPressed: Boolean,
    isRightToLeft: Boolean,
    canTurnPages: Boolean,
    areControlsShown: Boolean
): ReaderKey? {
    if (isCtrlPressed) return ReaderKey.SEARCH.takeIf { keyCode == KeyEvent.KEYCODE_F }
    if (!canTurnPages) return null
    return when (keyCode) {
        KeyEvent.KEYCODE_PAGE_UP -> ReaderKey.PREVIOUS_PAGE

        KeyEvent.KEYCODE_PAGE_DOWN -> ReaderKey.NEXT_PAGE

        // With the controls up, the arrows move between them and Space presses one.
        else -> if (areControlsShown) null else pageKey(keyCode, isShiftPressed, isRightToLeft)
    }
}

private fun pageKey(keyCode: Int, isShiftPressed: Boolean, isRightToLeft: Boolean): ReaderKey? = when (keyCode) {
    KeyEvent.KEYCODE_DPAD_LEFT -> if (isRightToLeft) ReaderKey.NEXT_PAGE else ReaderKey.PREVIOUS_PAGE
    KeyEvent.KEYCODE_DPAD_RIGHT -> if (isRightToLeft) ReaderKey.PREVIOUS_PAGE else ReaderKey.NEXT_PAGE
    KeyEvent.KEYCODE_SPACE -> if (isShiftPressed) ReaderKey.PREVIOUS_PAGE else ReaderKey.NEXT_PAGE
    else -> null
}
