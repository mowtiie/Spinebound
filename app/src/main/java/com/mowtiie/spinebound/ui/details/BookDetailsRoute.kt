package com.mowtiie.spinebound.ui.details

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.withResumed

@Composable
fun BookDetailsRoute(
    onBackClick: () -> Unit,
    onReadClick: (Long) -> Unit,
    onBookmarksClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BookDetailsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.onFileLocated(it.toString()) }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(uiState.isGone) {
        // Back navigation is ignored until the screen is resumed, so wait for that.
        if (uiState.isGone) lifecycle.withResumed { onBackClick() }
    }

    BookDetailsScreen(
        uiState = uiState,
        onBackClick = onBackClick,
        onReadClick = { uiState.book?.let { onReadClick(it.id) } },
        onFinishedToggle = viewModel::onFinishedToggled,
        onBookmarksClick = { uiState.book?.let { onBookmarksClick(it.id) } },
        onRemoveConfirm = viewModel::onRemoveConfirmed,
        onLocateClick = { filePicker.launch(arrayOf("application/epub+zip")) },
        onLocateResultShown = viewModel::onLocateResultShown,
        modifier = modifier
    )
}
