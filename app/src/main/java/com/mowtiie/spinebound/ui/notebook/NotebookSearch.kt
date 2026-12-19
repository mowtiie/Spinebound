package com.mowtiie.spinebound.ui.notebook

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.Bookmark
import com.mowtiie.spinebound.domain.model.Highlight
import com.mowtiie.spinebound.ui.components.BookCover
import com.mowtiie.spinebound.ui.components.OptionChip
import com.mowtiie.spinebound.ui.components.SearchHint
import com.mowtiie.spinebound.ui.components.SearchPanel
import com.mowtiie.spinebound.ui.reader.color

// The search of the Notebook: chips for where to look, and what it finds grouped by book. A mark opens the book at it;
// a book opens its page here.
@Composable
internal fun NotebookSearch(
    uiState: NotebookUiState,
    actions: NotebookActions,
    textFieldState: TextFieldState,
    isDocked: Boolean,
    horizontalMargin: Dp,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    SearchPanel(
        textFieldState = textFieldState,
        placeholder = stringResource(R.string.notebook_search_hint),
        isDocked = isDocked,
        horizontalMargin = horizontalMargin,
        hint = {
            SearchHint(
                title = stringResource(R.string.notebook_search_empty_title),
                body = stringResource(R.string.notebook_search_empty_hint),
                modifier = it
            )
        },
        onClose = onClose,
        modifier = modifier,
        beneathInput = { ScopeChips(uiState.searchScopes, actions.onSearchScopeToggled) }
    ) { bottomInset ->
        SearchResults(uiState.searchResults, actions, bottomInset, onClose)
    }
}

@Composable
private fun ScopeChips(selected: Set<NotebookSearchScope>, onToggle: (NotebookSearchScope) -> Unit) {
    // Scrolls sideways when a large font leaves no room for them all.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .selectableGroup()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NotebookSearchScope.entries.forEach { scope ->
            OptionChip(stringResource(scope.label()), scope in selected) { onToggle(scope) }
        }
    }
}

private fun NotebookSearchScope.label(): Int = when (this) {
    NotebookSearchScope.BOOKMARKS -> R.string.notebook_tab_bookmarks
    NotebookSearchScope.HIGHLIGHTS -> R.string.notebook_tab_highlights
    NotebookSearchScope.NOTES -> R.string.notebook_tab_notes
}

@Composable
private fun SearchResults(
    results: List<NotebookSearchResult>,
    actions: NotebookActions,
    bottomInset: Dp,
    onClose: () -> Unit
) {
    if (results.isEmpty()) {
        Text(stringResource(R.string.notebook_search_no_results), modifier = Modifier.padding(16.dp))
        return
    }
    LazyColumn(contentPadding = PaddingValues(bottom = bottomInset)) {
        results.forEach { result ->
            val book = result.marks.book
            item(key = "book-${book.id}") {
                BookResult(book) {
                    onClose()
                    actions.onBookSelected(book.id)
                }
            }
            items(result.marks.bookmarks, key = { "b${it.id}" }) { bookmark ->
                BookmarkResult(bookmark) {
                    // A missing file cannot be read; its details say how to find it.
                    if (book.isMissing) actions.onMissingBookClick(book.id) else actions.onBookmarkClick(book.id, it.id)
                }
            }
            items(result.marks.highlights, key = { "h${it.id}" }) { highlight ->
                HighlightResult(highlight) {
                    if (book.isMissing) {
                        actions.onMissingBookClick(
                            book.id
                        )
                    } else {
                        actions.onHighlightClick(book.id, it.id)
                    }
                }
            }
        }
    }
}

@Composable
private fun BookResult(book: Book, onClick: () -> Unit) {
    ListItem(
        onClick = onClick,
        supportingContent = book.author?.let { author ->
            { Text(author, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        },
        leadingContent = { BookCover(book.title, book.coverPath, Modifier.width(40.dp)) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    ) {
        Text(book.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

// The reader's own words first, then the book's, with the chapter as the line under them.
@Composable
private fun BookmarkResult(bookmark: Bookmark, onClick: (Bookmark) -> Unit) {
    val words =
        bookmark.note ?: bookmark.snippet ?: bookmark.chapterTitle ?: stringResource(R.string.notebook_notes_bookmark)
    ListItem(
        onClick = { onClick(bookmark) },
        modifier = Modifier.padding(start = 24.dp),
        supportingContent = bookmark.chapterTitle?.takeIf { it != words }?.let { chapter ->
            { Text(chapter, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        },
        leadingContent = {
            Icon(
                painter = painterResource(R.drawable.ic_bookmark),
                contentDescription = stringResource(R.string.notebook_tab_bookmarks),
                tint = MaterialTheme.colorScheme.primary
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    ) {
        Text(words, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HighlightResult(highlight: Highlight, onClick: (Highlight) -> Unit) {
    ListItem(
        onClick = { onClick(highlight) },
        modifier = Modifier.padding(start = 24.dp),
        supportingContent = highlight.note?.let { note ->
            { Text(note, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        },
        leadingContent = {
            Icon(
                painter = painterResource(R.drawable.ic_ink_highlighter_filled),
                contentDescription = stringResource(R.string.notebook_tab_highlights),
                tint = highlight.color.color()
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    ) {
        Text(highlight.text, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}
