package com.mowtiie.spinebound.ui.controls

import com.mowtiie.spinebound.domain.model.ReaderAction
import com.mowtiie.spinebound.domain.model.TapZonePreset

// The screen's events, grouped so previews can omit them.
data class ReaderControlsActions(
    val onBackClick: () -> Unit = {},
    val onToolbarClick: () -> Unit = {},
    val onTapZoneSelected: (Int, ReaderAction) -> Unit = { _, _ -> },
    val onPresetSelected: (TapZonePreset) -> Unit = {},
    val onSwipeActionSelected: (up: Boolean, ReaderAction) -> Unit = { _, _ -> },
    val onVolumeActionSelected: (down: Boolean, ReaderAction) -> Unit = { _, _ -> },
    val onStatusHoldSelected: (Int, ReaderAction) -> Unit = { _, _ -> },
    val onAutoScrollSpeedSelected: (Int) -> Unit = {},
    val onBrightnessSwipeChanged: (Boolean) -> Unit = {}
)
