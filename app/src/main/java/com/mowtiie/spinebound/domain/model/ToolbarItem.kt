package com.mowtiie.spinebound.domain.model

// A button of the reader's bottom toolbar. Those not pinned to it are in its More menu.
enum class ToolbarItem {
    CONTENTS,
    BOOKMARK,
    SEARCH,
    DISPLAY_SETTINGS,
    DAY_NIGHT,
    BOOK_DETAILS,
    ROTATE,
    AUTO_SCROLL,
    READ_ALOUD
}

// How many can be pinned. Five and the More button fill a narrow phone.
val TOOLBAR_PINS = 1..5

val DEFAULT_TOOLBAR = listOf(
    ToolbarItem.CONTENTS,
    ToolbarItem.BOOKMARK,
    ToolbarItem.SEARCH,
    ToolbarItem.DISPLAY_SETTINGS,
    ToolbarItem.DAY_NIGHT
)

// Stored or imported pins: unknown and repeated names are dropped, and a list with none left is no list.
fun toolbarOf(names: List<String>): List<ToolbarItem>? = names
    .mapNotNull { name -> ToolbarItem.entries.firstOrNull { it.name == name } }
    .distinct()
    .take(TOOLBAR_PINS.last)
    .ifEmpty { null }
