package com.mowtiie.spinebound.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Precision
import java.io.File

// The cover is decoded this small and stretched, which blurs it on every Android version; blur() alone does
// nothing before Android 12.
private const val BACKDROP_PIXELS = 24

// Enough surface over the picture for text on it to stay readable whatever the cover's colors.
private const val SCRIM_ALPHA = 0.78f

// A soft wash of a book's cover to set its details against. Plain color when there is no cover.
@Composable
fun CoverBackdrop(coverPath: String?, modifier: Modifier = Modifier) {
    val surface = MaterialTheme.colorScheme.surface
    Box(
        modifier
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clearAndSetSemantics {}
    ) {
        if (coverPath != null) {
            val context = LocalContext.current
            val request = remember(context, coverPath) {
                ImageRequest.Builder(context)
                    .data(File(coverPath))
                    .size(BACKDROP_PIXELS)
                    .precision(Precision.EXACT)
                    // Its own entry, or the full-size cover already loaded would be used.
                    .memoryCacheKey("backdrop:$coverPath")
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().blur(24.dp),
                contentScale = ContentScale.Crop
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(surface.copy(alpha = SCRIM_ALPHA), surface)))
        )
    }
}
