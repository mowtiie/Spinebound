package com.mowtiie.spinebound.ui.controls

import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.ReaderSettings

data class ReaderControlsUiState(
    val isLoading: Boolean = true,
    val app: AppSettings = AppSettings(),
    val isBrightnessSwipeOn: Boolean = false,
    // How the reader's page looks, for the auto-scroll sample.
    val reader: ReaderSettings = ReaderSettings()
)
