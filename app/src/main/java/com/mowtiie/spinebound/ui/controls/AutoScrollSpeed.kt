package com.mowtiie.spinebound.ui.controls

import android.animation.ValueAnimator
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.AUTO_SCROLL_DP_PER_STEP
import com.mowtiie.spinebound.domain.model.AUTO_SCROLL_SPEEDS
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.TextAlignment
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.components.rememberTouchExploration
import com.mowtiie.spinebound.ui.reader.family
import com.mowtiie.spinebound.ui.reader.ink
import com.mowtiie.spinebound.ui.reader.paper
import com.mowtiie.spinebound.ui.theme.LocalProgressTrack
import kotlin.math.roundToInt

private const val SAMPLE_LINES = 4
private const val NANOS_PER_SECOND = 1_000_000_000f

// A sample moving at the speed chosen, over a slider with one stop for each.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AutoScrollSpeed(speed: Int, reader: ReaderSettings, onSelected: (Int) -> Unit) {
    val first = AUTO_SCROLL_SPEEDS.first
    val last = AUTO_SCROLL_SPEEDS.last
    val slider = rememberSliderState(
        value = speed.toFloat(),
        steps = AUTO_SCROLL_SPEEDS.count() - 2,
        trackRange = first.toFloat()..last.toFloat()
    )
    LaunchedEffect(speed) { slider.value = speed.toFloat() }
    // Follows the thumb while it is dragged; only where it is let go is saved.
    val shown = slider.value.roundToInt()
    val title = stringResource(R.string.controls_auto_scroll_speed)
    val value = stringResource(R.string.auto_scroll_speed_value, shown)
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(value, style = MaterialTheme.typography.labelLarge)
    }
    AutoScrollSample(shown, reader)
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TooltipIconButton(
            icon = R.drawable.ic_remove,
            label = stringResource(R.string.auto_scroll_slower),
            onClick = { onSelected(speed - 1) },
            enabled = speed > first
        )
        Slider(
            state = slider,
            onValueChange = { slider.value = it },
            onValueChangeFinished = { onSelected(slider.value.roundToInt()) },
            colors = SliderDefaults.colors(
                activeTickColor = LocalProgressTrack.current,
                inactiveTrackColor = LocalProgressTrack.current
            ),
            modifier = Modifier
                .weight(1f)
                .semantics {
                    contentDescription = title
                    stateDescription = value
                }
        )
        TooltipIconButton(
            icon = R.drawable.ic_add,
            label = stringResource(R.string.auto_scroll_faster),
            onClick = { onSelected(speed + 1) },
            enabled = speed < last
        )
    }
}

// A few lines in the reader's colors and font, going round at the pace the page would. Only to be looked at.
@Composable
private fun AutoScrollSample(speed: Int, settings: ReaderSettings) {
    val density = LocalDensity.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val isScreenReaderOn = rememberTouchExploration()
    val currentSpeed by rememberUpdatedState(speed)
    // In pixels. Read only when the text is drawn, so that moving it does not recompose.
    val travelled = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(lifecycle, isScreenReaderOn, density) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            // Still where animations are removed, and under a screen reader, as there is no auto-scroll then.
            if (isScreenReaderOn || !ValueAnimator.areAnimatorsEnabled()) return@repeatOnLifecycle
            var before = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val pixelsPerSecond = currentSpeed * AUTO_SCROLL_DP_PER_STEP * density.density
                travelled.floatValue += pixelsPerSecond * (now - before) / NANOS_PER_SECOND
                before = now
            }
        }
    }

    // Auto takes its side from the app.
    val theme = when {
        settings.theme != ReaderTheme.AUTO -> settings.theme
        MaterialTheme.colorScheme.surface.luminance() < 0.5f -> ReaderTheme.NIGHT
        else -> ReaderTheme.DAY
    }
    val base = MaterialTheme.typography.bodyLarge
    val style = base.copy(
        fontFamily = settings.font.family() ?: FontFamily.Serif,
        fontSize = base.fontSize * settings.fontSize,
        lineHeight = base.fontSize * settings.fontSize * settings.lineSpacing
    )
    val height = with(density) { (style.lineHeight * SAMPLE_LINES).toDp() }
    val text = stringResource(R.string.controls_auto_scroll_sample)
    Layout(
        // Twice, so that the start follows the end.
        content = {
            repeat(2) {
                Text(
                    text = text,
                    style = style,
                    color = theme.ink(settings),
                    textAlign = if (settings.textAlignment == TextAlignment.JUSTIFIED) TextAlign.Justify else null
                )
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(height + 32.dp)
            .clip(MaterialTheme.shapes.large)
            .background(theme.paper(settings))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .clipToBounds()
            // The speed is said by the slider.
            .clearAndSetSemantics {}
    ) { measurables, constraints ->
        val pages = measurables.map { it.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)) }
        val gap = 16.dp.roundToPx()
        val length = pages.first().height + gap
        layout(constraints.maxWidth, constraints.maxHeight) {
            pages.forEachIndexed { index, page ->
                page.placeWithLayer(0, index * length) { translationY = -(travelled.floatValue % length) }
            }
        }
    }
}
