package com.mowtiie.spinebound.ui.settings

import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.AutoBackupState
import com.mowtiie.spinebound.domain.model.BackupOutcome
import com.mowtiie.spinebound.domain.model.BackupRunResult
import com.mowtiie.spinebound.domain.model.ImportProgress
import com.mowtiie.spinebound.domain.model.ImportSummary
import com.mowtiie.spinebound.domain.model.ReaderSettings

data class SettingsUiState(
    val isLoading: Boolean = true,
    val app: AppSettings = AppSettings(),
    val folderCount: Int = 0,
    // There is something to empty, and nothing is being added.
    val canEmptyLibrary: Boolean = false,
    // Said once.
    val isLibraryEmptied: Boolean = false,
    // The same values the reader's display sheet changes.
    val reader: ReaderSettings = ReaderSettings(),
    // A "Rescan now" is under way. Progress is only known while new folders are first read.
    val isScanning: Boolean = false,
    val scanProgress: ImportProgress? = null,
    // What the last one came to, until shown. Empty means nothing new was found.
    val scanResult: ImportSummary? = null,
    // An export or import is under way, so another cannot be started.
    val isBackupRunning: Boolean = false,
    // How the last one went, until shown.
    val backupOutcome: BackupOutcome? = null,
    // Some of the books just imported are hidden by the library's filters.
    val importHidesBooks: Boolean = false,
    // The file chosen for an import that is still to be confirmed.
    val importUri: String? = null,
    // The app lock was asked for on a device with no screen lock.
    val isScreenLockMissing: Boolean = false,
    val autoBackup: AutoBackupState = AutoBackupState(),
    // How "Back up now" or choosing a folder went, until shown.
    val backupRunResult: BackupRunResult? = null
)
