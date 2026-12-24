package com.mowtiie.spinebound.ui.controls

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mowtiie.spinebound.data.preferences.AppPreferencesRepository
import com.mowtiie.spinebound.data.preferences.ReaderPreferencesRepository
import com.mowtiie.spinebound.domain.model.ReaderAction
import com.mowtiie.spinebound.domain.model.TapZonePreset
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

@HiltViewModel
class ReaderControlsViewModel @Inject constructor(
    private val appPreferencesRepository: AppPreferencesRepository,
    private val readerPreferencesRepository: ReaderPreferencesRepository
) : ViewModel() {
    val uiState: StateFlow<ReaderControlsUiState> =
        combine(appPreferencesRepository.settings, readerPreferencesRepository.settings) { app, reader ->
            ReaderControlsUiState(
                isLoading = false,
                app = app,
                isBrightnessSwipeOn = reader.brightnessSwipe,
                reader = reader
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ReaderControlsUiState())

    fun onTapZoneSelected(index: Int, action: ReaderAction) = app { setTapZone(index, action) }

    fun onPresetSelected(preset: TapZonePreset) = app { setTapZones(preset.zones) }

    fun onSwipeActionSelected(up: Boolean, action: ReaderAction) = app { setSwipeAction(up, action) }

    fun onVolumeActionSelected(down: Boolean, action: ReaderAction) = app { setVolumeAction(down, action) }

    fun onStatusHoldSelected(index: Int, action: ReaderAction) = app { setStatusHoldAction(index, action) }

    fun onAutoScrollSpeedSelected(speed: Int) = app { setAutoScrollSpeed(speed) }

    fun onBrightnessSwipeChanged(enabled: Boolean) {
        viewModelScope.launch { readerPreferencesRepository.setBrightnessSwipe(enabled) }
    }

    private fun app(change: suspend AppPreferencesRepository.() -> Unit) {
        viewModelScope.launch { appPreferencesRepository.change() }
    }
}
