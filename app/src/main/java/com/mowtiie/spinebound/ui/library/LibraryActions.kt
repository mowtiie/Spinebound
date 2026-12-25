package com.mowtiie.spinebound.ui.library

import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.GroupField
import com.mowtiie.spinebound.domain.model.LibraryLayout
import com.mowtiie.spinebound.domain.model.ProgressStyle
import com.mowtiie.spinebound.domain.model.ReadingSnapshot
import com.mowtiie.spinebound.domain.model.SortDirection

// The screen's events, grouped so previews can omit them.
data class LibraryActions(
    // Reads the book, or opens the details of one whose file is missing.
    val onBookClick: (Long) -> Unit = {},
    // Opens the details of the one book that is selected.
    val onSelectedDetailsClick: () -> Unit = {},
    val onAddFilesClick: () -> Unit = {},
    val onAddFolderClick: () -> Unit = {},
    val onSortSelected: (BookSort) -> Unit = {},
    val onSortDirectionSelected: (SortDirection) -> Unit = {},
    val onLayoutSelected: (LibraryLayout) -> Unit = {},
    val onProgressStyleSelected: (ProgressStyle) -> Unit = {},
    val onProgressOnlyReadingChanged: (Boolean) -> Unit = {},
    val onFilterToggled: (BookStatus) -> Unit = {},
    val onFiltersCleared: () -> Unit = {},
    val onGroupFieldSelected: (GroupField?) -> Unit = {},
    val onGroupValueSelected: (String?) -> Unit = {},
    val onQueryChanged: (String) -> Unit = {},
    val onSelectionToggled: (Long) -> Unit = {},
    val onSelectionCleared: () -> Unit = {},
    val onRemoveSelected: () -> Unit = {},
    val onUndoRemove: (Set<Long>) -> Unit = {},
    val onUndoExpired: (Set<Long>) -> Unit = {},
    val onSelectAll: () -> Unit = {},
    val onFavoriteSelectedToggled: () -> Unit = {},
    val onRateSelected: (Int?) -> Unit = {},
    val onStatusSelected: (StatusChoice) -> Unit = {},
    val onUndoReset: (List<ReadingSnapshot>) -> Unit = {},
    val onUndoResetExpired: (List<ReadingSnapshot>) -> Unit = {},
    val onFavoritesFilterToggled: () -> Unit = {},
    val onImportSummaryShown: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onUpToDateShown: () -> Unit = {}
)
