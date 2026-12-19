package com.mowtiie.spinebound.ui.edit

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.withResumed

@Composable
fun EditBookRoute(
    bookId: Long,
    onClose: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
    // One for each book, since the pane shows different ones in the same place.
    viewModel: EditBookViewModel = hiltViewModel<EditBookViewModel, EditBookViewModel.Factory>(
        key = "edit-$bookId"
    ) { it.create(bookId) }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { viewModel.onCoverPicked(it.toString()) }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    // Left open, the keyboard would stay up over the screen this one goes back to.
    val close = {
        keyboard?.hide()
        focusManager.clearFocus()
        onClose()
    }
    val currentClose by rememberUpdatedState(close)
    val currentOnSaved by rememberUpdatedState {
        keyboard?.hide()
        focusManager.clearFocus()
        onSaved()
    }
    // Back navigation is ignored until the screen is resumed, so wait for that.
    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) lifecycle.withResumed { currentOnSaved() }
    }
    LaunchedEffect(uiState.isGone) {
        if (uiState.isGone) lifecycle.withResumed { currentClose() }
    }
    val requestClose = { if (uiState.hasChanges) viewModel.onDiscardRequested() else close() }
    BackHandler(enabled = !uiState.isSaving, onBack = requestClose)

    EditBookScreen(
        uiState = uiState,
        onFormChange = viewModel::onFormChange,
        onCloseClick = requestClose,
        onSaveClick = viewModel::onSaveClick,
        onChooseCoverClick = {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onFindCoverClick = viewModel::onFindCoverClick,
        onCoverLinkEntered = viewModel::onCoverLinkEntered,
        onRestoreCoverClick = viewModel::onCoverRestored,
        onRestoreAllClick = viewModel::onRestoreAll,
        onDiscardConfirm = close,
        onDiscardDismiss = viewModel::onDiscardDismissed,
        onSaveFailureShown = viewModel::onSaveFailureShown,
        onFindFailureShown = viewModel::onFindFailureShown,
        modifier = modifier
    )
}
