package com.mowtiie.spinebound.ui.edit

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.BookFields
import com.mowtiie.spinebound.domain.model.CoverChange
import com.mowtiie.spinebound.ui.components.AppBarTitle
import com.mowtiie.spinebound.ui.components.BookCover
import com.mowtiie.spinebound.ui.components.BookCoverPicture
import com.mowtiie.spinebound.ui.components.SectionTitle
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.components.sharedCover
import com.mowtiie.spinebound.ui.theme.SpineboundTheme

// Wider than this, the cover has a column of its own, as on the details screen.
private val TWO_COLUMN_WIDTH = 600.dp
private val COVER_COLUMN_WIDTH = 240.dp
private val COMPACT_COVER_WIDTH = 160.dp
private val NUMBER_FIELD_WIDTH = 144.dp

// Tags can be many, so the field shows more than a line of them.
private const val TAGS_MIN_LINES = 2

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditBookScreen(
    uiState: EditBookUiState,
    onFormChange: (EditForm) -> Unit,
    onCloseClick: () -> Unit,
    onSaveClick: () -> Unit,
    onChooseCoverClick: () -> Unit,
    onFindCoverClick: () -> Unit,
    onRestoreCoverClick: () -> Unit,
    onRestoreAllClick: () -> Unit,
    onDiscardConfirm: () -> Unit,
    onDiscardDismiss: () -> Unit,
    onSaveFailureShown: () -> Unit,
    onFindFailureShown: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAtLeastMedium = currentWindowAdaptiveInfoV2().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    val margin = if (isAtLeastMedium) 24.dp else 16.dp
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val snackbarHostState = remember { SnackbarHostState() }
    SaveFailureSnackbar(uiState.saveFailure, snackbarHostState, onSaveFailureShown)
    FindFailureSnackbar(uiState.findFailure, snackbarHostState, onFindFailureShown)

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { AppBarTitle(stringResource(R.string.edit_title)) },
                navigationIcon = {
                    TooltipIconButton(
                        icon = R.drawable.ic_close,
                        label = stringResource(R.string.edit_close),
                        onClick = onCloseClick
                    )
                },
                actions = {
                    TextButton(onClick = onSaveClick, enabled = uiState.canSave) {
                        Text(stringResource(R.string.edit_save))
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        val book = uiState.book ?: return@Scaffold
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val scrolling = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
            if (maxWidth >= TWO_COLUMN_WIDTH) {
                Row(
                    modifier = scrolling.padding(margin),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    CoverPanel(
                        book,
                        uiState,
                        onChooseCoverClick,
                        onFindCoverClick,
                        onRestoreCoverClick,
                        Modifier.width(COVER_COLUMN_WIDTH)
                    )
                    FormFields(uiState, onFormChange, onRestoreAllClick, Modifier.weight(1f))
                }
            } else {
                Column(
                    modifier = scrolling.padding(horizontal = margin, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    CoverEditor(
                        book,
                        uiState,
                        onChooseCoverClick,
                        onFindCoverClick,
                        onRestoreCoverClick,
                        Modifier.align(Alignment.CenterHorizontally),
                        coverWidth = COMPACT_COVER_WIDTH
                    )
                    FormFields(uiState, onFormChange, onRestoreAllClick)
                }
            }
        }
    }

    if (uiState.isConfirmingDiscard) {
        AlertDialog(
            onDismissRequest = onDiscardDismiss,
            title = { Text(stringResource(R.string.edit_discard_title)) },
            text = { Text(stringResource(R.string.edit_discard_message)) },
            confirmButton = {
                TextButton(onClick = onDiscardConfirm) { Text(stringResource(R.string.edit_discard_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = onDiscardDismiss) { Text(stringResource(R.string.edit_discard_keep)) }
            }
        )
    }
}

@Composable
private fun FindFailureSnackbar(failure: FindFailure?, hostState: SnackbarHostState, onShown: () -> Unit) {
    val resources = LocalResources.current
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(failure) {
        if (failure == null) return@LaunchedEffect
        val message = when (failure) {
            FindFailure.NOT_FOUND -> R.string.edit_find_not_found
            FindFailure.UNREACHABLE -> R.string.edit_find_failed
        }
        hostState.showSnackbar(resources.getString(message))
        currentOnShown()
    }
}

@Composable
private fun SaveFailureSnackbar(failure: SaveFailure?, hostState: SnackbarHostState, onShown: () -> Unit) {
    val resources = LocalResources.current
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(failure) {
        if (failure == null) return@LaunchedEffect
        val message = when (failure) {
            SaveFailure.COVER -> R.string.edit_save_failed_cover
            SaveFailure.OTHER -> R.string.edit_save_failed
        }
        hostState.showSnackbar(resources.getString(message))
        currentOnShown()
    }
}

// The wide layout's left column.
@Composable
private fun CoverPanel(
    book: Book,
    uiState: EditBookUiState,
    onChooseCoverClick: () -> Unit,
    onFindCoverClick: () -> Unit,
    onRestoreCoverClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.extraLarge)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        CoverEditor(book, uiState, onChooseCoverClick, onFindCoverClick, onRestoreCoverClick, coverWidth = null)
    }
}

// The cover with what can be done to it. Changing it goes straight to the picker, and the other two actions show
// only while they apply.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CoverEditor(
    book: Book,
    uiState: EditBookUiState,
    onChooseCoverClick: () -> Unit,
    onFindCoverClick: () -> Unit,
    onRestoreCoverClick: () -> Unit,
    modifier: Modifier = Modifier,
    coverWidth: Dp?
) {
    val coverModifier = Modifier
        .then(if (coverWidth != null) Modifier.width(coverWidth) else Modifier.fillMaxWidth())
        .sharedCover(book.id)
        .clip(MaterialTheme.shapes.small)
        .clickable(onClickLabel = stringResource(R.string.edit_change_cover), onClick = onChooseCoverClick)
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // The title on a cover without a picture follows what is typed.
        Box(contentAlignment = Alignment.Center) {
            val picked = uiState.pickedCover
            if (picked != null) {
                BookCoverPicture(uiState.form.title, picked, coverModifier)
            } else {
                BookCover(uiState.form.title, uiState.coverPath, coverModifier)
            }
            if (uiState.isFindingCover) {
                val description = stringResource(R.string.edit_cover_finding)
                LoadingIndicator(Modifier.semantics { contentDescription = description })
            }
        }
        FilledTonalButton(onClick = onChooseCoverClick, modifier = Modifier.padding(top = 8.dp)) {
            Icon(
                painterResource(R.drawable.ic_add_photo_alternate),
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.IconSize)
            )
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.edit_change_cover))
        }
        if (uiState.canFindCover) {
            TextButton(onClick = onFindCoverClick) { Text(stringResource(R.string.edit_cover_find)) }
        }
        if (uiState.isCoverEdited) {
            TextButton(onClick = onRestoreCoverClick) { Text(stringResource(R.string.edit_cover_restore)) }
        }
    }
}

