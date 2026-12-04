package com.mowtiie.spinebound.ui.reader

enum class TapAction { PREVIOUS_PAGE, NEXT_PAGE, TOGGLE_CONTROLS }

private const val LEFT_THIRD = 1f / 3f
private const val RIGHT_THIRD = 2f / 3f

// x is the tap's horizontal position as a fraction of the page width.
fun tapAction(x: Float, isRightToLeft: Boolean, zonesEnabled: Boolean): TapAction = when {
    !zonesEnabled -> TapAction.TOGGLE_CONTROLS
    x < LEFT_THIRD -> if (isRightToLeft) TapAction.NEXT_PAGE else TapAction.PREVIOUS_PAGE
    x > RIGHT_THIRD -> if (isRightToLeft) TapAction.PREVIOUS_PAGE else TapAction.NEXT_PAGE
    else -> TapAction.TOGGLE_CONTROLS
}
