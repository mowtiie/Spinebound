package com.mowtiie.spinebound.ui

import app.cash.turbine.test
import com.mowtiie.spinebound.MainDispatcherRule
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.ThemeMode
import com.mowtiie.spinebound.fake.FakeAppPreferencesRepository
import com.mowtiie.spinebound.fake.FakeBookRepository
import com.mowtiie.spinebound.fake.FakeImportRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MainViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val preferences = FakeAppPreferencesRepository()
    private val books = FakeBookRepository()
    private val imports = FakeImportRepository()

    private fun viewModel() = MainViewModel(preferences, books, imports)

    @Test
    fun `stays loading until preferences arrive, then follows them`() = runTest {
        viewModel().uiState.test {
            assertEquals(MainUiState(), awaitItem())

            preferences.emit(AppSettings(themeMode = ThemeMode.DARK, dynamicColor = false))

            assertEquals(MainUiState(isLoading = false, themeMode = ThemeMode.DARK, dynamicColor = false), awaitItem())
        }
    }

    @Test
    fun `purges leftover removals at start and rescans on foreground`() = runTest {
        viewModel().onAppForegrounded()

        assertEquals(listOf("purge null"), books.calls)
        assertEquals(listOf("rescan"), imports.calls)
    }
}
