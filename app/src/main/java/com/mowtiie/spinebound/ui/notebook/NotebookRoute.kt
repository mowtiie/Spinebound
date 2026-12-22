package com.mowtiie.spinebound.ui.notebook

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.HighlightColor
import com.mowtiie.spinebound.domain.model.HighlightStyle
import com.mowtiie.spinebound.domain.model.NotesLabels
import com.mowtiie.spinebound.domain.model.notesFileName
import com.mowtiie.spinebound.domain.model.notesMarkdown
import com.mowtiie.spinebound.ui.reader.label
import com.mowtiie.spinebound.ui.reader.share
import java.text.DateFormat
import java.util.Date

@Composable
fun NotebookRoute(
    onReadClick: (bookId: Long) -> Unit,
    onBookmarkClick: (bookId: Long, bookmarkId: Long) -> Unit,
    onHighlightClick: (bookId: Long, highlightId: Long) -> Unit,
    onMissingBookClick: (bookId: Long) -> Unit,
    onMenuClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    viewModel: NotebookViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val labels = notesLabels()
    val fileNamePattern = stringResource(R.string.notebook_notes_file)
    // Built when it is needed, from what the page shows then.
    val notes = {
        uiState.selectedBook?.let { book ->
            notesMarkdown(book.title, book.author, uiState.exportedBookmarks, uiState.selectedHighlights, labels)
        }
    }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(NOTES_TYPE)) { uri ->
        val text = notes()
        if (uri != null && text != null) viewModel.onSaveNotes(uri.toString(), text)
    }
    NotebookScreen(
        uiState = uiState,
        actions = NotebookActions(
            onMenuClick = onMenuClick,
            onBookSelected = viewModel::onBookSelected,
            onBackToBooks = viewModel::onBackToBooks,
            onQueryChanged = viewModel::onQueryChanged,
            onBookSortSelected = viewModel::onBookSortSelected,
            onBookmarkSortSelected = viewModel::onBookmarkSortSelected,
            onTabSelected = viewModel::onTabSelected,
            onSearchScopeToggled = viewModel::onSearchScopeToggled,
            onReadClick = onReadClick,
            onBookmarkClick = onBookmarkClick,
            onHighlightClick = onHighlightClick,
            onMissingBookClick = onMissingBookClick,
            onDelete = viewModel::onDelete,
            onDeleteHighlight = viewModel::onDeleteHighlight,
            onUndo = viewModel::onUndo,
            onUndoExpired = viewModel::onUndoExpired,
            onShareNotes = { notes()?.let { share(context, it) } },
            onSaveNotes = {
                uiState.selectedBook?.let { saver.launch(notesFileName(it.title, fileNamePattern)) }
            },
            onNotesNoticeShown = viewModel::onNotesNoticeShown
        ),
        modifier = modifier
    )
}

private const val NOTES_TYPE = "text/markdown"

@Composable
private fun notesLabels(): NotesLabels {
    val colors = HighlightColor.entries.associateWith { stringResource(it.label()) }
    val styles = mapOf(
        HighlightStyle.UNDERLINE to stringResource(R.string.notebook_notes_underlined),
        HighlightStyle.STRIKETHROUGH to stringResource(R.string.notebook_notes_struck),
        HighlightStyle.SQUIGGLY to stringResource(R.string.notebook_notes_squiggly)
    )
    val bookmark = stringResource(R.string.notebook_notes_bookmark)
    return NotesLabels(
        colorName = { colors.getValue(it) },
        styleName = { styles[it] },
        bookmark = bookmark,
        date = { DateFormat.getDateInstance().format(Date(it)) }
    )
}
