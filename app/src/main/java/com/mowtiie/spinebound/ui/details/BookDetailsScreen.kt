package com.mowtiie.spinebound.ui.details

import android.content.res.Configuration
import android.text.format.Formatter
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.data.repository.RelocateResult
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.ui.components.AppBarTitle
import com.mowtiie.spinebound.ui.components.BookCover
import com.mowtiie.spinebound.ui.components.sharedCover
import com.mowtiie.spinebound.ui.theme.LocalProgressTrack
import com.mowtiie.spinebound.ui.theme.SpineboundTheme
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun BookDetailsScreen(
    uiState: BookDetailsUiState,
    onBackClick: () -> Unit,
    onReadClick: () -> Unit,
    onFinishedToggle: () -> Unit,
    onBookmarksClick: () -> Unit,
    onRemoveConfirm: () -> Unit,
    onLocateClick: () -> Unit,
    onLocateResultShown: () -> Unit,
    modifier: Modifier = Modifier,
    isInPane: Boolean = false
) {
    val isAtLeastMedium = currentWindowAdaptiveInfoV2().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    val horizontalMargin = if (isAtLeastMedium) 24.dp else 16.dp
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val snackbarHostState = remember { SnackbarHostState() }
    var isConfirmingRemoval by rememberSaveable { mutableStateOf(false) }
    LocateResultSnackbar(uiState.locateResult, snackbarHostState, onLocateResultShown)

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { AppBarTitle(stringResource(R.string.details_title)) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            painter = painterResource(if (isInPane) R.drawable.ic_close else R.drawable.ic_arrow_back),
                            contentDescription = stringResource(
                                if (isInPane) R.string.details_close else R.string.navigate_back
                            )
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { isConfirmingRemoval = true }, enabled = uiState.book != null) {
                        Icon(
                            painterResource(R.drawable.ic_delete),
                            contentDescription = stringResource(R.string.details_remove)
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        val book = uiState.book ?: return@Scaffold
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Header(book, horizontalMargin)
            if (book.isMissing) MissingRow(onLocateClick, horizontalMargin)
            // A missing file has to be located before it can be read.
            if (!book.isMissing) {
                Button(
                    onClick = onReadClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalMargin)
                        .heightIn(min = 56.dp)
                ) {
                    Text(
                        stringResource(
                            if (book.lastOpenedAt ==
                                null
                            ) {
                                R.string.details_start_reading
                            } else {
                                R.string.details_continue_reading
                            }
                        )
                    )
                }
            }
            SecondaryActions(book, onFinishedToggle, onBookmarksClick)
            book.description?.let { Description(it, horizontalMargin) }
            Details(book, uiState.location)
        }
    }

    if (isConfirmingRemoval) {
        AlertDialog(
            onDismissRequest = { isConfirmingRemoval = false },
            title = { Text(stringResource(R.string.details_remove_confirm_title)) },
            text = { Text(stringResource(R.string.details_remove_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        isConfirmingRemoval = false
                        onRemoveConfirm()
                    }
                ) { Text(stringResource(R.string.details_remove_confirm_action)) }
            },
            dismissButton = {
                TextButton(onClick = { isConfirmingRemoval = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun Header(book: Book, horizontalMargin: Dp) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalMargin),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BookCover(book.title, book.coverPath, Modifier.width(160.dp).sharedCover(book.id))
        Text(
            text = book.title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )
        book.author?.let {
            Text(it, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        }
        val percent = (book.progression * 100).roundToInt()
        val chapter = book.locator?.title
        Text(
            text = if (chapter == null) {
                stringResource(R.string.details_progress, percent)
            } else {
                stringResource(R.string.details_progress_chapter, percent, chapter)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LinearProgressIndicator(progress = {
            book.progression
        }, modifier = Modifier.width(160.dp), trackColor = LocalProgressTrack.current)
    }
}

@Composable
private fun MissingRow(onLocateClick: () -> Unit, horizontalMargin: Dp) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalMargin),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(painterResource(R.drawable.ic_warning), contentDescription = null, tint = MaterialTheme.colorScheme.error)
        Text(stringResource(R.string.details_missing), color = MaterialTheme.colorScheme.error)
        TextButton(onClick = onLocateClick) { Text(stringResource(R.string.details_locate)) }
    }
}

@Composable
private fun Description(description: String, horizontalMargin: Dp) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    var overflows by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalMargin)
    ) {
        Text(
            text = description,
            maxLines = if (isExpanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!isExpanded) overflows = it.hasVisualOverflow }
        )
        if (overflows || isExpanded) {
            TextButton(onClick = { isExpanded = !isExpanded }) {
                Text(stringResource(if (isExpanded) R.string.details_less else R.string.details_more))
            }
        }
    }
}

