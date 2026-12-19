package com.mowtiie.spinebound.ui.crash

enum class CrashNotice { COPIED, SAVED, SAVE_FAILED }

data class CrashReportUiState(
    // Null when there is nothing to ask about.
    val report: String? = null,
    val notice: CrashNotice? = null
)
