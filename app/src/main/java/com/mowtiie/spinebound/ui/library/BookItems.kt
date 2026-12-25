package com.mowtiie.spinebound.ui.library

import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.GroupField
import com.mowtiie.spinebound.domain.model.ProgressStyle
import com.mowtiie.spinebound.domain.status
import com.mowtiie.spinebound.ui.components.BookCover
import com.mowtiie.spinebound.ui.components.RatingLabel
import com.mowtiie.spinebound.ui.components.isAtLeastExpanded
import com.mowtiie.spinebound.ui.components.onRightClick
import com.mowtiie.spinebound.ui.components.sharedCover
import com.mowtiie.spinebound.ui.theme.LocalProgressTrack
import kotlin.math.roundToInt

// Room under the last item so the floating button or toolbar never covers it.
private val BOTTOM_CLEARANCE = 96.dp
private val COVERS_MIN_WIDTH = 120.dp
private val GRID_MIN_WIDTH = 104.dp

// With a whole tablet to fill, small covers only make a long row of them.
private val EXPANDED_COVERS_MIN_WIDTH = 144.dp

// Wide enough for two rows side by side, each still wider than a phone's.
private val TWO_COLUMN_LIST_WIDTH = 720.dp
private val OPEN_BOOK_BORDER = 3.dp
private const val COVERS_COMPACT_COLUMNS = 3
private const val CONTINUE_READING_KEY = "continue-reading"

