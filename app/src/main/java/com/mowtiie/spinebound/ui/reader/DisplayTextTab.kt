package com.mowtiie.spinebound.ui.reader

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.MAX_FONT_SIZE
import com.mowtiie.spinebound.domain.model.MIN_FONT_SIZE
import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderValue
import com.mowtiie.spinebound.domain.model.SettingsGroup
import com.mowtiie.spinebound.domain.model.TextAlignment
import com.mowtiie.spinebound.ui.components.Tooltip
import com.mowtiie.spinebound.ui.theme.LocalProgressTrack
import kotlin.math.roundToInt

private val FONT_SIZE_STEPS = ((MAX_FONT_SIZE - MIN_FONT_SIZE) / FONT_SIZE_STEP).roundToInt() - 1

private val SPACING_FIELDS =
    listOf(ReaderValue.LINE_SPACING, ReaderValue.LETTER_SPACING, ReaderValue.PARAGRAPH_SPACING)
private val SHAPE_FIELDS = listOf(ReaderValue.FONT_WEIGHT, ReaderValue.PARAGRAPH_INDENT)

@Composable
internal fun TextTab(settings: ReaderSettings, actions: DisplayActions) {
    var isTyping by rememberSaveable { mutableStateOf(false) }
    TabColumn(actions) {
        GroupHeading(R.string.display_size_and_font, settings, SettingsGroup.FONT, actions)
        FontSize(settings.fontSize, actions.onFontSizeChanged)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReaderFont.entries.forEach { font ->
                FilterChip(
                    selected = font == settings.font,
                    onClick = { actions.onFontSelected(font) },
                    label = { Text(stringResource(font.label())) }
                )
            }
        }

        SectionDivider()
        GroupHeading(R.string.display_spacing, settings, SettingsGroup.SPACING, actions) {
            TypingButton(isTyping) { isTyping = it }
        }
        ConnectedButtons(TextAlignment.entries, settings.textAlignment, actions.onAlignmentSelected) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(painterResource(it.icon()), contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(it.label()))
            }
        }
        ValueFields(SPACING_FIELDS, settings, isTyping, actions.onValueChanged)
        ValueFields(SHAPE_FIELDS, settings, isTyping, actions.onValueChanged)

        SwitchRow(R.string.display_hyphenation, settings.isHyphenated, actions.onHyphenationChanged)
        SwitchRow(R.string.display_publisher_styles, settings.publisherStyles, actions.onPublisherStylesChanged)
    }
}

// Two characters that must stay on one line, even where they outgrow the button.
@Composable
private fun Symbol(@StringRes text: Int, style: TextStyle) {
    Text(stringResource(text), style = style, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FontSize(size: Float, onChanged: (Float) -> Unit) {
    val sliderState = rememberSliderState(
        value = size,
        steps = FONT_SIZE_STEPS,
        trackRange = MIN_FONT_SIZE..MAX_FONT_SIZE
    )
    LaunchedEffect(size) { sliderState.value = size }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val smaller = stringResource(R.string.display_font_smaller)
        Tooltip(smaller) {
            IconButton(
                onClick = { onChanged(size - FONT_SIZE_STEP) },
                enabled = size > MIN_FONT_SIZE,
                modifier = Modifier.semantics { contentDescription = smaller }
            ) {
                Symbol(R.string.display_font_smaller_symbol, MaterialTheme.typography.titleSmall)
            }
        }
        val description = stringResource(R.string.display_font_size)
        Slider(
            colors = SliderDefaults.colors(
                activeTickColor = LocalProgressTrack.current,
                inactiveTrackColor = LocalProgressTrack.current
            ),
            state = sliderState,
            onValueChange = {
                sliderState.value = it
                onChanged(it)
            },
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = description }
        )
        val larger = stringResource(R.string.display_font_larger)
        Tooltip(larger) {
            IconButton(
                onClick = { onChanged(size + FONT_SIZE_STEP) },
                enabled = size < MAX_FONT_SIZE,
                modifier = Modifier.semantics { contentDescription = larger }
            ) {
                Symbol(R.string.display_font_larger_symbol, MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@StringRes
private fun ReaderFont.label(): Int = when (this) {
    ReaderFont.PUBLISHER_DEFAULT -> R.string.display_font_publisher
    ReaderFont.SERIF -> R.string.display_font_serif
    ReaderFont.SANS_SERIF -> R.string.display_font_sans_serif
}

@StringRes
private fun TextAlignment.label(): Int = when (this) {
    TextAlignment.START -> R.string.display_alignment_start
    TextAlignment.JUSTIFIED -> R.string.display_alignment_justified
}

@DrawableRes
private fun TextAlignment.icon(): Int = when (this) {
    TextAlignment.START -> R.drawable.ic_format_align_left
    TextAlignment.JUSTIFIED -> R.drawable.ic_format_align_justify
}
