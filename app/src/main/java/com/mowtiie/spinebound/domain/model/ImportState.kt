package com.mowtiie.spinebound.domain.model

data class ImportProgress(val done: Int, val total: Int) {
    // How many there are is not known while a folder is still being listed.
    val isLooking: Boolean get() = total == 0

    // The one being worked on counts, so the first shows as 1 of n.
    val current: Int get() = (done + 1).coerceAtMost(total)
}

data class ImportSummary(
    val added: Int = 0,
    // Books the library already held, whose files were missing.
    val found: Int = 0,
    val skipped: Int = 0,
    val failed: Int = 0,
    val limitReached: Boolean = false,
    val folderFailed: Boolean = false
) {
    val isEmpty: Boolean get() = this == ImportSummary()

    operator fun plus(other: ImportSummary) = ImportSummary(
        added = added + other.added,
        found = found + other.found,
        skipped = skipped + other.skipped,
        failed = failed + other.failed,
        limitReached = limitReached || other.limitReached,
        folderFailed = folderFailed || other.folderFailed
    )
}

data class ImportState(val progress: ImportProgress? = null, val summary: ImportSummary? = null)
