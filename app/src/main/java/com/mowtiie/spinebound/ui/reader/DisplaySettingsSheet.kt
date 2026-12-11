package com.mowtiie.spinebound.ui.reader

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.MAX_FONT_SIZE
import com.mowtiie.spinebound.domain.model.MIN_FONT_SIZE
import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.SpacingPreset
import com.mowtiie.spinebound.domain.model.TextAlignment
import com.mowtiie.spinebound.ui.components.Tooltip
import com.mowtiie.spinebound.ui.theme.LocalProgressTrack
import kotlin.math.roundToInt

private const val LARGE_FONT_SCALE = 1.3f

private val FONT_SIZE_STEPS = ((MAX_FONT_SIZE - MIN_FONT_SIZE) / FONT_SIZE_STEP).roundToInt() - 1

@Composable
internal fun DisplaySettings(settings: ReaderSettings, actions: DisplayActions, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionTitle(R.string.display_theme)
        ConnectedButtons(ReaderTheme.entries, settings.theme, actions.onThemeSelected) {
            Text(stringResource(it.label()))
        }

        SectionDivider()
        SectionTitle(R.string.display_font_size)
        FontSize(settings.fontSize, actions.onFontSizeChanged)

        SectionTitle(R.string.display_font)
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
        SectionTitle(R.string.display_line_spacing)
        ConnectedButtons(SpacingPreset.entries, settings.lineSpacing, actions.onLineSpacingSelected) {
            Text(stringResource(it.label()))
        }

        SectionTitle(R.string.display_margins)
        ConnectedButtons(SpacingPreset.entries, settings.pageMargins, actions.onPageMarginsSelected) {
            Text(stringResource(it.label()))
        }

        SectionTitle(R.string.display_alignment)
        ConnectedButtons(TextAlignment.entries, settings.textAlignment, actions.onAlignmentSelected) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(painterResource(it.icon()), contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(it.label()))
            }
        }

        SectionDivider()
        SectionTitle(R.string.display_layout)
        ConnectedButtons(ReadingMode.entries, settings.readingMode, actions.onReadingModeSelected) {
            Text(stringResource(it.label()))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = settings.publisherStyles,
                    role = Role.Switch,
                    onValueChange = actions.onPublisherStylesChanged
                )
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.display_publisher_styles), Modifier.weight(1f).padding(end = 16.dp))
            Switch(checked = settings.publisherStyles, onCheckedChange = null)
        }

        TextButton(onClick = actions.onReset, modifier = Modifier.align(Alignment.End)) {
            Text(stringResource(R.string.display_reset))
        }
    }
}

// Two characters that must stay on one line, even where they outgrow the button.
@Composable
private fun Symbol(@StringRes text: Int, style: TextStyle) {
    Text(stringResource(text), style = style, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
}

@Composable
private fun SectionTitle(@StringRes title: Int) {
    Text(
        text = stringResource(title),
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

// Connected button group: segmented buttons are deprecated in Expressive.
@Composable
private fun <T> ConnectedButtons(
    options: List<T>,
    selected: T,
    onSelected: (T) -> Unit,
    // For options shown only as icons, which need their name in a tooltip.
    tooltip: (@Composable (T) -> String)? = null,
    label: @Composable (T) -> Unit
) {
    // With a large font the words no longer fit side by side, and would break apart.
    val isLargeFont = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    FlowRow(
        maxItemsInEachRow = if (isLargeFont) 2 else Int.MAX_VALUE,
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        options.forEachIndexed { index, option ->
            val button: @Composable (Modifier) -> Unit = { modifier ->
                ToggleButton(
                    checked = option == selected,
                    onCheckedChange = { onSelected(option) },
                    modifier = modifier.semantics { role = Role.RadioButton },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    }
                ) {
                    label(option)
                }
            }
            val name = tooltip?.invoke(option)
            if (name == null) {
                button(Modifier.weight(1f))
            } else {
                Tooltip(name, Modifier.weight(1f)) { button(Modifier.fillMaxWidth()) }
            }
        }
    }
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
private fun ReaderTheme.label(): Int = when (this) {
    ReaderTheme.AUTO -> R.string.display_theme_auto
    ReaderTheme.DAY -> R.string.display_theme_day
    ReaderTheme.SEPIA -> R.string.display_theme_sepia
    ReaderTheme.NIGHT -> R.string.display_theme_night
}

@StringRes
private fun ReaderFont.label(): Int = when (this) {
    ReaderFont.PUBLISHER_DEFAULT -> R.string.display_font_publisher
    ReaderFont.SERIF -> R.string.display_font_serif
    ReaderFont.SANS_SERIF -> R.string.display_font_sans_serif
}

@StringRes
private fun SpacingPreset.label(): Int = when (this) {
    SpacingPreset.COMPACT -> R.string.display_compact
    SpacingPreset.NORMAL -> R.string.display_normal
    SpacingPreset.RELAXED -> R.string.display_relaxed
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

@StringRes
private fun ReadingMode.label(): Int = when (this) {
    ReadingMode.PAGINATED -> R.string.display_paginated
    ReadingMode.SCROLL -> R.string.display_scroll
}
