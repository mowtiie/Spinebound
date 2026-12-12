package com.mowtiie.spinebound.ui.bookmarks

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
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
import com.mowtiie.spinebound.ui.components.FilterField
import com.mowtiie.spinebound.ui.components.OptionChip
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.components.TwoPanes
import com.mowtiie.spinebound.ui.components.hasRoomForTwoPanes
import com.mowtiie.spinebound.ui.reader.BookmarkRow
import com.mowtiie.spinebound.ui.reader.HighlightRow
import com.mowtiie.spinebound.ui.theme.SpineboundTheme
import org.json.JSONObject
import org.readium.r2.shared.publication.Locator

// The share of the width the book list keeps while a book's bookmarks are beside it.
private const val BOOKS_SHARE = 0.4f

// The books with bookmarks, and under each its bookmarks. A book's bookmarks replace the list on narrow windows
// and sit beside it on wide ones. Tapping a bookmark opens the book at that page.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(uiState: BookmarksUiState, actions: BookmarksActions, modifier: Modifier = Modifier) {
    val isWide = hasRoomForTwoPanes()
    val selected = uiState.selectedBook
    // On narrow windows the bookmarks of the book chosen are the whole page.
    val isBookPage = !isWide && selected != null
    var isSearching by rememberSaveable { mutableStateOf(uiState.query.isNotEmpty()) }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val snackbarHostState = remember { SnackbarHostState() }
    UndoSnackbar(uiState.removed, snackbarHostState, actions)
    NotesSavedSnackbar(uiState.areNotesSaved, snackbarHostState, actions.onNotesNoticeShown)
    // Derived, so that scrolling recomposes only when the chips' color has to change.
    val isScrolled by remember(scrollBehavior) { derivedStateOf { scrollBehavior.state.overlappedFraction > 0.01f } }
    BackHandler(enabled = isBookPage, onBack = actions.onBackToBooks)
    BackHandler(enabled = isSearching) {
        isSearching = false
        actions.onQueryChanged("")
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    if (isSearching) {
                        SearchTitle(uiState.query, isBookPage, actions.onQueryChanged)
                    } else {
                        AppBarTitle(if (isBookPage) selected.title else stringResource(R.string.nav_bookmarks))
                    }
                },
                navigationIcon = {
                    when {
                        isSearching -> TooltipIconButton(
                            R.drawable.ic_arrow_back,
                            stringResource(R.string.bookmarks_search_close),
                            onClick = {
                                isSearching = false
                                actions.onQueryChanged("")
                            }
                        )

                        isBookPage -> TooltipIconButton(
                            R.drawable.ic_arrow_back,
                            stringResource(R.string.navigate_back),
                            onClick = actions.onBackToBooks
                        )

                        else -> actions.onMenuClick?.let {
                            TooltipIconButton(R.drawable.ic_menu, stringResource(R.string.nav_open), onClick = it)
                        }
                    }
                },
                actions = {
                    if (!uiState.isLoading && uiState.hasBookmarks) {
                        if (!isSearching) {
                            TooltipIconButton(
                                R.drawable.ic_search,
                                stringResource(R.string.bookmarks_search),
                                onClick = { isSearching = true }
                            )
                        }
                        SortMenu(
                            showsBooks = !isBookPage,
                            showsBookmarks = selected != null,
                            uiState = uiState,
                            actions = actions
                        )
                        // Only for a book that is open.
                        if (selected != null) NotesMenu(uiState.hasNotesToExport, actions)
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding).fillMaxSize()) {
            if (!uiState.isLoading && uiState.hasBookmarks) {
                FilterChips(uiState.filters, isScrolled, actions.onFilterToggle)
            }
            Box(Modifier.weight(1f)) {
                when {
                    uiState.isLoading -> Unit

                    uiState.isEmpty -> NoBookmarks()

                    isWide -> TwoPanes(
                        hasDetail = selected != null,
                        listShare = BOOKS_SHARE,
                        list = { BookList(uiState, actions, isSelectable = true) },
                        detail = { BookmarkPage(uiState, actions, showsHeader = true) }
                    )

                    selected != null -> BookmarkPage(uiState, actions, showsHeader = false)

                    else -> BookList(uiState, actions, isSelectable = false)
                }
            }
        }
    }
}

