package com.mowtiie.spinebound.ui

import app.cash.turbine.test
import com.mowtiie.spinebound.MainDispatcherRule
import com.mowtiie.spinebound.data.security.AppLock
import com.mowtiie.spinebound.domain.model.AppLockDelay
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.ThemeMode
import com.mowtiie.spinebound.fake.FakeAppPreferencesRepository
import com.mowtiie.spinebound.fake.FakeBookRepository
import com.mowtiie.spinebound.fake.FakeDeviceLock
import com.mowtiie.spinebound.fake.FakeImportRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MainViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val preferences = FakeAppPreferencesRepository()
    private val books = FakeBookRepository()
    private val imports = FakeImportRepository()

    private var now = 0L
    private val appLock = AppLock { now }
    private val deviceLock = FakeDeviceLock()

    private fun viewModel() = MainViewModel(preferences, books, imports, appLock, deviceLock)

    @Test
    fun `stays loading until preferences arrive, then follows them`() = runTest {
        viewModel().uiState.test {
            assertEquals(MainUiState(), awaitItem())

            preferences.emit(AppSettings(themeMode = ThemeMode.DARK, dynamicColor = false))

            assertEquals(MainUiState(isLoading = false, themeMode = ThemeMode.DARK, dynamicColor = false), awaitItem())
        }
    }

    @Test
    fun `is locked only while the app lock is on and nobody has unlocked`() = runTest {
        viewModel().uiState.test {
            awaitItem()
            preferences.emit(AppSettings(appLock = true))
            assertTrue(awaitItem().isLocked)

            appLock.unlock()

            assertFalse(awaitItem().isLocked)
        }
    }

    @Test
    fun `locks again after the chosen time away`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitItem()
            preferences.emit(AppSettings(appLock = true, appLockDelay = AppLockDelay.ONE_MINUTE))
            appLock.unlock()
            skipItems(1)
            assertFalse(expectMostRecentItem().isLocked)

            viewModel.onAppLeft()
            now += AppLockDelay.ONE_MINUTE.millis
            viewModel.onAppForegrounded()

            assertTrue(awaitItem().isLocked)
        }
    }

    @Test
    fun `turns the app lock off and says so when the screen lock is gone`() = runTest {
        deviceLock.isSet = false
        preferences.emit(AppSettings(appLock = true))
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitItem()

            viewModel.onAppForegrounded()

            val state = expectMostRecentItem()
            assertFalse(state.isAppLockOn)
            assertFalse(state.isLocked)
            assertTrue(state.isLockRemoved)
        }
    }

    @Test
    fun `purges leftover removals at start and rescans on foreground`() = runTest {
        viewModel().onAppForegrounded()

        assertEquals(listOf("purge null"), books.calls)
        assertEquals(listOf("rescan"), imports.calls)
    }
}
