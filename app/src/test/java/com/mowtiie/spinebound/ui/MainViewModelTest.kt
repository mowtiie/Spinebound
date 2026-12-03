package com.mowtiie.spinebound.ui

import app.cash.turbine.test
import com.mowtiie.spinebound.MainDispatcherRule
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.ThemeMode
import com.mowtiie.spinebound.fake.FakeAppPreferencesRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MainViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeAppPreferencesRepository()

    @Test
    fun `stays loading until preferences arrive, then follows them`() = runTest {
        MainViewModel(repository).uiState.test {
            assertEquals(MainUiState(), awaitItem())

            repository.emit(AppSettings(themeMode = ThemeMode.DARK, dynamicColor = false))

            assertEquals(MainUiState(isLoading = false, themeMode = ThemeMode.DARK, dynamicColor = false), awaitItem())
        }
    }
}
