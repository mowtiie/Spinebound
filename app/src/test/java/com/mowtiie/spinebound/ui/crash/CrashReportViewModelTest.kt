package com.mowtiie.spinebound.ui.crash

import com.mowtiie.spinebound.MainDispatcherRule
import com.mowtiie.spinebound.data.crash.CrashReportStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class CrashReportViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakeStore(var report: String? = "report") : CrashReportStore {
        var canExport = true
        val exported = mutableListOf<String>()

        override suspend fun read(): String? = report

        override suspend fun delete() {
            report = null
        }

        override suspend fun export(uri: String): Boolean = canExport.also { if (it) exported += uri }
    }

    private val store = FakeStore()

    @Test
    fun `offers the report left by a crash, and nothing otherwise`() = runTest {
        assertEquals("report", CrashReportViewModel(store).uiState.value.report)
        assertNull(CrashReportViewModel(FakeStore(report = null)).uiState.value.report)
    }

    @Test
    fun `copying and dismissing both delete it`() = runTest {
        val copied = CrashReportViewModel(store)
        copied.onCopied()

        assertEquals(CrashReportUiState(notice = CrashNotice.COPIED), copied.uiState.value)
        assertNull(store.report)

        store.report = "another"
        val dismissed = CrashReportViewModel(store)
        dismissed.onDismissed()

        assertEquals(CrashReportUiState(), dismissed.uiState.value)
        assertNull(store.report)
    }

    @Test
    fun `an export that fails keeps the report`() = runTest {
        store.canExport = false
        val viewModel = CrashReportViewModel(store)

        viewModel.onExportChosen("content://out")

        assertEquals("report", viewModel.uiState.value.report)
        assertEquals(CrashNotice.SAVE_FAILED, viewModel.uiState.value.notice)
        assertEquals("report", store.report)
    }

    @Test
    fun `a successful export deletes it`() = runTest {
        val viewModel = CrashReportViewModel(store)

        viewModel.onExportChosen("content://out")

        assertEquals(listOf("content://out"), store.exported)
        assertNull(viewModel.uiState.value.report)
        assertNull(store.report)
    }
}
