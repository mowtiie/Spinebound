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
    onBookClick: (Long) -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
    // Books open next to the library rather than over it.
    opensBeside: Boolean = false,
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
            onBookClick = onBookClick,
            onSettingsClick = onSettingsClick,
            onAddFilesClick = { filePicker.launch(arrayOf("application/epub+zip")) },
            onAddFolderClick = { folderPicker.launch(null) },
            onSortSelected = viewModel::onSortSelected,
            onLayoutSelected = viewModel::onLayoutSelected,
            onFilterToggled = viewModel::onFilterToggled,
            onFiltersCleared = viewModel::onFiltersCleared,
            onQueryChanged = viewModel::onQueryChanged,
            onSearchFilterToggled = viewModel::onSearchFilterToggled,
            onSelectionToggled = viewModel::onSelectionToggled,
            onSelectionCleared = viewModel::onSelectionCleared,
            onRemoveSelected = viewModel::onRemoveSelected,
            onUndoRemove = viewModel::onUndoRemove,
            onUndoExpired = viewModel::onUndoExpired,
            onMarkSelectedFinished = viewModel::onMarkSelectedFinished,
            onImportSummaryShown = viewModel::onImportSummaryShown
        ),
        modifier = modifier,
        opensBeside = opensBeside,
        isScreenReaderOn = rememberTouchExploration()
    )
}
