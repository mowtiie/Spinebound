package com.mowtiie.spinebound.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mowtiie.spinebound.data.preferences.AppPreferencesRepository
import com.mowtiie.spinebound.data.repository.BookRepository
import com.mowtiie.spinebound.data.repository.ImportRepository
import com.mowtiie.spinebound.data.security.AppLock
import com.mowtiie.spinebound.data.security.DeviceLock
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class MainViewModel @Inject constructor(
    private val appPreferencesRepository: AppPreferencesRepository,
    bookRepository: BookRepository,
    private val importRepository: ImportRepository,
    private val appLock: AppLock,
    private val deviceLock: DeviceLock
) : ViewModel() {
    private val isLockRemoved = MutableStateFlow(false)

    val uiState: StateFlow<MainUiState> =
        combine(appPreferencesRepository.settings, appLock.isLocked, isLockRemoved) { settings, isLocked, removed ->
            MainUiState(
                isLoading = false,
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColor,
                contrastLevel = settings.contrastLevel,
                isRailExpanded = settings.isRailExpanded,
                blockScreenshots = settings.blockScreenshots,
                isAppLockOn = settings.appLock,
                isLocked = settings.appLock && isLocked,
                appLockDelay = settings.appLockDelay,
                isLockRemoved = removed
            )
            // Kept up to date while the app is away, so that it never comes back showing what it showed unlocked.
        }.stateIn(viewModelScope, SharingStarted.Eagerly, MainUiState())

    init {
        // Finishes removals whose Undo was cut short by the process ending.
        viewModelScope.launch { bookRepository.purgeRemoved() }
    }

    fun onAppForegrounded() {
        appLock.onReturn()
        importRepository.rescan()
        // With no screen lock there is nothing to unlock with, and nobody is to be locked out of their library.
        viewModelScope.launch {
            if (deviceLock.isSet || !appPreferencesRepository.settings.first().appLock) return@launch
            appPreferencesRepository.setAppLock(false)
            isLockRemoved.value = true
        }
    }

    fun onLockNow() = appLock.lockNow()

    fun onAppLeft() = appLock.onLeave(uiState.value.appLockDelay.millis)

    fun onPickerOpened() = appLock.onPickerOpened()

    fun onAppResumed() = appLock.onPickerClosed()

    fun onLockRemovedShown() {
        isLockRemoved.value = false
    }

    fun onRailExpandedChanged(expanded: Boolean) {
        viewModelScope.launch { appPreferencesRepository.setRailExpanded(expanded) }
    }
}
