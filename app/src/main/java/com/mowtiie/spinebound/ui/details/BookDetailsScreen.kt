@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.mowtiie.spinebound.ui.details

import android.content.res.Configuration
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ButtonGroupMenuState
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import com.mowtiie.spinebound.ui.components.RatingStars
import com.mowtiie.spinebound.ui.components.SettingRow
import com.mowtiie.spinebound.ui.components.SettingsGroup
import com.mowtiie.spinebound.ui.components.Tooltip
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.components.formatPublishedDate
import com.mowtiie.spinebound.ui.components.sharedCover
import com.mowtiie.spinebound.ui.theme.LocalProgressTrack
import com.mowtiie.spinebound.ui.theme.SpineboundTheme
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

// Wider than this, the cover gets a column of its own. Goes by the screen's width, not the window's, since in a
// pane beside the library it is much narrower than the window.
private val TWO_COLUMN_WIDTH = 600.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookDetailsScreen(
    uiState: BookDetailsUiState,
    onBackClick: () -> Unit,
    onReadClick: () -> Unit,
    onFinishedToggle: () -> Unit,
    onFavoriteToggle: () -> Unit,
    onRatingSelected: (Int?) -> Unit,
    onBookmarksClick: () -> Unit,
    onEditClick: () -> Unit,
    onRemoveConfirm: () -> Unit,
    onLocateClick: () -> Unit,
    onLocateResultShown: () -> Unit,
    onCoverClick: () -> Unit,
    onCoverClose: () -> Unit,
    onCoverSaveClick: () -> Unit,
    onCoverSaveResultShown: () -> Unit,
    modifier: Modifier = Modifier,
    // The reader has just saved their edits, which the screen says once.
    isEditSaved: Boolean = false,
    onEditSavedShown: () -> Unit = {},
    isInPane: Boolean = false,
    // Opened over the book being read, whose bookmarks are already there.
    isOpenedFromReader: Boolean = false
) {
    val isAtLeastMedium = currentWindowAdaptiveInfoV2().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    val margin = if (isAtLeastMedium) 24.dp else 16.dp
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val snackbarHostState = remember { SnackbarHostState() }
    var isConfirmingRemoval by rememberSaveable { mutableStateOf(false) }
    LocateResultSnackbar(uiState.locateResult, snackbarHostState, onLocateResultShown)
    EditSavedSnackbar(isEditSaved, snackbarHostState, onEditSavedShown)

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                // The book's own title, large until the page is scrolled; the author is its subtitle.
                title = { AppBarTitle(uiState.book?.title ?: stringResource(R.string.details_title), maxLines = 2) },
                subtitle = uiState.book?.author?.let { author -> { Text(author) } },
                navigationIcon = {
                    TooltipIconButton(
                        icon = if (isInPane) R.drawable.ic_close else R.drawable.ic_arrow_back,
                        label = stringResource(if (isInPane) R.string.details_close else R.string.navigate_back),
                        onClick = onBackClick
                    )
                },
                actions = {
                    uiState.book?.let { book ->
                        FavoriteToggle(book.isFavorite, onFavoriteToggle)
                    }
                    TooltipIconButton(
                        icon = R.drawable.ic_edit,
                        label = stringResource(R.string.details_edit),
                        onClick = onEditClick,
                        enabled = uiState.book != null
                    )
                    TooltipIconButton(
                        icon = R.drawable.ic_delete,
                        label = stringResource(R.string.details_remove),
                        onClick = { isConfirmingRemoval = true },
                        enabled = uiState.book != null
                    )
                },
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        val book = uiState.book ?: return@Scaffold
        val actions: @Composable () -> Unit = {
            Actions(
                book,
                isOpenedFromReader,
                onReadClick,
                onFinishedToggle,
                onRatingSelected,
                onBookmarksClick,
                onLocateClick
            )
        }
        val about: @Composable () -> Unit = {
            book.description?.let { Description(it) }
            Details(book, uiState.location)
        }
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isTwoColumns = maxWidth >= TWO_COLUMN_WIDTH
            val scrolling = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
            if (isTwoColumns) {
                Row(
                    modifier = scrolling.padding(margin),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    CoverPanel(book, onCoverClick, Modifier.width(240.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Summary(book)
                        actions()
                        about()
                    }
                }
            } else {
                Column(
                    modifier = scrolling.padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Header(book, margin, onCoverClick)
                    Column(
                        modifier = Modifier.padding(horizontal = margin),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        actions()
                        about()
                    }
                }
            }
        }
    }

    val cover = uiState.book?.coverPath
    if (uiState.isCoverOpen && cover != null) {
        CoverViewer(
            title = uiState.book.title,
            coverPath = cover,
            sharpCover = uiState.fullCover,
            saveResult = uiState.coverSaveResult,
            onSaveClick = onCoverSaveClick,
            onSaveResultShown = onCoverSaveResultShown,
            onClose = onCoverClose
        )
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

// The cover beside what it is.
@Composable
private fun Header(book: Book, margin: Dp, onCoverClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = margin, vertical = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BookCover(book.title, book.coverPath, Modifier.width(120.dp).sharedCover(book.id).viewable(book, onCoverClick))
        Summary(book, Modifier.weight(1f))
    }
}

