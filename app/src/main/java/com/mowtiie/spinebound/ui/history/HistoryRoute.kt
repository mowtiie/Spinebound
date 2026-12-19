package com.mowtiie.spinebound.ui.history

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun HistoryRoute(
    onReadClick: (Long) -> Unit,
    onDetailsClick: (Long) -> Unit,
    onMenuClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    HistoryScreen(
        uiState = uiState,
        actions = HistoryActions(
            onMenuClick = onMenuClick,
            onQueryChanged = viewModel::onQueryChanged,
            onSortSelected = viewModel::onSortSelected,
            onSortDirectionSelected = viewModel::onSortDirectionSelected,
            onBookClick = { id ->
                // A missing file cannot be read; its details say how to find it.
                val book = uiState.groups.flatMap { it.books }.firstOrNull { it.id == id }
                if (book?.isMissing == true) onDetailsClick(id) else onReadClick(id)
            },
            onBookLongClick = onDetailsClick
        ),
        modifier = modifier
    )
}
