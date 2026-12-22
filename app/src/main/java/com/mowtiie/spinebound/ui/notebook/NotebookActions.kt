package com.mowtiie.spinebound.ui.notebook

import com.mowtiie.spinebound.domain.model.Bookmark
import com.mowtiie.spinebound.domain.model.Highlight

// The screen's events, grouped so previews can omit them.
data class NotebookActions(
    // Opens the navigation drawer; null while the drawer is always open.
    val onMenuClick: (() -> Unit)? = null,
    val onBookSelected: (Long) -> Unit = {},
    val onBackToBooks: () -> Unit = {},
    val onQueryChanged: (String) -> Unit = {},
    val onBookSortSelected: (BookmarkBookSort) -> Unit = {},
    val onBookmarkSortSelected: (BookmarkSort) -> Unit = {},
    val onTabSelected: (NotebookTab) -> Unit = {},
    val onSearchScopeToggled: (NotebookSearchScope) -> Unit = {},
    val onReadClick: (bookId: Long) -> Unit = {},
    val onBookmarkClick: (bookId: Long, bookmarkId: Long) -> Unit = { _, _ -> },
    // Opens the details of a book whose file is missing.
    val onMissingBookClick: (bookId: Long) -> Unit = {},
    val onHighlightClick: (bookId: Long, highlightId: Long) -> Unit = { _, _ -> },
    val onDelete: (Bookmark) -> Unit = {},
    val onDeleteHighlight: (Highlight) -> Unit = {},
    val onUndo: (RemovedMarks) -> Unit = {},
    val onUndoExpired: (RemovedMarks) -> Unit = {},
    val onShareNotes: () -> Unit = {},
    val onSaveNotes: () -> Unit = {},
    val onNotesNoticeShown: () -> Unit = {}
)