// The wide layout's left column.
@Composable
private fun CoverPanel(book: Book, onCoverClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.extraLarge)
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
        contentAlignment = Alignment.Center
    ) {
        BookCover(
            book.title,
            book.coverPath,
            Modifier.padding(24.dp).fillMaxWidth().sharedCover(book.id).viewable(book, onCoverClick)
        )
    }
}

// A cover there is a picture of opens full screen. Without one, the title on it is all there is to see.
@Composable
private fun Modifier.viewable(book: Book, onClick: () -> Unit): Modifier {
    if (book.coverPath == null) return this
    val label = stringResource(R.string.details_cover_view)
    return clip(MaterialTheme.shapes.small).clickable(onClickLabel = label, onClick = onClick)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Summary(book: Book, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // The title and the author are in the app bar.
        book.subtitle?.let {
            Text(it, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        // Wavy while the book is being read, flat when it has not been started or is done.
        if (book.progression > 0f && !book.isFinished) {
            LinearWavyProgressIndicator(
                progress = { book.progression },
                modifier = Modifier.fillMaxWidth(),
                trackColor = LocalProgressTrack.current
            )
        } else {
            LinearProgressIndicator(
                progress = { book.progression },
                modifier = Modifier.fillMaxWidth(),
                trackColor = LocalProgressTrack.current
            )
        }
    }
}

@Composable
private fun ColumnScope.ReadButton(book: Book, onReadClick: () -> Unit) {
    Button(
        onClick = onReadClick,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
    ) {
        val label = if (book.lastOpenedAt == null) R.string.details_start_reading else R.string.details_continue_reading
        Text(stringResource(label))
    }
}

@Composable
private fun Actions(
    book: Book,
    isOpenedFromReader: Boolean,
    onReadClick: () -> Unit,
    onFinishedToggle: () -> Unit,
    onRatingSelected: (Int?) -> Unit,
    onBookmarksClick: () -> Unit,
    onLocateClick: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // A missing file has to be located before it can be read.
        if (book.isMissing) MissingCard(onLocateClick) else ReadButton(book, onReadClick)
        SecondaryActions(book, !isOpenedFromReader, onFinishedToggle, onBookmarksClick)
        Rating(book.rating, onRatingSelected)
    }
}

@Composable
private fun MissingCard(onLocateClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.large
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(R.drawable.ic_warning), contentDescription = null)
            Text(stringResource(R.string.details_missing), Modifier.weight(1f))
            TextButton(
                onClick = onLocateClick,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            ) { Text(stringResource(R.string.details_locate)) }
        }
    }
}

@Composable
private fun Description(description: String) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    var overflows by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.details_about),
            modifier = Modifier.padding(bottom = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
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

// Grouped like the settings, so that each fact reads as one.
@Composable
private fun Details(book: Book, location: String) {
    val context = LocalContext.current
    val rows = listOfNotNull(
        book.publisher?.let { SettingRow.Entry(stringResource(R.string.details_publisher), it) },
        book.translator?.let { SettingRow.Entry(stringResource(R.string.details_translated_by), it) },
        book.editor?.let { SettingRow.Entry(stringResource(R.string.details_edited_by), it) },
        book.illustrator?.let { SettingRow.Entry(stringResource(R.string.details_illustrated_by), it) },
        book.publishedAt?.let {
            SettingRow.Entry(stringResource(R.string.details_published), formatPublishedDate(it))
        },
        book.isbn?.let { SettingRow.Entry(stringResource(R.string.details_isbn), it) },
        book.series?.let { series ->
            val number = book.seriesIndex?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }
            SettingRow.Entry(
                stringResource(R.string.details_series),
                if (number == null) series else stringResource(R.string.details_series_number, series, number)
            )
        },
        book.subjects.takeIf { it.isNotEmpty() }?.let {
            SettingRow.Entry(stringResource(R.string.details_tags), it.joinToString())
        },
        book.language?.let {
            val language = Locale.forLanguageTag(it).displayName.ifEmpty { it }
            SettingRow.Entry(stringResource(R.string.details_language), language)
        },
        SettingRow.Entry(
            stringResource(R.string.details_file_size),
            Formatter.formatShortFileSize(context, book.fileSize)
        ),
        SettingRow.Entry(
            stringResource(R.string.details_date_added),
            DateFormat.getDateInstance().format(Date(book.addedAt))
        ),
        SettingRow.Entry(stringResource(R.string.details_location), location)
    )
    SettingsGroup(stringResource(R.string.details_section), rows, Modifier.fillMaxWidth())
}

