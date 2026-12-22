package com.mowtiie.spinebound.ui.toolbar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun ToolbarRoute(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ToolbarViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ToolbarScreen(
        uiState = uiState,
        actions = ToolbarActions(
            onBackClick = onBackClick,
            onPin = viewModel::onPin,
            onUnpin = viewModel::onUnpin,
            onMove = viewModel::onMove,
            onReset = viewModel::onReset
        ),
        modifier = modifier
    )
}
