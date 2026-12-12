package com.mowtiie.spinebound.ui.reader

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import com.mowtiie.spinebound.R

// Says a passage was marked or unmarked, and offers to take it back.
@Composable
internal fun HighlightNoticeSnackbar(notice: HighlightNotice?, actions: ReaderActions, modifier: Modifier = Modifier) {
    val hostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val currentActions by rememberUpdatedState(actions)
    LaunchedEffect(notice) {
        if (notice == null) return@LaunchedEffect
        val message = when (notice) {
            is HighlightNotice.Added -> R.string.reader_highlight_added
            is HighlightNotice.Removed -> R.string.reader_highlight_removed
        }
        val result = hostState.showSnackbar(
            message = resources.getString(message),
            actionLabel = resources.getString(R.string.library_undo),
            duration = SnackbarDuration.Long
        )
        if (result == SnackbarResult.ActionPerformed) {
            currentActions.onHighlightNoticeUndo()
        } else {
            currentActions.onHighlightNoticeDismiss()
        }
    }
    SnackbarHost(hostState, modifier)
}
