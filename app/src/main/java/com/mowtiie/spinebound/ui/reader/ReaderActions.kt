package com.mowtiie.spinebound.ui.reader

import com.mowtiie.spinebound.domain.model.TocEntry

// The screen's events, grouped so previews can omit them.
data class ReaderActions(
    val onBackClick: () -> Unit = {},
    val onContentsClick: () -> Unit = {},
    val onContentsDismiss: () -> Unit = {},
    val onChapterSelected: (TocEntry) -> Unit = {},
    val onSliderMoved: (Float) -> Unit = {},
    val onSliderReleased: () -> Unit = {},
    val onJumpBack: () -> Unit = {},
    val onLocateClick: () -> Unit = {},
    val onLocateResultShown: () -> Unit = {},
    val onSettingsClick: () -> Unit = {},
    val onSettingsDismiss: () -> Unit = {},
    val onDayNightToggle: () -> Unit = {},
    val onNoticeShown: () -> Unit = {},
    val display: DisplayActions = DisplayActions()
)
