package com.mowtiie.spinebound.ui.bookmarks

import android.content.res.Configuration
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.Bookmark
import com.mowtiie.spinebound.ui.components.AppBarTitle
import com.mowtiie.spinebound.ui.components.BookCover
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.reader.BookmarkRow
import com.mowtiie.spinebound.ui.theme.SpineboundTheme
import org.json.JSONObject
import org.readium.r2.shared.publication.Locator

// Every bookmark, under the book it is in. Tapping one opens the book at that page.
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun BookmarksScreen(uiState: BookmarksUiState, actions: BookmarksActions, modifier: Modifier = Modifier) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val snackbarHostState = remember { SnackbarHostState() }
    UndoSnackbar(uiState.removed, snackbarHostState, actions)

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { AppBarTitle(stringResource(R.string.nav_bookmarks)) },
                navigationIcon = {
                    actions.onMenuClick?.let {
                        TooltipIconButton(R.drawable.ic_menu, stringResource(R.string.nav_open), onClick = it)
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        when {
            uiState.isLoading -> Unit

            uiState.isEmpty -> NoBookmarks(Modifier.padding(innerPadding))

            else -> LazyColumn(
                state = rememberLazyListState(),
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                uiState.groups.forEach { group ->
                    stickyHeader(key = "book-${group.book.id}") { BookHeader(group.book) }
                    items(group.bookmarks, key = { it.id }) { bookmark ->
                        BookmarkRow(
                            bookmark = bookmark,
                            onSelected = {
                                // A missing file cannot be read; its details say how to find it.
                                if (group.book.isMissing) {
                                    actions.onMissingBookClick(group.book.id)
                                } else {
                                    actions.onBookmarkClick(group.book.id, it.id)
                                }
                            },
                            onDelete = actions.onDelete,
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BookHeader(book: Book) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BookCover(book.title, book.coverPath, Modifier.width(32.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = book.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val line = if (book.isMissing) stringResource(R.string.library_book_missing) else book.author
            line?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (book.isMissing) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun NoBookmarks(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_bookmark),
            contentDescription = null,
            modifier = Modifier.padding(bottom = 8.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Text(stringResource(R.string.bookmarks_empty_title), style = MaterialTheme.typography.titleMedium)
        Text(
            text = stringResource(R.string.bookmarks_empty_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun UndoSnackbar(removed: List<Bookmark>, hostState: SnackbarHostState, actions: BookmarksActions) {
    val resources = LocalResources.current
    val currentActions by rememberUpdatedState(actions)
    LaunchedEffect(removed) {
        if (removed.isEmpty()) return@LaunchedEffect
        val result = hostState.showSnackbar(
            message = resources.getQuantityString(R.plurals.bookmarks_removed, removed.size, removed.size),
            actionLabel = resources.getString(R.string.library_undo),
            duration = SnackbarDuration.Long
        )
        when (result) {
            SnackbarResult.ActionPerformed -> currentActions.onUndo(removed)
            SnackbarResult.Dismissed -> currentActions.onUndoExpired(removed)
        }
    }
}

private val PREVIEW_BOOK = Book(
    id = 1,
    uri = "content://books/1",
    title = "Middlemarch",
    author = "George Eliot",
    description = null,
    publisher = null,
    language = "en",
    coverPath = null,
    fileSize = 1024,
    addedAt = 1,
    lastOpenedAt = 5,
    progression = 0.4f,
    locator = null,
    isFinished = false,
    isMissing = false,
    folderId = null
)

private fun previewBookmark(id: Long, progression: Float) = Bookmark(
    id = id,
    bookId = 1,
    locator = checkNotNull(
        Locator.fromJSON(JSONObject("""{"href":"chapter1.xhtml","type":"application/xhtml+xml"}"""))
    ),
    chapterTitle = "Chapter $id",
    snippet = "Miss Brooke had that kind of beauty which seems to be thrown into relief by poor dress.",
    progression = progression,
    createdAt = id,
    note = if (id == 1L) "Come back to this" else null
)

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BookmarksScreenPreview() {
    SpineboundTheme(dynamicColor = false) {
        BookmarksScreen(
            uiState = BookmarksUiState(
                isLoading = false,
                groups = listOf(BookBookmarks(PREVIEW_BOOK, listOf(previewBookmark(1, 0.1f), previewBookmark(2, 0.5f))))
            ),
            actions = BookmarksActions()
        )
    }
}

@Preview(name = "Empty")
@Composable
private fun BookmarksEmptyPreview() {
    SpineboundTheme(dynamicColor = false) {
        BookmarksScreen(uiState = BookmarksUiState(isLoading = false), actions = BookmarksActions())
    }
}