// Under the app bar, and in its color once the list has scrolled under it.
@Composable
private fun FilterChips(filters: Set<MarkFilter>, isScrolled: Boolean, onToggle: (MarkFilter) -> Unit) {
    val color by animateColorAsState(
        if (isScrolled) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surface
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(color)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MarkFilter.entries.forEach { filter ->
            OptionChip(stringResource(filter.label()), filter in filters) { onToggle(filter) }
        }
    }
}

private fun MarkFilter.label(): Int = when (this) {
    MarkFilter.BOOKMARKS -> R.string.nav_bookmarks
    MarkFilter.HIGHLIGHTS -> R.string.reader_highlights
    MarkFilter.NOTES -> R.string.bookmarks_filter_notes
}

@Composable
private fun SearchTitle(query: String, isBookPage: Boolean, onQueryChanged: (String) -> Unit) {
    val focusRequester = remember { FocusRequester() }
    // Not again after a rotation, which would bring the keyboard back for a search already under way.
    LaunchedEffect(Unit) { if (query.isEmpty()) focusRequester.requestFocus() }
    FilterField(
        value = query,
        onValueChange = onQueryChanged,
        hint = stringResource(if (isBookPage) R.string.bookmarks_search_hint_book else R.string.bookmarks_search_hint),
        modifier = Modifier.focusRequester(focusRequester)
    )
}

// What the sort menu offers follows what is on the page: the books, a book's bookmarks, or both side by side.
@Composable
private fun SortMenu(
    showsBooks: Boolean,
    showsBookmarks: Boolean,
    uiState: BookmarksUiState,
    actions: BookmarksActions
) {
    var isOpen by remember { mutableStateOf(false) }
    TooltipIconButton(R.drawable.ic_sort, stringResource(R.string.bookmarks_sort), onClick = { isOpen = true })
    DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
        val showsBoth = showsBooks && showsBookmarks
        if (showsBooks) {
            if (showsBoth) MenuHeading(R.string.bookmarks_sort_books)
            BookmarkBookSort.entries.forEach { sort ->
                SortItem(stringResource(sort.label()), sort == uiState.bookSort) {
                    isOpen = false
                    actions.onBookSortSelected(sort)
                }
            }
        }
        if (showsBookmarks) {
            if (showsBoth) MenuHeading(R.string.bookmarks_sort_bookmarks)
            BookmarkSort.entries.forEach { sort ->
                SortItem(stringResource(sort.label()), sort == uiState.bookmarkSort) {
                    isOpen = false
                    actions.onBookmarkSortSelected(sort)
                }
            }
        }
    }
}

@Composable
private fun NotesMenu(isExportable: Boolean, actions: BookmarksActions) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        TooltipIconButton(
            R.drawable.ic_more_vert,
            stringResource(R.string.library_more),
            onClick = { isOpen = true }
        )
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            MenuHeading(R.string.bookmarks_export_notes)
            DropdownMenuItem(
                text = { Text(stringResource(R.string.reader_highlight_share)) },
                onClick = {
                    isOpen = false
                    actions.onShareNotes()
                },
                enabled = isExportable,
                leadingIcon = { Icon(painterResource(R.drawable.ic_share), contentDescription = null) }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.bookmarks_save_markdown)) },
                onClick = {
                    isOpen = false
                    actions.onSaveNotes()
                },
                enabled = isExportable,
                leadingIcon = { Icon(painterResource(R.drawable.ic_draft_filled), contentDescription = null) }
            )
        }
    }
}

@Composable
private fun NotesSavedSnackbar(isSaved: Boolean?, hostState: SnackbarHostState, onShown: () -> Unit) {
    val resources = LocalResources.current
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(isSaved) {
        if (isSaved == null) return@LaunchedEffect
        val message = if (isSaved) R.string.bookmarks_notes_saved else R.string.bookmarks_notes_save_failed
        hostState.showSnackbar(resources.getString(message))
        currentOnShown()
    }
}

@Composable
private fun MenuHeading(title: Int) {
    Text(
        text = stringResource(title),
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { heading() },
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary
    )
}

