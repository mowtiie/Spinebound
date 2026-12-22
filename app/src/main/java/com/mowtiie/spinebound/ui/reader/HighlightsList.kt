package com.mowtiie.spinebound.ui.reader

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.Highlight
import com.mowtiie.spinebound.domain.model.HighlightStyle
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

@Composable
internal fun HighlightsList(
    highlights: List<Highlight>,
    bottomSpace: Dp,
    onSelected: (Highlight) -> Unit,
    onDelete: (Highlight) -> Unit,
    // The list is narrowed by a search, so having none shown does not mean there are none.
    isFiltered: Boolean = false
) {
    if (highlights.isEmpty()) {
        if (isFiltered) NoMatches(R.string.reader_highlights_no_match, bottomSpace) else NoHighlights(bottomSpace)
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = listPadding(bottomSpace),
        verticalArrangement = Arrangement.spacedBy(ROW_GAP)
    ) {
        items(highlights, key = { it.id }) { highlight ->
            HighlightRow(highlight, onSelected, onDelete, Modifier.animateItem())
        }
    }
}

// A passage with its color, the reader's note under it, and how far into the book it is.
@Composable
internal fun HighlightRow(
    highlight: Highlight,
    onSelected: (Highlight) -> Unit,
    onDelete: (Highlight) -> Unit,
    modifier: Modifier = Modifier
) {
    val details = stringResource(
        R.string.reader_bookmark_details,
        (highlight.progression * 100).roundToInt(),
        DateFormat.getDateInstance().format(Date(highlight.createdAt))
    )
    ListItem(
        onClick = { onSelected(highlight) },
        modifier = modifier
            .padding(horizontal = LIST_MARGIN)
            .clip(MaterialTheme.shapes.large),
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        overlineContent = { Text(details) },
        leadingContent = {
            val description = penDescription(highlight)
            Column(
                modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = description },
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                PenMark(highlight.style, highlight.color.color())
            }
        },
        supportingContent = highlight.note?.let { note ->
            {
                Text(
                    text = note,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        trailingContent = {
            TooltipIconButton(
                R.drawable.ic_delete,
                stringResource(R.string.reader_highlight_delete_named, highlight.text),
                onClick = { onDelete(highlight) }
            )
        }
    ) {
        Text(text = highlight.text, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

// What the pen looks like, for a screen reader.
@Composable
internal fun penDescription(highlight: Highlight): String {
    val colorName = stringResource(highlight.color.label())
    return when (highlight.style) {
        HighlightStyle.HIGHLIGHT -> colorName
        HighlightStyle.UNDERLINE -> stringResource(R.string.reader_highlight_underlined, colorName)
        HighlightStyle.STRIKETHROUGH -> stringResource(R.string.reader_highlight_struck, colorName)
        HighlightStyle.SQUIGGLY -> stringResource(R.string.reader_highlight_squiggled, colorName)
    }
}

// The pen in small: its color as a dot, with the line it draws where it draws one.
@Composable
private fun PenMark(style: HighlightStyle, color: Color) {
    val strike = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.size(width = 16.dp, height = 22.dp)) {
        val radius = size.width / 2
        drawCircle(color, radius, center = Offset(radius, radius))
        val below = size.width + 3.dp.toPx()
        when (style) {
            HighlightStyle.HIGHLIGHT -> Unit

            HighlightStyle.UNDERLINE ->
                drawLine(color, Offset(0f, below), Offset(size.width, below), 2.dp.toPx())

            // Through the dot, in the text's ink so that it shows on the color.
            HighlightStyle.STRIKETHROUGH ->
                drawLine(strike, Offset(0f, radius), Offset(size.width, radius), 2.dp.toPx())

            HighlightStyle.SQUIGGLY -> drawWave(color, 0f, size.width, below)
        }
    }
}

@Composable
private fun NoHighlights(bottomSpace: Dp) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = bottomSpace)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_ink_highlighter),
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Text(stringResource(R.string.reader_highlights_empty), style = MaterialTheme.typography.titleMedium)
        Text(
            text = stringResource(R.string.reader_highlights_empty_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
