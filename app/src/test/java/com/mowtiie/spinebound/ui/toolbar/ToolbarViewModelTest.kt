package com.mowtiie.spinebound.ui.toolbar

import com.mowtiie.spinebound.domain.model.DEFAULT_TOOLBAR
import com.mowtiie.spinebound.domain.model.TOOLBAR_PINS
import com.mowtiie.spinebound.domain.model.ToolbarItem
import com.mowtiie.spinebound.fake.FakeAppPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ToolbarViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val preferences = FakeAppPreferencesRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun TestScope.viewModel(): ToolbarViewModel {
        preferences.emit(com.mowtiie.spinebound.domain.model.AppSettings())
        return ToolbarViewModel(preferences).also { it.uiState.launchIn(backgroundScope) }
    }

    @Test
    fun `nothing more is pinned once it is full`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.onPin(ToolbarItem.ROTATE)

        assertEquals(DEFAULT_TOOLBAR, viewModel.uiState.value.pinned)
        viewModel.onUnpin(ToolbarItem.SEARCH)
        viewModel.onPin(ToolbarItem.ROTATE)
        assertEquals(ToolbarItem.ROTATE, viewModel.uiState.value.pinned.last())
        assertEquals(TOOLBAR_PINS.last, viewModel.uiState.value.pinned.size)
    }

    @Test
    fun `the last pinned button stays`() = runTest(dispatcher) {
        val viewModel = viewModel()

        ToolbarItem.entries.forEach(viewModel::onUnpin)

        assertEquals(1, viewModel.uiState.value.pinned.size)
    }

    @Test
    fun `a button moves to a place and the order can be reset`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.onMove(ToolbarItem.DAY_NIGHT, 0)

        assertEquals(ToolbarItem.DAY_NIGHT, viewModel.uiState.value.pinned.first())
        assertEquals(DEFAULT_TOOLBAR.size, viewModel.uiState.value.pinned.size)
        viewModel.onReset()
        assertEquals(DEFAULT_TOOLBAR, viewModel.uiState.value.pinned)
    }
}
