package com.mowtiie.spinebound.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import java.io.File

// Decorative: the title is always shown as text next to the cover.
@Composable
fun BookCover(title: String, coverPath: String?, modifier: Modifier = Modifier) =
    CoverFrame(title, coverPath?.let(::File), modifier)

// Fills whatever room it is given, cropped, for a frame that sets the shape itself, as a carousel item does.
@Composable
fun BookCoverFill(title: String, coverPath: String?, modifier: Modifier = Modifier) =
    CoverFrame(title, coverPath?.let(::File), modifier, hasCoverShape = false)

// A cover from a picture the reader has just chosen, which is a content URI and not yet a file of the library's.
@Composable
fun BookCoverPicture(title: String, picture: String?, modifier: Modifier = Modifier) =
    CoverFrame(title, picture, modifier)

@Composable
private fun CoverFrame(title: String, model: Any?, modifier: Modifier, hasCoverShape: Boolean = true) {
    Box(
        modifier = modifier
            .then(
                if (hasCoverShape) {
                    // 12dp rather than the carousel's 28dp, so covers look like books.
                    Modifier.aspectRatio(2f / 3f).clip(RoundedCornerShape(12.dp))
                } else {
                    Modifier
                }
            )
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            modifier = Modifier.padding(4.dp),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Serif,
            textAlign = TextAlign.Center,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis
        )
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    }
}
