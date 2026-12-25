package com.mowtiie.spinebound.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mowtiie.spinebound.ui.components.rememberTouchExploration

@Composable
fun LibraryRoute(
    onReadClick: (Long) -> Unit,
    onDetailsClick: (Long) -> Unit,
    onMenuClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    // Books open next to the library rather than over it.
    opensBeside: Boolean = false,
    openBookId: Long? = null,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        viewModel.onFilesPicked(uris.map { it.toString() })
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let { viewModel.onFolderPicked(it.toString()) }
    }

    LibraryScreen(
        uiState = uiState,
        actions = LibraryActions(
            onBookClick = { id ->
                // A missing file cannot be read; its details say how to find it.
                val book = (uiState.books + uiState.searchResults).firstOrNull { it.id == id }
                if (book?.isMissing == true) onDetailsClick(id) else onReadClick(id)
            },
            onSelectedDetailsClick = {
                uiState.selectedIds.singleOrNull()?.let {
                    viewModel.onSelectionCleared()
                    onDetailsClick(it)
                }
            },
            onAddFilesClick = { filePicker.launch(arrayOf("application/epub+zip")) },
            onAddFolderClick = { folderPicker.launch(null) },
            onSortSelected = viewModel::onSortSelected,
            onSortDirectionSelected = viewModel::onSortDirectionSelected,
            onLayoutSelected = viewModel::onLayoutSelected,
            onProgressStyleSelected = viewModel::onProgressStyleSelected,
            onProgressOnlyReadingChanged = viewModel::onProgressOnlyReadingChanged,
            onFilterToggled = viewModel::onFilterToggled,
            onFiltersCleared = viewModel::onFiltersCleared,
            onGroupFieldSelected = viewModel::onGroupFieldSelected,
            onGroupValueSelected = viewModel::onGroupValueSelected,
            onQueryChanged = viewModel::onQueryChanged,
            onSelectionToggled = viewModel::onSelectionToggled,
            onSelectionCleared = viewModel::onSelectionCleared,
            onRemoveSelected = viewModel::onRemoveSelected,
            onUndoRemove = viewModel::onUndoRemove,
            onUndoExpired = viewModel::onUndoExpired,
            onSelectAll = viewModel::onSelectAll,
            onFavoriteSelectedToggled = viewModel::onFavoriteSelectedToggled,
            onRateSelected = viewModel::onRateSelected,
            onStatusSelected = viewModel::onStatusSelected,
            onUndoReset = viewModel::onUndoReset,
            onUndoResetExpired = viewModel::onUndoResetExpired,
            onFavoritesFilterToggled = viewModel::onFavoritesFilterToggled,
            onImportSummaryShown = viewModel::onImportSummaryShown,
            onRefresh = viewModel::onRefresh,
            onUpToDateShown = viewModel::onUpToDateShown
        ),
        modifier = modifier,
        onMenuClick = onMenuClick,
        opensBeside = opensBeside,
        isScreenReaderOn = rememberTouchExploration(),
        openBookId = openBookId
    )
}
