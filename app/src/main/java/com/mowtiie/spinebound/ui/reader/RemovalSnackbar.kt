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
import com.mowtiie.spinebound.domain.model.Bookmark

// Offers to undo a removal. There is one on the page and one in the list, because a sheet covers the page.
@Composable
internal fun RemovalSnackbar(removed: List<Bookmark>, actions: ReaderActions, modifier: Modifier = Modifier) {
    val hostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val currentActions by rememberUpdatedState(actions)
    LaunchedEffect(removed) {
        if (removed.isEmpty()) return@LaunchedEffect
        val result = hostState.showSnackbar(
            message = resources.getQuantityString(R.plurals.reader_bookmarks_removed, removed.size, removed.size),
            actionLabel = resources.getString(R.string.library_undo),
            duration = SnackbarDuration.Long
        )
        if (result == SnackbarResult.ActionPerformed) {
            currentActions.onRemovalUndo()
        } else {
            currentActions.onRemovalNoticeDismiss()
        }
    }
    SnackbarHost(hostState, modifier)
}
