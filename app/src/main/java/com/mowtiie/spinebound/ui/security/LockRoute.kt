package com.mowtiie.spinebound.ui.security

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.mowtiie.spinebound.R

@Composable
fun LockRoute(viewModel: LockViewModel = hiltViewModel()) {
    val activity = LocalActivity.current
    val unlock = rememberDeviceUnlock(
        title = stringResource(R.string.lock_prompt_title),
        onSuccess = viewModel::onUnlocked,
        onClosed = viewModel::onPromptClosed
    )
    val prompt by rememberUpdatedState(unlock)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (viewModel.takePrompt()) prompt()
        }
    }
    val onUnlockClick = {
        viewModel.onPromptOpened()
        unlock()
    }
    LockScreen(onUnlockClick = onUnlockClick, onBack = { activity?.moveTaskToBack(true) })
}
