package com.mowtiie.spinebound.domain.model

sealed interface BackupOutcome {
    data object Exported : BackupOutcome

    // books counts the books in the file, whether new to this library or merged into one already there.
    data class Imported(val books: Int, val bookmarks: Int, val bookIds: Set<Long> = emptySet()) : BackupOutcome

    // The file was read but is not a Spinebound backup, or is from a newer version.
    data object NotABackup : BackupOutcome

    // The file could not be read or written.
    data object Failed : BackupOutcome
}
