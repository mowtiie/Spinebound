package com.mowtiie.spinebound.ui.folders

import com.mowtiie.spinebound.MainDispatcherRule
import com.mowtiie.spinebound.domain.model.ImportState
import com.mowtiie.spinebound.domain.model.ImportSummary
import com.mowtiie.spinebound.domain.model.WatchedFolder
import com.mowtiie.spinebound.fake.FakeFolderRepository
import com.mowtiie.spinebound.fake.FakeImportRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WatchedFoldersViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val folders = FakeFolderRepository()
    private val imports = FakeImportRepository()
    private val books = WatchedFolder(1, "content://tree/books", "Books", null, "Books")

    private fun TestScope.viewModel(): WatchedFoldersViewModel {
        val viewModel = WatchedFoldersViewModel(folders, imports)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        return viewModel
    }

    @Test
    fun `is loading until the folders are read`() = runTest {
        val viewModel = viewModel()
        assertTrue(viewModel.uiState.value.isLoading)

        folders.folders.emit(listOf(books))

        assertEquals(listOf(books), viewModel.uiState.value.folders)
    }

    @Test
    fun `adding and removing are passed on, and a summary is shown once`() = runTest {
        val viewModel = viewModel()
        folders.folders.emit(listOf(books))

        viewModel.onFolderPicked("content://tree/more")
        viewModel.onRemoveConfirmed(1, removeBooks = true)
        imports.state.value = ImportState(summary = ImportSummary(added = 2))
        assertEquals(ImportSummary(added = 2), viewModel.uiState.value.summary)
        viewModel.onSummaryShown()

        assertEquals(listOf("folder content://tree/more", "consume"), imports.calls)
        assertEquals(listOf(1L to true), folders.removed)
        assertNull(viewModel.uiState.value.summary)
    }
}
