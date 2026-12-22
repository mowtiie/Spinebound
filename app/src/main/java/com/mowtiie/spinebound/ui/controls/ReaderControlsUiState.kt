package com.mowtiie.spinebound.ui.controls

import com.mowtiie.spinebound.domain.model.AppSettings

data class ReaderControlsUiState(
    val isLoading: Boolean = true,
    val app: AppSettings = AppSettings(),
    val isBrightnessSwipeOn: Boolean = false
)
