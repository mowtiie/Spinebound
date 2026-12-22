package com.mowtiie.spinebound.ui.notebook

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.Bookmark
import com.mowtiie.spinebound.domain.model.Highlight
import com.mowtiie.spinebound.ui.components.BookCover
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.components.capWidth
import com.mowtiie.spinebound.ui.reader.PennedText
import com.mowtiie.spinebound.ui.reader.penDescription
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

private val PAGE_MAX_WIDTH = 840.dp

// Narrower than this there is no margin to write in, and a note goes under its passage.
private val MARGIN_NOTE_MIN_WIDTH = 640.dp

// A book's marks beside the list of books: the passages set as they read, with the notes in the margin.
@Composable
internal fun NotebookPage(uiState: NotebookUiState, actions: NotebookActions, modifier: Modifier = Modifier) {
    val book = uiState.selectedBook ?: return
    val isMissing = book.isMissing
    Column(modifier.capWidth(PAGE_MAX_WIDTH).fillMaxSize().padding(end = 24.dp)) {
        PageHeader(book, uiState, actions)
        HorizontalDivider()
        if (uiState.selectedBookmarks.isEmpty() && uiState.selectedHighlights.isEmpty()) {
            TabEmpty(uiState.tab, Modifier.weight(1f))
            return@Column
        }
        // Two kinds meet only on the notes tab, where they need their headings.
        val showsHeadings = uiState.tab == NotebookTab.NOTES
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (showsHeadings && uiState.selectedBookmarks.isNotEmpty()) {
                item(key = "bookmarks-heading") { SectionHeading(R.string.notebook_tab_bookmarks) }
            }
            items(uiState.selectedBookmarks, key = { "b${it.id}" }) { bookmark ->
                BookmarkEntry(
                    bookmark = bookmark,
                    onClick = {
                        // A missing file cannot be read; its details say how to find it.
                        if (isMissing) {
                            actions.onMissingBookClick(book.id)
                        } else {
                            actions.onBookmarkClick(book.id, bookmark.id)
                        }
                    },
                    onDelete = { actions.onDelete(bookmark) },
                    modifier = Modifier.animateItem()
                )
            }
            if (showsHeadings && uiState.selectedHighlights.isNotEmpty()) {
                item(key = "highlights-heading") { SectionHeading(R.string.notebook_tab_highlights) }
            }
            items(uiState.selectedHighlights, key = { "h${it.id}" }) { highlight ->
                HighlightEntry(
                    highlight = highlight,
                    onClick = {
                        if (isMissing) {
                            actions.onMissingBookClick(book.id)
                        } else {
                            actions.onHighlightClick(book.id, highlight.id)
                        }
                    },
                    onDelete = { actions.onDeleteHighlight(highlight) },
                    modifier = Modifier.animateItem()
                )
            }
        }
    }
}

@Composable
private fun PageHeader(book: Book, uiState: NotebookUiState, actions: NotebookActions) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        BookCover(book.title, book.coverPath, Modifier.width(72.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = book.title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                fontFamily = FontFamily.Serif,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val count = BookBookmarks(book, uiState.selectedBookmarks, uiState.selectedHighlights)
                .countText(uiState.tab)
            val author = if (book.isMissing) stringResource(R.string.library_book_missing) else book.author
            Text(
                text = listOfNotNull(author, count).joinToString("\n"),
                style = MaterialTheme.typography.bodyMedium,
                color = if (book.isMissing) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            FlowRow(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!book.isMissing) {
                    Button(onClick = { actions.onReadClick(book.id) }) {
                        val label = if (book.progression > 0f) {
                            R.string.details_continue_reading
                        } else {
                            R.string.details_start_reading
                        }
                        Text(stringResource(label))
                    }
                }
                ExportButton(uiState.hasNotesToExport, actions)
            }
        }
    }
}

@Composable
private fun ExportButton(isEnabled: Boolean, actions: NotebookActions) {
    var isOpen by remember { mutableStateOf(false) }
    Column {
        FilledTonalButton(onClick = { isOpen = true }, enabled = isEnabled) {
            Text(stringResource(R.string.notebook_export_notes))
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.reader_highlight_share)) },
                onClick = {
                    isOpen = false
                    actions.onShareNotes()
                },
                leadingIcon = { Icon(painterResource(R.drawable.ic_share), contentDescription = null) }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.notebook_save_markdown)) },
                onClick = {
                    isOpen = false
                    actions.onSaveNotes()
                },
                leadingIcon = { Icon(painterResource(R.drawable.ic_draft_filled), contentDescription = null) }
            )
        }
    }
}

@Composable
private fun HighlightEntry(
    highlight: Highlight,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Entry(
        note = highlight.note,
        details = details(highlight.locator.title, highlight.progression, highlight.createdAt),
        deleteLabel = stringResource(R.string.reader_highlight_delete_named, highlight.text),
        onClick = onClick,
        onDelete = onDelete,
        modifier = modifier
    ) {
        val pen = penDescription(highlight)
        PennedText(highlight, passageStyle(), Modifier.semantics { stateDescription = pen })
    }
}

@Composable
private fun BookmarkEntry(
    bookmark: Bookmark,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Entry(
        note = bookmark.note,
        details = details(bookmark.chapterTitle, bookmark.progression, bookmark.createdAt),
        deleteLabel = stringResource(R.string.reader_bookmark_delete),
        onClick = onClick,
        onDelete = onDelete,
        modifier = modifier,
        icon = R.drawable.ic_bookmark
    ) {
        Text(
            text = bookmark.snippet ?: bookmark.chapterTitle ?: stringResource(R.string.notebook_tab_bookmarks),
            style = passageStyle()
        )
    }
}

@Composable
private fun passageStyle() = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Serif)

@Composable
private fun details(chapter: String?, progression: Float, createdAt: Long): String {
    val line = stringResource(
        R.string.reader_bookmark_details,
        (progression * 100).roundToInt(),
        DateFormat.getDateInstance().format(Date(createdAt))
    )
    return listOfNotNull(chapter?.takeIf { it.isNotBlank() }, line).joinToString("\n")
}

@Composable
private fun Entry(
    note: String?,
    details: String,
    deleteLabel: String,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    passage: @Composable () -> Unit
) {
    Surface(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        BoxWithConstraints(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)) {
            val hasMargin = maxWidth >= MARGIN_NOTE_MIN_WIDTH
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (icon != null) {
                    Icon(
                        painter = painterResource(icon),
                        contentDescription = null,
                        modifier = Modifier.padding(top = 2.dp).size(20.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                val words: @Composable ColumnScope.() -> Unit = {
                    passage()
                    Text(
                        text = details,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (hasMargin) {
                    Column(Modifier.weight(2f), verticalArrangement = Arrangement.spacedBy(8.dp), content = words)
                    // The margin keeps its width without a note, so that the passages line up.
                    Column(Modifier.weight(1f)) { note?.let { MarginNote(it) } }
                } else {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        words()
                        note?.let { MarginNote(it) }
                    }
                }
                TooltipIconButton(R.drawable.ic_delete, deleteLabel, onClick = onDelete)
            }
        }
    }
}

@Composable
private fun MarginNote(note: String) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
        Text(
            text = note,
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
