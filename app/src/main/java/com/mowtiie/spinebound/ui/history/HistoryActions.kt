package com.mowtiie.spinebound.ui.history

// The screen's events, grouped so previews can omit them.
data class HistoryActions(
    // Opens the navigation drawer; null while the drawer is always open.
    val onMenuClick: (() -> Unit)? = null,
    // Continues reading, or opens the details of a book whose file is missing.
    val onQueryChanged: (String) -> Unit = {},
    val onBookClick: (Long) -> Unit = {},
    val onBookLongClick: (Long) -> Unit = {}
)
