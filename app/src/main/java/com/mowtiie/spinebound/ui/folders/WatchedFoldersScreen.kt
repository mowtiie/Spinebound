package com.mowtiie.spinebound.ui.folders

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.ImportSummary
import com.mowtiie.spinebound.domain.model.WatchedFolder
import com.mowtiie.spinebound.ui.components.AppBarTitle
import com.mowtiie.spinebound.ui.components.EmptyState
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.components.capWidth
import com.mowtiie.spinebound.ui.components.message
import com.mowtiie.spinebound.ui.components.screenMargin
import com.mowtiie.spinebound.ui.theme.LocalProgressTrack
import com.mowtiie.spinebound.ui.theme.SpineboundTheme
import java.text.DateFormat
import java.util.Date

private const val NO_FOLDER = -1L

// Keeps the last row clear of the floating button.
private val BOTTOM_CLEARANCE = 88.dp
private val ROW_MAX_WIDTH = 840.dp

@Composable
fun WatchedFoldersScreen(
    uiState: WatchedFoldersUiState,
    onBackClick: () -> Unit,
    onAddClick: () -> Unit,
    onRemoveConfirm: (Long, Boolean) -> Unit,
    onSummaryShown: () -> Unit,
    modifier: Modifier = Modifier
) {
    val margin = screenMargin()
    val snackbarHostState = remember { SnackbarHostState() }
    var removingId by rememberSaveable { mutableLongStateOf(NO_FOLDER) }
    SummarySnackbar(uiState.summary, snackbarHostState, onSummaryShown)

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { AppBarTitle(stringResource(R.string.watched_folders_title)) },
                navigationIcon = {
                    TooltipIconButton(
                        R.drawable.ic_arrow_back,
                        stringResource(R.string.navigate_back),
                        onClick = onBackClick
                    )
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddClick,
                // The button hides its text from screen readers, so the icon carries the name.
                icon = {
                    Icon(
                        painterResource(R.drawable.ic_add),
                        contentDescription = stringResource(R.string.watched_folders_add)
                    )
                },
                text = { Text(stringResource(R.string.watched_folders_add)) }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        if (uiState.isLoading) return@Scaffold
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            uiState.progress?.let { progress ->
                if (progress.isLooking) {
                    LinearProgressIndicator(Modifier.fillMaxWidth(), trackColor = LocalProgressTrack.current)
                } else {
                    LinearProgressIndicator(
                        progress = { progress.done.toFloat() / progress.total },
                        modifier = Modifier.fillMaxWidth(),
                        trackColor = LocalProgressTrack.current
                    )
                }
                Text(
                    text = if (progress.isLooking) {
                        stringResource(R.string.library_looking)
                    } else {
                        stringResource(R.string.library_importing_count, progress.current, progress.total)
                    },
                    modifier = Modifier.padding(horizontal = margin, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium
                )
            }
            if (uiState.folders.isEmpty()) {
                EmptyState(
                    illustration = R.drawable.ic_folder,
                    title = R.string.watched_folders_empty_title,
                    horizontalMargin = margin,
                    body = R.string.watched_folders_empty_body
                )
            } else {
                Folders(uiState.folders, PaddingValues(margin, 8.dp, margin, BOTTOM_CLEARANCE)) { removingId = it }
            }
        }
    }

    // Looked up by id, so the dialog goes if the folder does.
    uiState.folders.firstOrNull { it.id == removingId }?.let { folder ->
        RemoveDialog(
            name = folder.displayName,
            onConfirm = { removeBooks ->
                removingId = NO_FOLDER
                onRemoveConfirm(folder.id, removeBooks)
            },
            onDismiss = { removingId = NO_FOLDER }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Folders(folders: List<WatchedFolder>, padding: PaddingValues, onRemoveClick: (Long) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = padding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        itemsIndexed(folders, key = { _, folder -> folder.id }) { index, folder ->
            val scanned = folder.lastScannedAt?.let {
                stringResource(
                    R.string.watched_folders_checked,
                    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it))
                )
            } ?: stringResource(R.string.watched_folders_not_checked)
            ListItem(
                modifier = Modifier.capWidth(ROW_MAX_WIDTH),
                shapes = ListItemDefaults.segmentedShapes(index, folders.size),
                colors = ListItemDefaults.segmentedColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                supportingContent = {
                    Column {
                        Text(folder.path)
                        Text(scanned, style = MaterialTheme.typography.bodySmall)
                    }
                },
                trailingContent = {
                    TooltipIconButton(
                        R.drawable.ic_delete,
                        stringResource(
                            R.string.watched_folders_remove,
                            folder.displayName
                        ),
                        onClick = {
                            onRemoveClick(folder.id)
                        }
                    )
                }
            ) { Text(folder.displayName) }
        }
    }
}

@Composable
private fun RemoveDialog(name: String, onConfirm: (removeBooks: Boolean) -> Unit, onDismiss: () -> Unit) {
    var removeBooks by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.watched_folders_stop_title, name)) },
        text = {
            Column(
                Modifier
                    .selectableGroup()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(stringResource(R.string.watched_folders_stop_body), Modifier.padding(bottom = 8.dp))
                listOf(false to R.string.watched_folders_keep, true to R.string.watched_folders_remove_books)
                    .forEach { (removes, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .selectable(selected = removeBooks == removes, role = Role.RadioButton) {
                                    removeBooks = removes
                                },
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = removeBooks == removes, onClick = null)
                            Box { Text(stringResource(label)) }
                        }
                    }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(removeBooks) }) {
                Text(stringResource(R.string.watched_folders_stop))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun SummarySnackbar(summary: ImportSummary?, hostState: SnackbarHostState, onShown: () -> Unit) {
    val resources = LocalResources.current
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(summary) {
        if (summary == null) return@LaunchedEffect
        hostState.showSnackbar(summary.message(resources), duration = SnackbarDuration.Long)
        currentOnShown()
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Wide", widthDp = 900, heightDp = 600)
@Composable
private fun WatchedFoldersScreenPreview() {
    SpineboundTheme(dynamicColor = false) {
        WatchedFoldersScreen(
            uiState = WatchedFoldersUiState(
                isLoading = false,
                folders = listOf(WatchedFolder(1, "content://tree/books", "Books", 1_700_000_000_000, "Books"))
            ),
            onBackClick = {},
            onAddClick = {},
            onRemoveConfirm = { _, _ -> },
            onSummaryShown = {}
        )
    }
}

@Preview(name = "Empty")
@Composable
private fun WatchedFoldersEmptyPreview() {
    SpineboundTheme(dynamicColor = false) {
        WatchedFoldersScreen(
            uiState = WatchedFoldersUiState(isLoading = false),
            onBackClick = {},
            onAddClick = {},
            onRemoveConfirm = { _, _ -> },
            onSummaryShown = {}
        )
    }
}
