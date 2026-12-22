package com.mowtiie.spinebound.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.TextAlignment
import com.mowtiie.spinebound.ui.reader.family
import com.mowtiie.spinebound.ui.reader.ink
import com.mowtiie.spinebound.ui.reader.paper

private const val PAGE_NUMBER_ALPHA = 0.6f
private const val THUMB_ALPHA = 0.4f

// A few lines set as a book would open with the page color, font and layout chosen. Only to be looked at.
@Composable
internal fun SamplePage(settings: ReaderSettings, modifier: Modifier = Modifier) {
    // Auto takes its side from the app.
    val theme = when {
        settings.theme != ReaderTheme.AUTO -> settings.theme
        MaterialTheme.colorScheme.surface.luminance() < 0.5f -> ReaderTheme.NIGHT
        else -> ReaderTheme.DAY
    }
    val ink = theme.ink(settings)
    val style = MaterialTheme.typography.bodyLarge
    val scrolls = settings.readingMode == ReadingMode.SCROLL
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(MaterialTheme.shapes.large)
            .background(theme.paper(settings))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
            // The settings under it say the same.
            .clearAndSetSemantics {}
    ) {
        Column(
            modifier = Modifier.weight(1f).padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.settings_sample_text),
                style = style.copy(
                    fontFamily = settings.font.family() ?: FontFamily.Serif,
                    fontSize = style.fontSize * settings.fontSize,
                    lineHeight = style.fontSize * settings.fontSize * settings.lineSpacing
                ),
                color = ink,
                textAlign = if (settings.textAlignment == TextAlignment.JUSTIFIED) TextAlign.Justify else null
            )
            if (!scrolls) {
                Text(
                    text = stringResource(R.string.settings_sample_page),
                    style = MaterialTheme.typography.labelSmall,
                    color = ink.copy(alpha = PAGE_NUMBER_ALPHA)
                )
            }
        }
        // A scrolled book has a scroll bar where a paged one has a page number.
        if (scrolls) {
            Box(Modifier.fillMaxHeight().padding(top = 12.dp, bottom = 48.dp, end = 6.dp)) {
                Box(
                    Modifier.width(
                        4.dp
                    ).fillMaxHeight().background(ink.copy(alpha = THUMB_ALPHA), MaterialTheme.shapes.small)
                )
            }
        }
    }
}