@Composable
private fun FormFields(
    uiState: EditBookUiState,
    onFormChange: (EditForm) -> Unit,
    onRestoreAllClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val form = uiState.form
    val original = uiState.original
    // Compared as they would be saved, so that a space does not count as a change.
    val shown = form.normalized()
    val base = original.normalized()
    val namesHint = stringResource(R.string.edit_hint_names)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EditField(
            label = stringResource(R.string.edit_field_title),
            value = form.title,
            onValueChange = { onFormChange(form.copy(title = it)) },
            isEdited = shown.title != base.title,
            onRestore = { onFormChange(form.copy(title = original.title)) },
            error = if (form.hasTitleError) stringResource(R.string.edit_error_title) else null
        )
        EditField(
            label = stringResource(R.string.edit_field_subtitle),
            value = form.subtitle,
            onValueChange = { onFormChange(form.copy(subtitle = it)) },
            isEdited = shown.subtitle != base.subtitle,
            onRestore = { onFormChange(form.copy(subtitle = original.subtitle)) }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            EditField(
                label = stringResource(R.string.edit_field_series),
                value = form.series,
                onValueChange = { onFormChange(form.copy(series = it)) },
                isEdited = shown.series != base.series,
                onRestore = { onFormChange(form.copy(series = original.series)) },
                modifier = Modifier.weight(1f),
                capitalization = KeyboardCapitalization.Words
            )
            EditField(
                label = stringResource(R.string.edit_field_series_number),
                value = form.seriesNumber,
                onValueChange = { onFormChange(form.copy(seriesNumber = it)) },
                isEdited = shown.seriesNumber != base.seriesNumber,
                onRestore = { onFormChange(form.copy(seriesNumber = original.seriesNumber)) },
                modifier = Modifier.width(NUMBER_FIELD_WIDTH),
                hint = stringResource(R.string.edit_hint_number),
                error = if (form.hasNumberError) stringResource(R.string.edit_error_number) else null,
                keyboardType = KeyboardType.Decimal
            )
        }

        Heading(R.string.edit_section_people)
        EditField(
            label = stringResource(R.string.edit_field_authors),
            value = form.authors,
            onValueChange = { onFormChange(form.copy(authors = it)) },
            isEdited = shown.authors != base.authors,
            onRestore = { onFormChange(form.copy(authors = original.authors)) },
            hint = namesHint,
            capitalization = KeyboardCapitalization.Words
        )
        EditField(
            label = stringResource(R.string.edit_field_translators),
            value = form.translators,
            onValueChange = { onFormChange(form.copy(translators = it)) },
            isEdited = shown.translators != base.translators,
            onRestore = { onFormChange(form.copy(translators = original.translators)) },
            hint = namesHint,
            capitalization = KeyboardCapitalization.Words
        )
        EditField(
            label = stringResource(R.string.edit_field_editors),
            value = form.editors,
            onValueChange = { onFormChange(form.copy(editors = it)) },
            isEdited = shown.editors != base.editors,
            onRestore = { onFormChange(form.copy(editors = original.editors)) },
            hint = namesHint,
            capitalization = KeyboardCapitalization.Words
        )
        EditField(
            label = stringResource(R.string.edit_field_illustrators),
            value = form.illustrators,
            onValueChange = { onFormChange(form.copy(illustrators = it)) },
            isEdited = shown.illustrators != base.illustrators,
            onRestore = { onFormChange(form.copy(illustrators = original.illustrators)) },
            hint = namesHint,
            capitalization = KeyboardCapitalization.Words
        )

        Heading(R.string.edit_section_publication)
        EditField(
            label = stringResource(R.string.edit_field_publisher),
            value = form.publisher,
            onValueChange = { onFormChange(form.copy(publisher = it)) },
            isEdited = shown.publisher != base.publisher,
            onRestore = { onFormChange(form.copy(publisher = original.publisher)) },
            capitalization = KeyboardCapitalization.Words
        )
        PublishedField(
            millis = form.publishedAt,
            onChange = { onFormChange(form.copy(publishedAt = it)) },
            isEdited = form.publishedAt != original.publishedAt,
            onRestore = { onFormChange(form.copy(publishedAt = original.publishedAt)) }
        )
        LanguageField(
            tag = form.language,
            onChange = { onFormChange(form.copy(language = it)) },
            isEdited = form.language != original.language,
            onRestore = { onFormChange(form.copy(language = original.language)) }
        )
        EditField(
            label = stringResource(R.string.edit_field_isbn),
            value = form.isbn,
            onValueChange = { onFormChange(form.copy(isbn = it)) },
            isEdited = shown.isbn != base.isbn,
            onRestore = { onFormChange(form.copy(isbn = original.isbn)) },
            hint = stringResource(R.string.edit_hint_isbn),
            error = if (form.hasIsbnError) stringResource(R.string.edit_error_isbn) else null,
            capitalization = KeyboardCapitalization.None
        )

        Heading(R.string.edit_section_about)
        EditField(
            label = stringResource(R.string.edit_field_description),
            value = form.description,
            onValueChange = { onFormChange(form.copy(description = it)) },
            isEdited = shown.description != base.description,
            onRestore = { onFormChange(form.copy(description = original.description)) },
            isSingleLine = false,
            imeAction = ImeAction.Default
        )
        EditField(
            label = stringResource(R.string.edit_field_tags),
            value = form.tags,
            onValueChange = { onFormChange(form.copy(tags = it)) },
            isEdited = shown.tags != base.tags,
            onRestore = { onFormChange(form.copy(tags = original.tags)) },
            hint = stringResource(R.string.edit_hint_tags),
            isSingleLine = false,
            minLines = TAGS_MIN_LINES,
            capitalization = KeyboardCapitalization.None,
            imeAction = ImeAction.Done
        )

        TextButton(
            onClick = onRestoreAllClick,
            modifier = Modifier.align(Alignment.End),
            enabled = uiState.canRestoreAll
        ) { Text(stringResource(R.string.edit_restore_all)) }
    }
}

