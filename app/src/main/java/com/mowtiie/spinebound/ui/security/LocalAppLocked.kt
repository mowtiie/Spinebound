package com.mowtiie.spinebound.ui.security

import androidx.compose.runtime.compositionLocalOf

// For a dialog that can open by itself, which would otherwise open over the lock screen.
val LocalAppLocked = compositionLocalOf { false }
