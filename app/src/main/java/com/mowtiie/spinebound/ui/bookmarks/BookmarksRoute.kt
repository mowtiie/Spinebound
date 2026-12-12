package com.mowtiie.spinebound.ui.bookmarks

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun BookmarksRoute(
    onBookmarkClick: (bookId: Long, bookmarkId: Long) -> Unit,
    onHighlightClick: (bookId: Long, highlightId: Long) -> Unit,
    onMissingBookClick: (bookId: Long) -> Unit,
    onMenuClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    viewModel: BookmarksViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    BookmarksScreen(
        uiState = uiState,
        actions = BookmarksActions(
            onMenuClick = onMenuClick,
            onBookSelected = viewModel::onBookSelected,
            onBackToBooks = viewModel::onBackToBooks,
            onQueryChanged = viewModel::onQueryChanged,
            onBookSortSelected = viewModel::onBookSortSelected,
            onBookmarkSortSelected = viewModel::onBookmarkSortSelected,
            onFilterToggle = viewModel::onFilterToggled,
            onFiltersClear = viewModel::onFiltersCleared,
            onBookmarkClick = onBookmarkClick,
            onHighlightClick = onHighlightClick,
            onMissingBookClick = onMissingBookClick,
            onDelete = viewModel::onDelete,
            onDeleteHighlight = viewModel::onDeleteHighlight,
            onUndo = viewModel::onUndo,
            onUndoExpired = viewModel::onUndoExpired
        ),
        modifier = modifier
    )
}
