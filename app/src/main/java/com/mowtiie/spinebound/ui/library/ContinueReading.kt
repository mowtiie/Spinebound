package com.mowtiie.spinebound.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.ui.components.BookCoverFill
import com.mowtiie.spinebound.ui.theme.LocalProgressTrack
import kotlin.math.roundToInt

private val CAROUSEL_HEIGHT = 216.dp
private val CAROUSEL_ITEM_WIDTH = 144.dp

// The books being read, as a row above the shelf. Tapping one reads it.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ContinueReading(books: List<Book>, onClick: (Long) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.library_continue_reading),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        HorizontalMultiBrowseCarousel(
            state = rememberCarouselState { books.size },
            preferredItemWidth = CAROUSEL_ITEM_WIDTH,
            modifier = Modifier
                .fillMaxWidth()
                .height(CAROUSEL_HEIGHT),
            itemSpacing = 8.dp
        ) { index ->
            val book = books[index]
            val percent = (book.progression * 100).roundToInt()
            val description = listOfNotNull(
                book.title,
                book.author,
                stringResource(R.string.library_continue_progress, percent)
            ).joinToString(", ")
            Box(
                modifier = Modifier
                    .height(CAROUSEL_HEIGHT)
                    // 12dp as every cover has, not the carousel's own 28dp.
                    .maskClip(RoundedCornerShape(12.dp))
                    .semantics { contentDescription = description }
                    .clickable { onClick(book.id) }
            ) {
                BookCoverFill(book.title, book.coverPath, Modifier.matchParentSize())
                LinearProgressIndicator(
                    progress = { book.progression },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    trackColor = LocalProgressTrack.current
                )
            }
        }
        // Sets the row apart from the shelf under it.
        HorizontalDivider(Modifier.padding(top = 8.dp))
    }
}