// The chosen one has a check, as in a group of radio buttons.
@Composable
private fun SortItem(label: String, isSelected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        onClick = onClick,
        // Said to screen readers, as the check is only seen.
        modifier = Modifier.semantics {
            role = Role.RadioButton
            selected = isSelected
        },
        leadingIcon = {
            if (isSelected) Icon(painterResource(R.drawable.ic_check), contentDescription = null)
        }
    )
}

private fun BookmarkBookSort.label(): Int = when (this) {
    BookmarkBookSort.RECENT -> R.string.bookmarks_sort_recent
    BookmarkBookSort.TITLE -> R.string.bookmarks_sort_title
    BookmarkBookSort.AUTHOR -> R.string.bookmarks_sort_author
    BookmarkBookSort.MOST -> R.string.bookmarks_sort_most
}

private fun BookmarkSort.label(): Int = when (this) {
    BookmarkSort.READING_ORDER -> R.string.bookmarks_sort_reading_order
    BookmarkSort.NEWEST -> R.string.bookmarks_sort_newest
    BookmarkSort.OLDEST -> R.string.bookmarks_sort_oldest
}

@Composable
private fun BookList(
    uiState: BookmarksUiState,
    actions: BookmarksActions,
    isSelectable: Boolean,
    modifier: Modifier = Modifier
) {
    if (uiState.books.isEmpty()) {
        NoMatches(R.string.bookmarks_no_match_books, uiState, actions, modifier)
        return
    }
    LazyColumn(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items(uiState.books, key = { it.book.id }) { group ->
            val book = group.book
            // Marked as the open one only where its bookmarks are beside the list.
            val isOpen = isSelectable && uiState.selectedBook?.id == book.id
            ListItem(
                selected = isOpen,
                onClick = { actions.onBookSelected(book.id) },
                modifier = Modifier.padding(horizontal = 12.dp).animateItem(),
                colors = ListItemDefaults.colors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer
                ),
                leadingContent = { BookCover(book.title, book.coverPath, Modifier.width(40.dp)) },
                supportingContent = {
                    Column {
                        if (book.isMissing) {
                            Text(stringResource(R.string.library_book_missing), color = MaterialTheme.colorScheme.error)
                        } else {
                            book.author?.let { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                        Text(group.countText())
                    }
                }
            ) {
                Text(book.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

// "3 bookmarks · 5 highlights", or "2 of 3 bookmarks" for what a search leaves of them.
@Composable
private fun BookBookmarks.countText(): String {
    val parts = mutableListOf<String>()
    if (total > 0) {
        parts += if (bookmarks.size == total) {
            pluralStringResource(R.plurals.bookmarks_count, total, total)
        } else {
            pluralStringResource(R.plurals.bookmarks_count_matching, total, bookmarks.size, total)
        }
    }
    if (totalHighlights > 0) {
        parts += if (highlights.size == totalHighlights) {
            pluralStringResource(R.plurals.highlights_count, totalHighlights, totalHighlights)
        } else {
            pluralStringResource(R.plurals.highlights_count_matching, totalHighlights, highlights.size, totalHighlights)
        }
    }
    return parts.joinToString(" · ")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookmarkPage(
    uiState: BookmarksUiState,
    actions: BookmarksActions,
    showsHeader: Boolean,
    modifier: Modifier = Modifier
) {
    val book = uiState.selectedBook ?: return
    // A search can leave none, which is not the same as having none.
    if (uiState.selectedBookmarks.isEmpty() && uiState.selectedHighlights.isEmpty()) {
        Column(modifier.fillMaxSize()) {
            if (showsHeader) BookHeader(book)
            NoMatches(R.string.bookmarks_no_match_marks, uiState, actions, Modifier.weight(1f))
        }
        return
    }
    LazyColumn(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (showsHeader) item(key = "header") { BookHeader(book) }
        if (uiState.selectedBookmarks.isNotEmpty()) {
            item(key = "bookmarks-heading") { SectionHeading(R.string.nav_bookmarks) }
        }
        items(uiState.selectedBookmarks, key = { "b${it.id}" }) { bookmark ->
            BookmarkRow(
                bookmark = bookmark,
                onSelected = {
                    // A missing file cannot be read; its details say how to find it.
                    if (book.isMissing) actions.onMissingBookClick(book.id) else actions.onBookmarkClick(book.id, it.id)
                },
                onDelete = actions.onDelete,
                modifier = Modifier.animateItem()
            )
        }
        if (uiState.selectedHighlights.isNotEmpty()) {
            item(key = "highlights-heading") { SectionHeading(R.string.reader_highlights) }
        }
        items(uiState.selectedHighlights, key = { "h${it.id}" }) { highlight ->
            HighlightRow(
                highlight = highlight,
                onSelected = {
                    if (book.isMissing) {
                        actions.onMissingBookClick(
                            book.id
                        )
                    } else {
                        actions.onHighlightClick(book.id, it.id)
                    }
                },
                onDelete = actions.onDeleteHighlight,
                modifier = Modifier.animateItem()
            )
        }
    }
}

@Composable
private fun SectionHeading(title: Int) {
    Text(
        text = stringResource(title),
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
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

// With chips on, they are what left the page empty, so they can be cleared from here.
@Composable
private fun NoMatches(
    message: Int,
    uiState: BookmarksUiState,
    actions: BookmarksActions,
    modifier: Modifier = Modifier
) {
    val isFiltered = uiState.filters.isNotEmpty()
    Column(
        modifier = modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(if (isFiltered) R.string.bookmarks_no_match_filters else message),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (isFiltered) {
            TextButton(onClick = actions.onFiltersClear) { Text(stringResource(R.string.bookmarks_clear_filters)) }
            if (uiState.query.isNotEmpty()) {
                TextButton(onClick = { actions.onQueryChanged("") }) {
                    Text(stringResource(R.string.bookmarks_clear_search))
                }
            }
        }
    }
}

@Composable
private fun NoBookmarks(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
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
private fun UndoSnackbar(removed: RemovedMarks, hostState: SnackbarHostState, actions: BookmarksActions) {
    val resources = LocalResources.current
    val currentActions by rememberUpdatedState(actions)
    LaunchedEffect(removed) {
        if (removed.count == 0) return@LaunchedEffect
        val result = hostState.showSnackbar(
            message = resources.getQuantityString(R.plurals.bookmarks_items_removed, removed.count, removed.count),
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

@Preview(name = "Books light")
@Preview(name = "Books dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BookmarksBooksPreview() {
    SpineboundTheme(dynamicColor = false) {
        val bookmarks = listOf(previewBookmark(1, 0.1f), previewBookmark(2, 0.5f))
        BookmarksScreen(
            uiState = BookmarksUiState(
                isLoading = false,
                hasBookmarks = true,
                books = listOf(
                    BookBookmarks(PREVIEW_BOOK, bookmarks),
                    BookBookmarks(PREVIEW_BOOK.copy(id = 2, title = "Persuasion"), bookmarks.take(1))
                )
            ),
            actions = BookmarksActions()
        )
    }
}

@Preview(name = "A book")
@Composable
private fun BookmarksBookPreview() {
    SpineboundTheme(dynamicColor = false) {
        val bookmarks = listOf(previewBookmark(1, 0.1f), previewBookmark(2, 0.5f))
        BookmarksScreen(
            uiState = BookmarksUiState(
                isLoading = false,
                hasBookmarks = true,
                books = listOf(BookBookmarks(PREVIEW_BOOK, bookmarks)),
                selectedBook = PREVIEW_BOOK,
                selectedBookmarks = bookmarks
            ),
            actions = BookmarksActions()
        )
    }
}

@Preview(name = "Wide", widthDp = 1300, heightDp = 700)
@Composable
private fun BookmarksWidePreview() {
    SpineboundTheme(dynamicColor = false) {
        val bookmarks = listOf(previewBookmark(1, 0.1f), previewBookmark(2, 0.5f))
        BookmarksScreen(
            uiState = BookmarksUiState(
                isLoading = false,
                hasBookmarks = true,
                books = listOf(BookBookmarks(PREVIEW_BOOK, bookmarks)),
                selectedBook = PREVIEW_BOOK,
                selectedBookmarks = bookmarks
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