@Composable
private fun EditSavedSnackbar(isSaved: Boolean, hostState: SnackbarHostState, onShown: () -> Unit) {
    val resources = LocalResources.current
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(isSaved) {
        if (!isSaved) return@LaunchedEffect
        hostState.showSnackbar(resources.getString(R.string.details_edit_saved))
        currentOnShown()
    }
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
    subtitle = "A Study of Provincial Life",
    author = "George Eliot",
    isbn = "9780306406157",
    publishedAt = 1_556_755_200_000,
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
    isMissing = false,
    folderId = null
)

// A standard button group; a button that does not fit moves into its menu. Finished is a toggle: tonal while
// unread, in the primary color once finished.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SecondaryActions(
    book: Book,
    showsBookmarks: Boolean,
    onFinishedToggle: () -> Unit,
    onBookmarksClick: () -> Unit
) {
    val finishedLabel =
        stringResource(if (book.isFinished) R.string.details_finished else R.string.details_mark_finished)
    val bookmarksLabel = stringResource(R.string.details_bookmarks)
    ButtonGroup(overflowIndicator = { ButtonGroupDefaults.OverflowIndicator(it) }) {
        customItem(
            buttonGroupContent = {
                FilledTonalToggleButton(
                    checked = book.isFinished,
                    onCheckedChange = { onFinishedToggle() },
                    colors = FilledTonalToggleButtonDefaults.colors(
                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                        checkedContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    LabelWithIcon(
                        icon = if (book.isFinished) R.drawable.ic_check_circle_filled else R.drawable.ic_check_circle,
                        label = finishedLabel
                    )
                }
            },
            menuContent = { menu -> MenuItem(finishedLabel, menu, onFinishedToggle) }
        )
        // A missing file has to be located before its bookmarks can be gone to.
        if (showsBookmarks && !book.isMissing) {
            customItem(
                buttonGroupContent = {
                    FilledTonalButton(onClick = onBookmarksClick, shapes = ButtonDefaults.shapes()) {
                        LabelWithIcon(R.drawable.ic_bookmark, bookmarksLabel)
                    }
                },
                menuContent = { menu -> MenuItem(bookmarksLabel, menu, onBookmarksClick) }
            )
        }
    }
}

// A filled button in the app bar: primary once the book is a favorite.
@Composable
private fun FavoriteToggle(isFavorite: Boolean, onToggle: () -> Unit) {
    val label = stringResource(if (isFavorite) R.string.details_favorite else R.string.details_add_favorite)
    Tooltip(label) {
        FilledIconToggleButton(
            checked = isFavorite,
            onCheckedChange = { onToggle() },
            colors = IconButtonDefaults.filledIconToggleButtonColors(
                checkedContainerColor = MaterialTheme.colorScheme.primary,
                checkedContentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Icon(
                painter = painterResource(if (isFavorite) R.drawable.ic_favorite_filled else R.drawable.ic_favorite),
                contentDescription = label
            )
        }
    }
}

// The stars are tapped to rate; the star of the current rating is tapped to take it away.
@Composable
private fun Rating(rating: Int?, onRatingSelected: (Int?) -> Unit) {
    RatingStars(rating, onRatingSelected)
}

@Composable
private fun LabelWithIcon(icon: Int, label: String) {
    Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
    Text(label)
}

@Composable
private fun MenuItem(label: String, menu: ButtonGroupMenuState, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        onClick = {
            menu.dismiss()
            onClick()
        }
    )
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
            onFavoriteToggle = {},
            onRatingSelected = {},
            onBookmarksClick = {},
            onEditClick = {},
            onRemoveConfirm = {},
            onLocateClick = {},
            onLocateResultShown = {},
            onCoverClick = {},
            onCoverClose = {},
            onCoverSaveClick = {},
            onCoverSaveResultShown = {}
        )
    }
}

@Preview(name = "Missing")
@Composable
private fun BookDetailsMissingPreview() {
    SpineboundTheme(dynamicColor = false) {
        PreviewDetails(PREVIEW_BOOK.copy(isMissing = true))
    }
}

@Preview(name = "From the reader")
@Composable
private fun BookDetailsFromReaderPreview() {
    SpineboundTheme(dynamicColor = false) {
        PreviewDetails(PREVIEW_BOOK.copy(lastOpenedAt = 1), isOpenedFromReader = true)
    }
}

@Composable
private fun PreviewDetails(book: Book, isOpenedFromReader: Boolean = false) {
    BookDetailsScreen(
        uiState = BookDetailsUiState(isLoading = false, book = book, location = "Books/middlemarch.epub"),
        onBackClick = {},
        onReadClick = {},
        onFinishedToggle = {},
        onFavoriteToggle = {},
        onRatingSelected = {},
        onBookmarksClick = {},
        onEditClick = {},
        onRemoveConfirm = {},
        onLocateClick = {},
        onLocateResultShown = {},
        onCoverClick = {},
        onCoverClose = {},
        onCoverSaveClick = {},
        onCoverSaveResultShown = {},
        isOpenedFromReader = isOpenedFromReader
    )
}
