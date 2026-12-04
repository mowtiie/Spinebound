package com.mowtiie.spinebound.ui.crash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mowtiie.spinebound.data.crash.CrashReportStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Looks once, when the app opens, for a report left by an earlier crash.
@HiltViewModel
class CrashReportViewModel @Inject constructor(private val store: CrashReportStore) : ViewModel() {
    private val state = MutableStateFlow(CrashReportUiState())
    val uiState: StateFlow<CrashReportUiState> = state.asStateFlow()

    init {
        viewModelScope.launch {
            // Read first: update() runs its block again if the state changes meanwhile.
            val report = store.read()
            state.update { it.copy(report = report) }
        }
    }

    fun onShowReportToggled() = state.update { it.copy(isShowingReport = !it.isShowingReport) }

    // The screen has put it on the clipboard, so the app's copy is no longer needed.
    fun onCopied() = finish(CrashNotice.COPIED)

    fun onDismissed() = finish(null)

    // A failed export keeps the report, to be tried again.
    fun onExportChosen(uri: String) {
        viewModelScope.launch {
            if (store.export(uri)) {
                finish(CrashNotice.SAVED)
            } else {
                state.update { it.copy(notice = CrashNotice.SAVE_FAILED) }
            }
        }
    }

    fun onNoticeShown() = state.update { it.copy(notice = null) }

    private fun finish(notice: CrashNotice?) {
        state.update { CrashReportUiState(notice = notice) }
        viewModelScope.launch { store.delete() }
    }
}
