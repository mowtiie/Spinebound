package com.mowtiie.spinebound.ui.controls

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun ReaderControlsRoute(
    onBackClick: () -> Unit,
    onToolbarClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReaderControlsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ReaderControlsScreen(
        uiState = uiState,
        actions = ReaderControlsActions(
            onBackClick = onBackClick,
            onToolbarClick = onToolbarClick,
            onTapZoneSelected = viewModel::onTapZoneSelected,
            onPresetSelected = viewModel::onPresetSelected,
            onSwipeActionSelected = viewModel::onSwipeActionSelected,
            onVolumeActionSelected = viewModel::onVolumeActionSelected,
            onStatusHoldSelected = viewModel::onStatusHoldSelected,
            onAutoScrollSpeedSelected = viewModel::onAutoScrollSpeedSelected,
            onBrightnessSwipeChanged = viewModel::onBrightnessSwipeChanged
        ),
        modifier = modifier
    )
}
