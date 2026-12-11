package com.mowtiie.spinebound.ui.reader

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.Bookmark
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

@Composable
internal fun BookmarksList(
    bookmarks: List<Bookmark>,
    bottomSpace: Dp,
    onSelected: (Bookmark) -> Unit,
    onDelete: (Bookmark) -> Unit,
    // The list is narrowed by a search, so having none shown does not mean there are none.
    isFiltered: Boolean = false
) {
    if (bookmarks.isEmpty()) {
        if (isFiltered) NoMatches(R.string.reader_bookmarks_no_match, bottomSpace) else NoBookmarks(bottomSpace)
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = listPadding(bottomSpace),
        verticalArrangement = Arrangement.spacedBy(ROW_GAP)
    ) {
        items(bookmarks, key = { it.id }) { bookmark ->
            BookmarkRow(bookmark, onSelected, onDelete, Modifier.animateItem())
        }
    }
}

@Composable
internal fun BookmarkRow(
    bookmark: Bookmark,
    onSelected: (Bookmark) -> Unit,
    onDelete: (Bookmark) -> Unit,
    modifier: Modifier = Modifier
) {
    val deleteLabel = stringResource(R.string.reader_bookmark_delete)
    // Not saved: the list would give a bookmark put back by Undo its old swiped-away state and delete it again.
    val threshold = SwipeToDismissBoxDefaults.positionalThreshold
    val swipeState = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, threshold) }
    SwipeToDismissBox(
        state = swipeState,
        backgroundContent = {
            // Drawn only during a swipe, so that it does not show around the row's rounded corners.
            if (swipeState.dismissDirection == SwipeToDismissBoxValue.Settled) return@SwipeToDismissBox
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 24.dp)
            ) {
                // At both ends, so that one shows whichever way the row is swiped.
                listOf(Alignment.CenterStart, Alignment.CenterEnd).forEach { side ->
                    Icon(
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = null,
                        modifier = Modifier.align(side),
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        },
        modifier = modifier
            .padding(horizontal = LIST_MARGIN)
            .clip(MaterialTheme.shapes.large),
        onDismiss = { onDelete(bookmark) }
    ) {
        val details = stringResource(
            R.string.reader_bookmark_details,
            (bookmark.progression * 100).roundToInt(),
            DateFormat.getDateInstance().format(Date(bookmark.createdAt))
        )
        ListItem(
            onClick = { onSelected(bookmark) },
            // The sheet's color, and opaque so that the swipe background stays behind the row.
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            // Swiping is not available to screen readers.
            modifier = Modifier.semantics {
                customActions = listOf(
                    CustomAccessibilityAction(deleteLabel) {
                        onDelete(bookmark)
                        true
                    }
                )
            },
            overlineContent = { Text(details) },
            supportingContent = if (bookmark.note == null && bookmark.snippet == null) {
                null
            } else {
                {
                    // The reader's own words first, then the book's.
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        bookmark.note?.let {
                            Text(
                                it,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        bookmark.snippet?.let { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    }
                }
            }
        ) {
            Text(
                text = bookmark.chapterTitle ?: stringResource(R.string.reader_bookmark_untitled),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// What a search found: nothing, in the middle of what can be seen.
@Composable
internal fun NoMatches(@StringRes message: Int, bottomSpace: Dp) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = bottomSpace)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(message),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

// In the middle of the part of the sheet that can be seen, which at half height is not the sheet's middle.
@Composable
private fun NoBookmarks(bottomSpace: Dp) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = bottomSpace)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_bookmark),
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Text(stringResource(R.string.reader_bookmarks_empty), style = MaterialTheme.typography.titleMedium)
        Text(
            text = stringResource(R.string.reader_bookmarks_empty_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
