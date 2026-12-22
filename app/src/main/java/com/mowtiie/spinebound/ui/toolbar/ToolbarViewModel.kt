package com.mowtiie.spinebound.ui.toolbar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mowtiie.spinebound.data.preferences.AppPreferencesRepository
import com.mowtiie.spinebound.domain.model.DEFAULT_TOOLBAR
import com.mowtiie.spinebound.domain.model.TOOLBAR_PINS
import com.mowtiie.spinebound.domain.model.ToolbarItem
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

@HiltViewModel
class ToolbarViewModel @Inject constructor(private val appPreferencesRepository: AppPreferencesRepository) :
    ViewModel() {
    val uiState: StateFlow<ToolbarUiState> = appPreferencesRepository.settings
        .map { ToolbarUiState(isLoading = false, pinned = it.toolbarItems) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ToolbarUiState())

    fun onPin(item: ToolbarItem) = update {
        if (item in it || it.size >= TOOLBAR_PINS.last) it else it + item
    }

    fun onUnpin(item: ToolbarItem) = update {
        if (it.size <= TOOLBAR_PINS.first) it else it - item
    }

    // To a place among the pinned ones, counted from the start.
    fun onMove(item: ToolbarItem, to: Int) = update {
        if (item !in it) it else (it - item).toMutableList().apply { add(to.coerceIn(0, size), item) }
    }

    fun onReset() = update { DEFAULT_TOOLBAR }

    private fun update(change: (List<ToolbarItem>) -> List<ToolbarItem>) {
        viewModelScope.launch { appPreferencesRepository.updateToolbarItems(change) }
    }
}