@Composable
private fun Heading(title: Int) {
    SectionTitle(title, Modifier.padding(top = 16.dp))
}

private val PREVIEW_FIELDS = BookFields(
    title = "Middlemarch",
    subtitle = "A Study of Provincial Life",
    author = "George Eliot",
    translator = "Ada Translator",
    description = "A study of provincial life. ".repeat(6),
    publisher = "Blackwood",
    language = "en",
    isbn = "9780306406157",
    publishedAt = 1_556_755_200_000,
    series = "The Saga",
    seriesIndex = 2.0,
    subjects = listOf("Classic", "Fiction")
)

private val PREVIEW_BOOK = Book(
    id = 1,
    uri = "content://books/1",
    title = PREVIEW_FIELDS.title,
    author = PREVIEW_FIELDS.author,
    description = PREVIEW_FIELDS.description,
    publisher = PREVIEW_FIELDS.publisher,
    language = PREVIEW_FIELDS.language,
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

private fun previewState(form: EditForm = PREVIEW_FIELDS.toForm(), original: EditForm = PREVIEW_FIELDS.toForm()) =
    EditBookUiState(
        isLoading = false,
        book = PREVIEW_BOOK,
        form = form,
        initial = PREVIEW_FIELDS.toForm(),
        original = original,
        coverChange = CoverChange.Keep
    )

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Wide", widthDp = 900, heightDp = 700)
@Composable
private fun EditBookScreenPreview() {
    SpineboundTheme(dynamicColor = false) { PreviewEdit(previewState()) }
}

@Preview(name = "Edited, with errors", heightDp = 1400)
@Composable
private fun EditBookEditedPreview() {
    val original = PREVIEW_FIELDS.toForm()
    val form = original.copy(title = "", isbn = "12345", seriesNumber = "two", authors = "Mary Ann Evans, George Eliot")
    SpineboundTheme(dynamicColor = false) { PreviewEdit(previewState(form, original)) }
}

@Preview(name = "Discard")
@Composable
private fun EditBookDiscardPreview() {
    SpineboundTheme(dynamicColor = false) { PreviewEdit(previewState().copy(isConfirmingDiscard = true)) }
}

@Composable
private fun PreviewEdit(uiState: EditBookUiState) {
    EditBookScreen(
        uiState = uiState,
        onFormChange = {},
        onCloseClick = {},
        onSaveClick = {},
        onChooseCoverClick = {},
        onFindCoverClick = {},
        onRestoreCoverClick = {},
        onRestoreAllClick = {},
        onDiscardConfirm = {},
        onDiscardDismiss = {},
        onSaveFailureShown = {},
        onFindFailureShown = {}
    )
}
