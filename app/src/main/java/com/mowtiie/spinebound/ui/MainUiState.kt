package com.mowtiie.spinebound.ui

import com.mowtiie.spinebound.domain.model.AppLockDelay
import com.mowtiie.spinebound.domain.model.ContrastLevel
import com.mowtiie.spinebound.domain.model.ThemeMode

data class MainUiState(
    val isLoading: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val contrastLevel: ContrastLevel = ContrastLevel.STANDARD,
    val isRailExpanded: Boolean = false,
    val blockScreenshots: Boolean = false,
    val isAppLockOn: Boolean = false,
    // The app lock screen is up.
    val isLocked: Boolean = false,
    val appLockDelay: AppLockDelay = AppLockDelay.IMMEDIATELY,
    // The device's screen lock was removed, so the app lock was turned off; said until dismissed.
    val isLockRemoved: Boolean = false
)
