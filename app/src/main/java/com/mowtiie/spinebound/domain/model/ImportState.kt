package com.mowtiie.spinebound.domain.model

data class ImportProgress(val done: Int, val total: Int)

data class ImportSummary(
    val added: Int = 0,
    val skipped: Int = 0,
    val failed: Int = 0,
    val limitReached: Boolean = false,
    val folderFailed: Boolean = false
) {
    val isEmpty: Boolean get() = this == ImportSummary()

    operator fun plus(other: ImportSummary) = ImportSummary(
        added = added + other.added,
        skipped = skipped + other.skipped,
        failed = failed + other.failed,
        limitReached = limitReached || other.limitReached,
        folderFailed = folderFailed || other.folderFailed
    )
}

data class ImportState(val progress: ImportProgress? = null, val summary: ImportSummary? = null)
