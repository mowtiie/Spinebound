package com.mowtiie.spinebound.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.carousel.HorizontalUncontainedCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.ui.components.BookCover
import com.mowtiie.spinebound.ui.theme.LocalProgressTrack

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ContinueReading(
    books: List<Book>,
    onClick: (Long) -> Unit,
    onShowAllClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.library_continue_reading),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium
            )
            // Carousels on a scrolling page need another way to reach every item.
            TextButton(onClick = onShowAllClick) { Text(stringResource(R.string.library_show_all)) }
        }
        HorizontalUncontainedCarousel(
            state = rememberCarouselState { books.size },
            itemWidth = 120.dp,
            itemSpacing = 8.dp
        ) { index ->
            // The list can shrink before the carousel's item count catches up.
            val book = books.getOrNull(index) ?: return@HorizontalUncontainedCarousel
            Column(
                // Read as one: the cover says nothing itself, so the title is heard once.
                modifier = Modifier.clickable { onClick(book.id) },
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                BookCover(book.title, book.coverPath, Modifier.fillMaxWidth())
                LinearProgressIndicator(progress = {
                    book.progression
                }, modifier = Modifier.fillMaxWidth(), trackColor = LocalProgressTrack.current)
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
