package com.mowtiie.spinebound.ui.folders

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun WatchedFoldersRoute(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WatchedFoldersViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let { viewModel.onFolderPicked(it.toString()) }
    }

    WatchedFoldersScreen(
        uiState = uiState,
        onBackClick = onBackClick,
        onAddClick = { folderPicker.launch(null) },
        onRemoveConfirm = viewModel::onRemoveConfirmed,
        onSummaryShown = viewModel::onSummaryShown,
        modifier = modifier
    )
}