@Composable
internal fun BookGrid(
    entries: List<ShelfEntry>,
    selectedIds: Set<Long>,
    horizontalMargin: Dp,
    onClick: (Long) -> Unit,
    onLongClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    // Only covers, closer together: what the cover shows is all that is said about a book.
    isCoversOnly: Boolean = false,
    progressStyle: ProgressStyle = ProgressStyle.BAR,
    progressOnlyReading: Boolean = false,
    isAtLeastMedium: Boolean = false,
    continueReading: List<Book> = emptyList(),
    state: LazyGridState = rememberLazyGridState(),
    // The book whose details are open beside the shelf.
    openBookId: Long? = null
) {
    val selectLabel = stringResource(R.string.library_select_book)
    val isExpanded = isAtLeastExpanded()
    LazyVerticalGrid(
        state = state,
        columns = when {
            !isCoversOnly -> GridCells.Adaptive(if (isExpanded) EXPANDED_COVERS_MIN_WIDTH else GRID_MIN_WIDTH)

            // Three on a phone however wide it is; wider windows fit as many as are comfortable.
            isAtLeastMedium -> GridCells.Adaptive(if (isExpanded) EXPANDED_COVERS_MIN_WIDTH else COVERS_MIN_WIDTH)

            else -> GridCells.Fixed(COVERS_COMPACT_COLUMNS)
        },
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = horizontalMargin,
            end = horizontalMargin,
            top = 8.dp,
            bottom = BOTTOM_CLEARANCE
        ),
        horizontalArrangement = Arrangement.spacedBy(if (isCoversOnly) 8.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (isCoversOnly) 8.dp else 16.dp)
    ) {
        if (continueReading.isNotEmpty()) {
            item(key = CONTINUE_READING_KEY, span = { GridItemSpan(maxLineSpan) }, contentType = CONTINUE_READING_KEY) {
                ContinueReading(continueReading, onClick)
            }
        }
        items(
            entries,
            key = { it.key },
            span = { entry ->
                if (entry is ShelfEntry.Header) GridItemSpan(maxLineSpan) else GridItemSpan(1)
            },
            contentType = { it::class }
        ) { entry ->
            when (entry) {
                is ShelfEntry.Header -> GroupHeader(entry, Modifier.padding(top = 8.dp))

                is ShelfEntry.Item -> {
                    val book = entry.book
                    BookGridItem(
                        book = book,
                        isSelected = book.id in selectedIds,
                        isSelecting = selectedIds.isNotEmpty(),
                        isCoversOnly = isCoversOnly,
                        progressStyle =
                            progressStyle.takeIf { !progressOnlyReading || book.status == BookStatus.READING }
                                ?: ProgressStyle.NONE,
                        isCoverShared = entry.isFirst,
                        isOpen = book.id == openBookId,
                        modifier = Modifier.onRightClick { onLongClick(book.id) }.combinedClickable(
                            onLongClickLabel = selectLabel,
                            onClick = { onClick(book.id) },
                            onLongClick = { onLongClick(book.id) }
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun BookGridItem(
    book: Book,
    isSelected: Boolean,
    isSelecting: Boolean,
    isCoversOnly: Boolean,
    progressStyle: ProgressStyle,
    isCoverShared: Boolean,
    isOpen: Boolean,
    modifier: Modifier = Modifier
) {
    if (isCoversOnly) {
        CoverOnlyItem(book, progressStyle, isSelected, isSelecting, isCoverShared, isOpen, modifier)
        return
    }
    Column(
        // Said only while selecting, or every book would be announced as "not selected".
        modifier = modifier.semantics {
            if (isSelecting) {
                selected = isSelected
            } else if (isOpen) {
                selected = true
            }
        },
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box {
            BookCover(
                book.title,
                book.coverPath,
                Modifier.fillMaxWidth().sharedCover(book.id, isCoverShared).openMark(isOpen)
            )
            if (isSelected) SelectedMark(Modifier.align(Alignment.TopEnd).padding(4.dp))
            if (book.isFavorite) FavoriteBadge(stringResource(R.string.library_book_favorite))
            if (progressStyle.showsPercentage) PercentBadge(book.percent())
        }
        Text(
            text = book.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        book.author?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        book.statusLabel()?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = book.statusColor()) }
        if (progressStyle.showsBar) {
            LinearProgressIndicator(
                progress = { book.progression },
                modifier = Modifier.fillMaxWidth(),
                trackColor = LocalProgressTrack.current
            )
        }
    }
}

// Nothing is written, so the book's title, author and state are said to screen readers instead.
@Composable
private fun CoverOnlyItem(
    book: Book,
    progressStyle: ProgressStyle,
    isSelected: Boolean,
    isSelecting: Boolean,
    isCoverShared: Boolean,
    isOpen: Boolean,
    modifier: Modifier = Modifier
) {
    val status = book.statusLabel()
    val favorite = stringResource(R.string.library_book_favorite).takeIf { book.isFavorite }
    val rating = book.rating?.let { stringResource(R.string.library_book_rating, it) }
    val percent = if (progressStyle.showsPercentage) {
        stringResource(R.string.library_progress_percent, book.percent())
    } else {
        null
    }
    val description = listOfNotNull(book.title, book.author, status, percent, favorite, rating).joinToString(", ")
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = description
            if (isSelecting) {
                selected = isSelected
            } else if (isOpen) {
                selected = true
            }
        },
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box {
            BookCover(
                book.title,
                book.coverPath,
                Modifier.fillMaxWidth().sharedCover(book.id, isCoverShared).openMark(isOpen)
            )
            when {
                isSelected -> SelectedMark(Modifier.align(Alignment.TopEnd).padding(4.dp))
                book.isMissing -> StatusBadge(R.drawable.ic_warning, MaterialTheme.colorScheme.error)
                book.isFinished -> StatusBadge(R.drawable.ic_check_circle_filled, MaterialTheme.colorScheme.primary)
            }
            // Said with the rest of the item.
            if (book.isFavorite) FavoriteBadge(null)
            if (progressStyle.showsPercentage) PercentBadge(book.percent(), Modifier.clearAndSetSemantics {})
        }
        if (progressStyle.showsBar) {
            LinearProgressIndicator(
                progress = { book.progression },
                modifier = Modifier.fillMaxWidth(),
                trackColor = LocalProgressTrack.current
            )
        }
    }
}

@Composable
private fun Modifier.openMark(isOpen: Boolean): Modifier = if (isOpen) {
    border(OPEN_BOOK_BORDER, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.medium)
} else {
    this
}

// Bottom right, clear of the marks along the top.
@Composable
private fun BoxScope.PercentBadge(percent: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.align(Alignment.BottomEnd).padding(4.dp),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text = stringResource(R.string.library_progress_percent, percent),
            modifier = Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.labelSmall
        )
    }
}

// Top left, opposite the status badge and the selection mark.
@Composable
private fun BoxScope.FavoriteBadge(description: String?) {
    Icon(
        painter = painterResource(R.drawable.ic_favorite_filled),
        contentDescription = description,
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(4.dp)
            .size(20.dp)
            .background(MaterialTheme.colorScheme.surface, CircleShape)
            .padding(2.dp),
        tint = MaterialTheme.colorScheme.tertiary
    )
}

@Composable
private fun BoxScope.StatusBadge(icon: Int, tint: Color) {
    Icon(
        painter = painterResource(icon),
        contentDescription = null,
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(4.dp)
            .size(20.dp)
            .background(MaterialTheme.colorScheme.surface, CircleShape),
        tint = tint
    )
}

@Composable
internal fun BookList(
    entries: List<ShelfEntry>,
    selectedIds: Set<Long>,
    horizontalMargin: Dp,
    onClick: (Long) -> Unit,
    onLongClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    // A larger cover, and a line each for how far it is read and when it was last read.
    isDetailed: Boolean = false,
    continueReading: List<Book> = emptyList(),
    state: LazyListState = rememberLazyListState(),
    openBookId: Long? = null
) = BoxWithConstraints(modifier.fillMaxSize()) {
    val columns = if (maxWidth >= TWO_COLUMN_LIST_WIDTH) 2 else 1
    val sections = remember(entries) { entries.sections() }
    LazyColumn(
        state = state,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = horizontalMargin,
            end = horizontalMargin,
            top = 8.dp,
            bottom = BOTTOM_CLEARANCE
        ),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        if (continueReading.isNotEmpty()) {
            item(key = CONTINUE_READING_KEY, contentType = CONTINUE_READING_KEY) {
                ContinueReading(continueReading, onClick)
            }
        }
        for ((header, items) in sections) {
            // Stays at the top while its books go by.
            if (header != null) {
                stickyHeader(key = header.key, contentType = ShelfEntry.Header::class) {
                    GroupHeader(header, Modifier.background(MaterialTheme.colorScheme.surface))
                }
            }
            val rows = items.chunked(columns)
            itemsIndexed(rows, key = { _, row -> row.first().key }, contentType = { _, _ -> columns }) { index, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { entry ->
                        val book = entry.book
                        Box(Modifier.weight(1f)) {
                            BookListItem(
                                book = book,
                                isSelected = book.id in selectedIds,
                                isSelecting = selectedIds.isNotEmpty(),
                                isDetailed = isDetailed,
                                isCoverShared = entry.isFirst,
                                isOpen = book.id == openBookId,
                                shapes = ListItemDefaults.segmentedShapes(index, rows.size),
                                onClick = { onClick(book.id) },
                                onLongClick = { onLongClick(book.id) }
                            )
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

// The shelf as its groups, each with its heading; ungrouped, it is one group without one.
private fun List<ShelfEntry>.sections(): List<Pair<ShelfEntry.Header?, List<ShelfEntry.Item>>> {
    val sections = mutableListOf<Pair<ShelfEntry.Header?, MutableList<ShelfEntry.Item>>>()
    for (entry in this) {
        when (entry) {
            is ShelfEntry.Header -> sections += entry to mutableListOf()

            is ShelfEntry.Item -> {
                if (sections.isEmpty()) sections += null to mutableListOf()
                sections.last().second += entry
            }
        }
    }
    return sections
}

// Names a group, and how many books are in it. Said as one phrase to a screen reader.
@Composable
private fun GroupHeader(header: ShelfEntry.Header, modifier: Modifier = Modifier) {
    val name = header.name ?: stringResource(header.field.unassignedLabel())
    val description = pluralStringResource(R.plurals.library_group_books, header.count, name, header.count)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                heading()
            },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = name,
            modifier = Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = header.count.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun BookListItem(
    book: Book,
    isSelected: Boolean,
    isSelecting: Boolean,
    isDetailed: Boolean,
    isCoverShared: Boolean,
    isOpen: Boolean,
    shapes: ListItemShapes,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val cover: @Composable () -> Unit = {
        BookCover(
            book.title,
            book.coverPath,
            Modifier.width(if (isDetailed) 72.dp else 48.dp).sharedCover(book.id, isCoverShared)
        )
    }
    val author: (@Composable () -> Unit)? = if (isDetailed) {
        { BookDetailLines(book) }
    } else {
        book.author?.let { name -> { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) } }
    }
    val trailing: @Composable () -> Unit = {
        if (isSelected) {
            SelectedMark()
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (book.isFavorite) {
                    Icon(
                        painter = painterResource(R.drawable.ic_favorite_filled),
                        contentDescription = stringResource(R.string.library_book_favorite),
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                }
                // The detailed rows already say the rest in their lines.
                if (!isDetailed) {
                    Text(
                        text = book.statusLabel() ?: stringResource(R.string.library_progress_percent, book.percent()),
                        color = book.statusColor()
                    )
                }
            }
        }
    }
    val title: @Composable () -> Unit = { Text(book.title, maxLines = 2, overflow = TextOverflow.Ellipsis) }
    // A tonal container, so the rows and the gaps between them are visible on the surface.
    val colors = ListItemDefaults.segmentedColors(
        containerColor = if (isOpen) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        }
    )
    val selectLabel = stringResource(R.string.library_select_book)
    val rowModifier = Modifier.onRightClick(onLongClick)
    // A selectable row announces "not selected", so rows are only that while books are being selected.
    if (isSelecting) {
        ListItem(
            selected = isSelected,
            modifier = rowModifier,
            onClick = onClick,
            onLongClick = onLongClick,
            onLongClickLabel = selectLabel,
            leadingContent = cover,
            supportingContent = author,
            trailingContent = trailing,
            shapes = shapes,
            colors = colors,
            content = title
        )
    } else {
        ListItem(
            modifier = rowModifier,
            onClick = onClick,
            onLongClick = onLongClick,
            onLongClickLabel = selectLabel,
            leadingContent = cover,
            supportingContent = author,
            trailingContent = trailing,
            shapes = shapes,
            colors = colors,
            content = title
        )
    }
}

// The author, how far the book is read, and when it was last read.
@Composable
private fun BookDetailLines(book: Book) {
    val progress = book.locator?.title.let { chapter ->
        if (chapter == null) {
            stringResource(R.string.details_progress, book.percent())
        } else {
            stringResource(R.string.details_progress_chapter, book.percent(), chapter)
        }
    }
    val lastRead = when {
        book.isMissing -> stringResource(R.string.library_book_missing)

        book.isFinished -> stringResource(R.string.library_book_finished)

        book.lastOpenedAt == null -> stringResource(R.string.library_not_started)

        else -> stringResource(
            R.string.library_last_read,
            DateUtils.formatDateTime(
                LocalContext.current,
                book.lastOpenedAt,
                DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH
            )
        )
    }
    Column {
        book.author?.let { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        if (book.lastOpenedAt != null || book.progression > 0f) {
            Text(progress, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(lastRead, color = book.statusColor(), maxLines = 1, overflow = TextOverflow.Ellipsis)
        book.rating?.let { RatingLabel(it) }
    }
}

@Composable
private fun SelectedMark(modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(R.drawable.ic_check_circle_filled),
        contentDescription = null,
        modifier = modifier
            .size(24.dp)
            .background(MaterialTheme.colorScheme.surface, CircleShape),
        tint = MaterialTheme.colorScheme.primary
    )
}

internal fun Book.percent(): Int = (progression * 100).roundToInt()

@Composable
private fun Book.statusLabel(): String? = when {
    isMissing -> stringResource(R.string.library_book_missing)
    isFinished -> stringResource(R.string.library_book_finished)
    else -> null
}

@Composable
private fun Book.statusColor() = if (isMissing) {
    MaterialTheme.colorScheme.error
} else {
    MaterialTheme.colorScheme.onSurfaceVariant
}

@StringRes
internal fun GroupField.unassignedLabel(): Int = when (this) {
    GroupField.AUTHOR -> R.string.library_group_no_author
    GroupField.PUBLISHER -> R.string.library_group_no_publisher
    GroupField.SERIES -> R.string.library_group_no_series
    GroupField.TAGS -> R.string.library_group_no_tags
}
