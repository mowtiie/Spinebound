package com.mowtiie.spinebound.ui.reader

import com.mowtiie.spinebound.domain.model.ReaderAction

private const val FIRST_THIRD = 1f / 3f
private const val LAST_THIRD = 2f / 3f

// x and y are the tap's position as fractions of the page. Right-to-left books turn the other way.
fun tapAction(x: Float, y: Float, isRightToLeft: Boolean, zones: List<ReaderAction>): ReaderAction {
    val action = zones[third(y) * 3 + third(x)]
    return when {
        !isRightToLeft -> action
        action == ReaderAction.NEXT_PAGE -> ReaderAction.PREVIOUS_PAGE
        action == ReaderAction.PREVIOUS_PAGE -> ReaderAction.NEXT_PAGE
        else -> action
    }
}

private fun third(fraction: Float): Int = when {
    fraction < FIRST_THIRD -> 0
    fraction > LAST_THIRD -> 2
    else -> 1
}
