package com.mowtiie.spinebound.ui.security

import androidx.lifecycle.ViewModel
import com.mowtiie.spinebound.data.security.AppLock
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

// The lock screen has nothing to show that changes, so there is no UiState.
@HiltViewModel
class LockViewModel @Inject constructor(private val appLock: AppLock) : ViewModel() {
    fun takePrompt() = appLock.takePrompt()

    fun onPromptOpened() = appLock.onPromptOpened()

    fun onUnlocked() = appLock.unlock()

    fun onPromptClosed(bySystem: Boolean) = appLock.onPromptClosed(bySystem)
}
