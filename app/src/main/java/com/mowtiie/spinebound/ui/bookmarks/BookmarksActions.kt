package com.mowtiie.spinebound.ui.bookmarks

import com.mowtiie.spinebound.domain.model.Bookmark

// The screen's events, grouped so previews can omit them.
data class BookmarksActions(
    // Opens the navigation drawer; null while the drawer is always open.
    val onMenuClick: (() -> Unit)? = null,
    val onBookSelected: (Long) -> Unit = {},
    val onBackToBooks: () -> Unit = {},
    val onQueryChanged: (String) -> Unit = {},
    val onBookSortSelected: (BookmarkBookSort) -> Unit = {},
    val onBookmarkSortSelected: (BookmarkSort) -> Unit = {},
    val onBookmarkClick: (bookId: Long, bookmarkId: Long) -> Unit = { _, _ -> },
    // Opens the details of a book whose file is missing.
    val onMissingBookClick: (bookId: Long) -> Unit = {},
    val onDelete: (Bookmark) -> Unit = {},
    val onUndo: (List<Bookmark>) -> Unit = {},
    val onUndoExpired: (List<Bookmark>) -> Unit = {}
)
