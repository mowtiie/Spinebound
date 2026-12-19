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
    bookId: Long,
    onBackClick: () -> Unit,
    onReadClick: (Long) -> Unit,
    onBookmarksClick: (Long) -> Unit,
    onEditClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    // The reader has just saved their edits, which the screen says once.
    isEditSaved: Boolean = false,
    onEditSavedShown: () -> Unit = {},
    // Beside the library, where it is closed rather than gone back from.
    isInPane: Boolean = false,
    isOpenedFromReader: Boolean = false,
    // Where to go once the book is removed, when going back would not do.
    onRemoved: () -> Unit = onBackClick,
    // One for each book, since the pane shows different ones in the same place.
    viewModel: BookDetailsViewModel = hiltViewModel<BookDetailsViewModel, BookDetailsViewModel.Factory>(
        key = "details-$bookId"
    ) { it.create(bookId) }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.onFileLocated(it.toString()) }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(uiState.isGone, bookId) {
        // Back navigation is ignored until the screen is resumed, so wait for that.
        if (uiState.isGone) lifecycle.withResumed { onRemoved() }
    }

    BookDetailsScreen(
        uiState = uiState,
        onBackClick = onBackClick,
        onReadClick = { uiState.book?.let { onReadClick(it.id) } },
        onFinishedToggle = viewModel::onFinishedToggled,
        onFavoriteToggle = viewModel::onFavoriteToggled,
        onRatingSelected = viewModel::onRatingSelected,
        onBookmarksClick = { uiState.book?.let { onBookmarksClick(it.id) } },
        onEditClick = { uiState.book?.let { onEditClick(it.id) } },
        onRemoveConfirm = viewModel::onRemoveConfirmed,
        onLocateClick = { filePicker.launch(arrayOf("application/epub+zip")) },
        onLocateResultShown = viewModel::onLocateResultShown,
        onCoverClick = viewModel::onCoverOpened,
        onCoverClose = viewModel::onCoverClosed,
        onCoverSaveClick = viewModel::onCoverSaveClick,
        onCoverSaveResultShown = viewModel::onCoverSaveResultShown,
        modifier = modifier,
        isEditSaved = isEditSaved,
        onEditSavedShown = onEditSavedShown,
        isInPane = isInPane,
        isOpenedFromReader = isOpenedFromReader
    )
}
