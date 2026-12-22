package com.mowtiie.spinebound.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mowtiie.spinebound.core.STOP_TIMEOUT_MILLIS
import com.mowtiie.spinebound.data.preferences.AppPreferencesRepository
import com.mowtiie.spinebound.data.repository.BookRepository
import com.mowtiie.spinebound.data.repository.ImportRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class MainViewModel @Inject constructor(
    private val appPreferencesRepository: AppPreferencesRepository,
    bookRepository: BookRepository,
    private val importRepository: ImportRepository
) : ViewModel() {
    val uiState: StateFlow<MainUiState> = appPreferencesRepository.settings
        .map { MainUiState(false, it.themeMode, it.dynamicColor, it.contrastLevel, it.isRailExpanded) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), MainUiState())

    init {
        // Finishes removals whose Undo was cut short by the process ending.
        viewModelScope.launch { bookRepository.purgeRemoved() }
    }

    fun onAppForegrounded() = importRepository.rescan()

    fun onRailExpandedChanged(expanded: Boolean) {
        viewModelScope.launch { appPreferencesRepository.setRailExpanded(expanded) }
    }
}
