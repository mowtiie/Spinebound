package com.mowtiie.spinebound.ui.history

import com.mowtiie.spinebound.domain.model.HistorySort
import com.mowtiie.spinebound.domain.model.SortDirection

// The screen's events, grouped so previews can omit them.
data class HistoryActions(
    // Opens the navigation drawer; null while the drawer is always open.
    val onMenuClick: (() -> Unit)? = null,
    // Continues reading, or opens the details of a book whose file is missing.
    val onQueryChanged: (String) -> Unit = {},
    val onSortSelected: (HistorySort) -> Unit = {},
    val onSortDirectionSelected: (SortDirection) -> Unit = {},
    val onBookClick: (Long) -> Unit = {},
    val onBookLongClick: (Long) -> Unit = {}
)
