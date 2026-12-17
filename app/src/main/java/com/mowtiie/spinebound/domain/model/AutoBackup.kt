package com.mowtiie.spinebound.domain.model

enum class BackupFrequency(val days: Long) { DAILY(1), WEEKLY(7), MONTHLY(30) }

val BACKUPS_KEPT_OPTIONS = listOf(3, 5, 10, 20)

const val DEFAULT_BACKUPS_KEPT = 5

// How an automatic backup went. An unchanged library counts as backed up.
enum class BackupRunResult { BACKED_UP, NOTHING_TO_BACK_UP, FOLDER_UNAVAILABLE, FAILED }

data class AutoBackupSettings(
    val isEnabled: Boolean = false,
    val folderUri: String? = null,
    val frequency: BackupFrequency = BackupFrequency.WEEKLY,
    val backupsKept: Int = DEFAULT_BACKUPS_KEPT,
    // When a backup was last written, and what was in it.
    val lastBackupAt: Long? = null,
    val lastHash: String? = null,
    val lastRunAt: Long? = null,
    val lastResult: BackupRunResult? = null
)

data class AutoBackupState(
    val settings: AutoBackupSettings = AutoBackupSettings(),
    val folderPath: String? = null,
    // False without a folder, or once access to it is gone, as after an Android restore.
    val isFolderUsable: Boolean = false,
    val isRunning: Boolean = false
)
