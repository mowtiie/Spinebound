package com.mowtiie.spinebound.ui.reader

import androidx.annotation.StringRes
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollField
import androidx.compose.material3.ScrollFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberScrollFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderValue
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import java.text.NumberFormat
import java.text.ParsePosition
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

// Told while a finger is on a scroll field. The sheet takes upward drags before anything inside it can, so it has to
// stop listening for as long, or dragging a field would pull the sheet instead.
internal val LocalWheelTouch = staticCompositionLocalOf<(Boolean) -> Unit> { {} }

// Opens the sheet fully, for what a half-open one would hide: a box under the keyboard, the color editor.
internal val LocalExpandSheet = staticCompositionLocalOf<() -> Unit> { {} }

private fun Modifier.onTouched(onChanged: (Boolean) -> Unit): Modifier = pointerInput(onChanged) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        onChanged(true)
        try {
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
            } while (event.changes.any { it.pressed })
        } finally {
            onChanged(false)
        }
    }
}

// Swaps a group's scroll fields for boxes to type in.
@Composable
internal fun TypingButton(isTyping: Boolean, onChanged: (Boolean) -> Unit) {
    TooltipIconButton(
        icon = R.drawable.ic_keyboard,
        label = stringResource(if (isTyping) R.string.display_scroll_values else R.string.display_type_values),
        onClick = { onChanged(!isTyping) }
    )
}

// Side by side, two to a row once a large font needs the room. Plain rows: a FlowRow measures the intrinsic width
// of weighted children, which a scroll field, being a pager, cannot answer.
@Composable
internal fun ValueFields(
    values: List<ReaderValue>,
    settings: ReaderSettings,
    isTyping: Boolean,
    onChanged: (ReaderValue, Float) -> Unit
) {
    val perRow = if (LocalDensity.current.fontScale > LARGE_FONT_SCALE) 2 else values.size
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        values.chunked(perRow).forEach { row ->
            // Level along the bottom, where one label wraps and its neighbor's does not.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                row.forEach { value ->
                    LabeledField(value, settings[value], isTyping, Modifier.weight(1f)) { onChanged(value, it) }
                }
                // Keeps a field left over as wide as the ones above it.
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun LabeledField(
    value: ReaderValue,
    number: Float,
    isTyping: Boolean,
    modifier: Modifier = Modifier,
    onChanged: (Float) -> Unit
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // A box to type in carries its own label, which a screen reader reads with what is in it.
        if (isTyping) {
            TypedField(value, number, onChanged)
        } else {
            Text(
                text = stringResource(value.label()),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            WheelField(value, number, onChanged)
        }
    }
}

@Composable
private fun WheelField(value: ReaderValue, number: Float, onChanged: (Float) -> Unit) {
    val index = value.indexOf(number)
    val state = rememberScrollFieldState(value.count, index)
    val currentIndex by rememberUpdatedState(index)
    val currentOnChanged by rememberUpdatedState(onChanged)
    // A reset, or anything else that changes the number, turns the wheel to it.
    LaunchedEffect(index) {
        if (state.selectedOption != index) state.selectedOption = index
    }
    // Only where the wheel comes to rest is applied, or the book would be laid out again at every step.
    LaunchedEffect(state) {
        snapshotFlow { state.selectedOption.takeUnless { state.isScrollInProgress } }
            .filterNotNull()
            .distinctUntilChanged()
            .drop(1)
            .map { it to value.valueAt(it) }
            .collect { (rested, picked) -> if (rested != currentIndex) currentOnChanged(picked) }
    }
    val labels = List(value.count) { display(value, value.valueAt(it)) }
    ScrollField(
        state = state,
        contentDescription = stringResource(
            R.string.display_field_range,
            stringResource(value.label()),
            labels.first(),
            labels.last()
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(ScrollFieldDefaults.ScrollFieldHeight)
            .onTouched(LocalWheelTouch.current),
        fieldAccessibilityDescription = { labels[it] },
        field = { option, selected, _ ->
            Text(
                text = labels[option],
                style = if (selected) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                maxLines = 1
            )
        }
    )
}

@Composable
private fun TypedField(value: ReaderValue, number: Float, onChanged: (Float) -> Unit) {
    var text by remember(number) { mutableStateOf(digits(value, number)) }
    var isEdited by remember(number) { mutableStateOf(false) }
    val currentOnChanged by rememberUpdatedState(onChanged)

    fun commit() {
        if (!isEdited) return
        isEdited = false
        val typed = parse(text)
        if (typed != null) currentOnChanged(value.snap(typed / value.shownScale()))
        // What was typed may have been out of range, or between two steps.
        text = digits(value, if (typed != null) value.snap(typed / value.shownScale()) else number)
    }

    // A lambda, not ::commit: references to a local function compare as equal, so the first one would be kept.
    val currentCommit by rememberUpdatedState<() -> Unit>({ commit() })
    // Turning the fields back into wheels, or changing tabs, keeps what was typed.
    DisposableEffect(Unit) { onDispose { currentCommit() } }
    val focusManager = LocalFocusManager.current
    val expandSheet = LocalExpandSheet.current
    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it
            isEdited = true
        },
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { if (it.isFocused) expandSheet() else commit() },
        label = { Text(stringResource(value.label())) },
        textStyle = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
    )
}

// Letter spacing is read as a percentage.
private fun ReaderValue.shownScale(): Float = if (this == ReaderValue.LETTER_SPACING) 100f else 1f

private fun ReaderValue.decimals(): Int = when (this) {
    ReaderValue.LINE_SPACING,
    ReaderValue.PARAGRAPH_SPACING,
    ReaderValue.PARAGRAPH_INDENT,
    ReaderValue.SIDE_MARGIN -> 1

    ReaderValue.LETTER_SPACING,
    ReaderValue.FONT_WEIGHT,
    ReaderValue.VERTICAL_MARGIN -> 0
}

private fun digits(value: ReaderValue, number: Float): String = NumberFormat.getNumberInstance().apply {
    minimumFractionDigits = value.decimals()
    maximumFractionDigits = value.decimals()
}.format(number * value.shownScale())

// Takes a point as well as the locale's own decimal mark.
private fun parse(text: String): Float? {
    val trimmed = text.trim()
    trimmed.toFloatOrNull()?.let { return it }
    val position = ParsePosition(0)
    // Without grouping, or "1,5" typed where the mark is a point would read as fifteen.
    val format = NumberFormat.getNumberInstance().apply { isGroupingUsed = false }
    val number = format.parse(trimmed, position)
    return number?.toFloat()?.takeIf { position.index == trimmed.length }
}

// Zero paragraph spacing or indent leaves the book's own.
@Composable
private fun display(value: ReaderValue, number: Float): String {
    val leavesBook = value == ReaderValue.PARAGRAPH_SPACING || value == ReaderValue.PARAGRAPH_INDENT
    return if (leavesBook && number == 0f) stringResource(R.string.display_value_auto) else digits(value, number)
}

@StringRes
private fun ReaderValue.label(): Int = when (this) {
    ReaderValue.LINE_SPACING -> R.string.display_line
    ReaderValue.LETTER_SPACING -> R.string.display_letter
    ReaderValue.PARAGRAPH_SPACING -> R.string.display_paragraph
    ReaderValue.FONT_WEIGHT -> R.string.display_weight
    ReaderValue.PARAGRAPH_INDENT -> R.string.display_indent
    ReaderValue.SIDE_MARGIN -> R.string.display_margin_sides
    ReaderValue.VERTICAL_MARGIN -> R.string.display_margin_vertical
}
