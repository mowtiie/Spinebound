package com.mowtiie.spinebound.domain.model

// What a tap, swipe, key or long press in the reader can do.
enum class ReaderAction {
    PREVIOUS_PAGE,
    NEXT_PAGE,
    CONTROLS,
    BOOKMARK,
    CONTENTS,
    SEARCH,
    DISPLAY_SETTINGS,
    DAY_NIGHT,
    AUTO_SCROLL,
    READ_ALOUD,
    NOTHING;

    val isPageTurn: Boolean get() = this == PREVIOUS_PAGE || this == NEXT_PAGE
}

// Tap zones are nine, row by row. The middle one always shows the controls, so they can't be lost.
const val TAP_ZONE_COUNT = 9
const val CENTER_TAP_ZONE = 4

// The status bar's left, middle and right.
const val STATUS_HOLD_COUNT = 3

val DEFAULT_STATUS_HOLD = listOf(ReaderAction.DAY_NIGHT, ReaderAction.DISPLAY_SETTINGS, ReaderAction.AUTO_SCROLL)

// Auto-scroll speeds, in steps; each is this many dp a second faster.
val AUTO_SCROLL_SPEEDS = 1..10
const val DEFAULT_AUTO_SCROLL_SPEED = 3
const val AUTO_SCROLL_DP_PER_STEP = 5

enum class TapZonePreset(val zones: List<ReaderAction>) {
    THIRDS(zonesOf("PCNPCNPCN")),
    ONE_HAND(zonesOf("PPPNCNNNN")),
    FORWARD(zonesOf("NCNNCNPCN")),
    OFF(zonesOf("CCCCCCCCC"))
}

private fun zonesOf(layout: String): List<ReaderAction> = layout.map {
    when (it) {
        'P' -> ReaderAction.PREVIOUS_PAGE
        'N' -> ReaderAction.NEXT_PAGE
        else -> ReaderAction.CONTROLS
    }
}

fun readerActionOf(name: String?): ReaderAction? = ReaderAction.entries.firstOrNull { it.name == name }

// Stored or imported zones: a list of the wrong size is no list, and an unknown action does nothing.
fun tapZonesOf(names: List<String>): List<ReaderAction>? = names.takeIf { it.size == TAP_ZONE_COUNT }
    ?.mapIndexed { index, name ->
        if (index == CENTER_TAP_ZONE) ReaderAction.CONTROLS else readerActionOf(name) ?: ReaderAction.NOTHING
    }

fun statusHoldOf(names: List<String>): List<ReaderAction>? = names.takeIf { it.size == STATUS_HOLD_COUNT }
    ?.map { readerActionOf(it) ?: ReaderAction.NOTHING }
