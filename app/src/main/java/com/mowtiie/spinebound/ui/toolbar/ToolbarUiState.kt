package com.mowtiie.spinebound.ui.toolbar

import com.mowtiie.spinebound.domain.model.DEFAULT_TOOLBAR
import com.mowtiie.spinebound.domain.model.TOOLBAR_PINS
import com.mowtiie.spinebound.domain.model.ToolbarItem

data class ToolbarUiState(val isLoading: Boolean = true, val pinned: List<ToolbarItem> = DEFAULT_TOOLBAR) {
    val unpinned: List<ToolbarItem> get() = ToolbarItem.entries - pinned.toSet()
    val canPin: Boolean get() = pinned.size < TOOLBAR_PINS.last
    val canUnpin: Boolean get() = pinned.size > TOOLBAR_PINS.first
    val isDefault: Boolean get() = pinned == DEFAULT_TOOLBAR
}

// The screen's events, grouped so previews can omit them.
data class ToolbarActions(
    val onBackClick: () -> Unit = {},
    val onPin: (ToolbarItem) -> Unit = {},
    val onUnpin: (ToolbarItem) -> Unit = {},
    val onMove: (ToolbarItem, Int) -> Unit = { _, _ -> },
    val onReset: () -> Unit = {}
)
