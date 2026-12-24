package com.mowtiie.spinebound.ui.reader

import com.mowtiie.spinebound.domain.model.Bookmark
import com.mowtiie.spinebound.domain.model.ContentsTab
import com.mowtiie.spinebound.domain.model.Highlight
import com.mowtiie.spinebound.domain.model.HighlightColor
import com.mowtiie.spinebound.domain.model.HighlightStyle
import com.mowtiie.spinebound.domain.model.SearchHit
import com.mowtiie.spinebound.domain.model.SleepTimer
import com.mowtiie.spinebound.domain.model.TocEntry

// The screen's events, grouped so previews can omit them.
data class ReaderActions(
    val onBackClick: () -> Unit = {},
    val onInfoClick: () -> Unit = {},
    val onCustomizeToolbarClick: () -> Unit = {},
    val onStatusBarHeld: (Int) -> Unit = {},
    val onAutoScrollClick: () -> Unit = {},
    val onAutoScrollPlayPause: () -> Unit = {},
    val onAutoScrollSpeedChanged: (Int) -> Unit = {},
    val onAutoScrollStop: () -> Unit = {},
    val onAutoScrollNoticeShown: () -> Unit = {},
    val onAutoScrollModeAccepted: () -> Unit = {},
    val onReadAloudClick: () -> Unit = {},
    val onReadAloudPlayPause: () -> Unit = {},
    val onReadAloudPrevious: () -> Unit = {},
    val onReadAloudNext: () -> Unit = {},
    val onReadAloudStop: () -> Unit = {},
    val onBackToSpeech: () -> Unit = {},
    val onVoiceSettingsClick: () -> Unit = {},
    val onVoiceSettingsDismiss: () -> Unit = {},
    val onReadAloudSpeedChange: (Float) -> Unit = {},
    val onReadAloudPitchChange: (Float) -> Unit = {},
    val onReadAloudVoiceSelect: (String?) -> Unit = {},
    val onSleepTimerSelect: (SleepTimer) -> Unit = {},
    val onInstallVoiceClick: () -> Unit = {},
    val onReadAloudErrorShown: () -> Unit = {},
    // Null where the system ignores such a request, which hides the button.
    val onRotateClick: (() -> Unit)? = null,
    val onPageButtonClick: (Boolean) -> Unit = {},
    val onContentsClick: () -> Unit = {},
    val onContentsDismiss: () -> Unit = {},
    val onChapterSelected: (TocEntry) -> Unit = {},
    val onSliderMoved: (Float) -> Unit = {},
    val onSliderReleased: () -> Unit = {},
    val onJumpBack: () -> Unit = {},
    val onJumpBackExpired: () -> Unit = {},
    val onLocateClick: () -> Unit = {},
    val onLocateResultShown: () -> Unit = {},
    val onSettingsClick: () -> Unit = {},
    val onSettingsDismiss: () -> Unit = {},
    val onDayNightToggle: () -> Unit = {},
    val onNoticeShown: () -> Unit = {},
    val onLookNoticeUndo: () -> Unit = {},
    val onLookNoticeShown: () -> Unit = {},
    val onLongChaptersNoticeShown: () -> Unit = {},
    val onSearchClick: () -> Unit = {},
    val onSearchDismiss: () -> Unit = {},
    val onSearchQueryChange: (String) -> Unit = {},
    val onSearchSubmit: () -> Unit = {},
    val onSearchResultSelect: (SearchHit) -> Unit = {},
    val onBookmarkToggle: () -> Unit = {},
    val onBookmarkNoteSave: (String) -> Unit = {},
    val onBookmarkNoteDismiss: () -> Unit = {},
    val onContentsTabSelect: (ContentsTab) -> Unit = {},
    val onContentsQueryChange: (ContentsTab, String) -> Unit = { _, _ -> },
    val onContentsOrderToggle: (ContentsTab) -> Unit = {},
    val onBookmarkSelect: (Bookmark) -> Unit = {},
    val onHighlightSelect: (Highlight) -> Unit = {},
    val onBookmarkDelete: (Bookmark) -> Unit = {},
    val onRemovalUndo: () -> Unit = {},
    val onHighlightColorSelect: (Long, HighlightColor) -> Unit = { _, _ -> },
    val onHighlightStyleSelect: (Long, HighlightStyle) -> Unit = { _, _ -> },
    val onHighlightNoteChange: (Long, String) -> Unit = { _, _ -> },
    val onHighlightDelete: (Highlight) -> Unit = {},
    val onHighlightSheetDismiss: () -> Unit = {},
    val onHighlightNoteFocus: () -> Unit = {},
    val onHighlightNoticeUndo: () -> Unit = {},
    val onHighlightNoticeDismiss: () -> Unit = {},
    val onRemovalNoticeDismiss: () -> Unit = {},
    val display: DisplayActions = DisplayActions()
)