@Composable
private fun Details(book: Book, location: String) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth()) {
        book.publisher?.let { DetailRow(R.string.details_publisher, it) }
        book.language?.let {
            DetailRow(R.string.details_language, Locale.forLanguageTag(it).displayName.ifEmpty { it })
        }
        DetailRow(R.string.details_file_size, Formatter.formatShortFileSize(context, book.fileSize))
        DetailRow(R.string.details_date_added, DateFormat.getDateInstance().format(Date(book.addedAt)))
        DetailRow(R.string.details_location, location)
    }
}

@Composable
private fun DetailRow(@StringRes label: Int, value: String) {
    ListItem(overlineContent = { Text(stringResource(label)) }) { Text(value) }
}

@Composable
private fun LocateResultSnackbar(result: RelocateResult?, hostState: SnackbarHostState, onShown: () -> Unit) {
    val resources = LocalResources.current
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(result) {
        if (result == null) return@LaunchedEffect
        val message = when (result) {
            RelocateResult.RELOCATED -> R.string.details_locate_done
            RelocateResult.ALREADY_IN_LIBRARY -> R.string.details_locate_duplicate
            RelocateResult.LIMIT_REACHED -> R.string.library_summary_limit
            RelocateResult.FAILED -> R.string.details_locate_failed
        }
        hostState.showSnackbar(resources.getString(message))
        currentOnShown()
    }
}

private val PREVIEW_BOOK = Book(
    id = 1,
    uri = "content://books/1",
    title = "Middlemarch",
    author = "George Eliot",
    description = "A study of provincial life. ".repeat(20),
    publisher = "Blackwood",
    language = "en",
    coverPath = null,
    fileSize = 1_200_000,
    addedAt = 0,
    lastOpenedAt = null,
    progression = 0.42f,
    locator = null,
    isFinished = false,
    isMissing = true,
    folderId = null
)

// A standard button group; a button that does not fit moves into its menu.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SecondaryActions(book: Book, onFinishedToggle: () -> Unit, onBookmarksClick: () -> Unit) {
    val finishedLabel = stringResource(
        if (book.isFinished) R.string.details_mark_unfinished else R.string.details_mark_finished
    )
    val bookmarksLabel = stringResource(R.string.details_bookmarks)
    // A missing file has to be located before its bookmarks can be gone to.
    val actions = listOfNotNull(
        finishedLabel to onFinishedToggle,
        (bookmarksLabel to onBookmarksClick).takeUnless { book.isMissing }
    )
    ButtonGroup(overflowIndicator = { ButtonGroupDefaults.OverflowIndicator(it) }) {
        actions.forEach { (label, onClick) ->
            customItem(
                buttonGroupContent = { FilledTonalButton(onClick = onClick) { Text(label) } },
                menuContent = { menu ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            menu.dismiss()
                            onClick()
                        }
                    )
                }
            )
        }
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Wide", widthDp = 900, heightDp = 600)
@Composable
private fun BookDetailsScreenPreview() {
    SpineboundTheme(dynamicColor = false) {
        BookDetailsScreen(
            uiState = BookDetailsUiState(isLoading = false, book = PREVIEW_BOOK, location = "Books/middlemarch.epub"),
            onBackClick = {},
            onReadClick = {},
            onFinishedToggle = {},
            onBookmarksClick = {},
            onRemoveConfirm = {},
            onLocateClick = {},
            onLocateResultShown = {}
        )
    }
}
