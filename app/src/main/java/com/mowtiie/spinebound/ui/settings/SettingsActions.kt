package com.mowtiie.spinebound.ui.settings

import com.mowtiie.spinebound.domain.model.AppLockDelay
import com.mowtiie.spinebound.domain.model.BackupFrequency
import com.mowtiie.spinebound.domain.model.ContrastLevel
import com.mowtiie.spinebound.domain.model.MissingBooksBehavior
import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.ThemeMode

// The screen's events, grouped so previews can omit them.
data class SettingsActions(
    // Opens the navigation drawer; null while the drawer is always open.
    val onMenuClick: (() -> Unit)? = null,
    val onThemeModeSelected: (ThemeMode) -> Unit = {},
    val onDynamicColorChanged: (Boolean) -> Unit = {},
    val onContrastSelected: (ContrastLevel) -> Unit = {},
    val onReaderThemeSelected: (ReaderTheme) -> Unit = {},
    val onFontSelected: (ReaderFont) -> Unit = {},
    val onReadingModeSelected: (ReadingMode) -> Unit = {},
    val onReaderControlsClick: () -> Unit = {},
    val onToolbarClick: () -> Unit = {},
    val onKeepScreenOnChanged: (Boolean) -> Unit = {},
    val onContinueReadingCarouselChanged: (Boolean) -> Unit = {},
    val onWatchedFoldersClick: () -> Unit = {},
    val onRescanClick: () -> Unit = {},
    val onEmptyLibraryConfirmed: () -> Unit = {},
    val onLibraryEmptiedShown: () -> Unit = {},
    val onScanResultShown: () -> Unit = {},
    val onMissingBooksSelected: (MissingBooksBehavior) -> Unit = {},
    val onAppLockClick: () -> Unit = {},
    val onAppLockDelaySelected: (AppLockDelay) -> Unit = {},
    val onBlockScreenshotsChanged: (Boolean) -> Unit = {},
    val onSecuritySettingsClick: () -> Unit = {},
    val onScreenLockMissingDismissed: () -> Unit = {},
    val onExportClick: () -> Unit = {},
    val onImportClick: () -> Unit = {},
    val onImportConfirmed: (restoreSettings: Boolean) -> Unit = {},
    val onImportDismissed: () -> Unit = {},
    val onShowAllBooksClick: () -> Unit = {},
    val onBackupOutcomeShown: () -> Unit = {},
    val onAutoBackupChanged: (Boolean) -> Unit = {},
    val onBackupFolderClick: () -> Unit = {},
    val onBackupFrequencySelected: (BackupFrequency) -> Unit = {},
    val onBackupsKeptSelected: (Int) -> Unit = {},
    val onBackUpNowClick: () -> Unit = {},
    val onBackupRunResultShown: () -> Unit = {},
    val onVersionClick: () -> Unit = {},
    val onAuthorClick: () -> Unit = {},
    val onSourceClick: () -> Unit = {},
    val onPrivacyClick: () -> Unit = {},
    val onSupportClick: () -> Unit = {},
    val onLicenseClick: () -> Unit = {}
)
