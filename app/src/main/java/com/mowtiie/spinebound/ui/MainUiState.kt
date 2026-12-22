package com.mowtiie.spinebound.ui

import com.mowtiie.spinebound.domain.model.ContrastLevel
import com.mowtiie.spinebound.domain.model.ThemeMode

data class MainUiState(
    val isLoading: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val contrastLevel: ContrastLevel = ContrastLevel.STANDARD,
    val isRailExpanded: Boolean = false
)
