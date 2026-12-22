package com.mowtiie.spinebound.ui.reader

import android.graphics.Color.colorToHSV
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import java.util.Locale

private enum class ColorPart(@param:StringRes val label: Int) {
    TEXT(R.string.display_color_text),
    BACKGROUND(R.string.display_color_background)
}

// The colors of the built-in pages and looks.
private val PRESETS = listOf(
    0xFF121212,
    0xFF3A2F26,
    0xFFB8B0A4,
    0xFFFFFFFF,
    0xFFF3E9D2,
    0xFF1E252E,
    0xFF000000
).map { it.toInt() }

private const val MAX_HUE = 360f

private data class Hsv(val hue: Float, val saturation: Float, val value: Float) {
    fun toArgb(): Int = Color.hsv(hue, saturation, value).toArgb()
}

private fun hsvOf(color: Int): Hsv {
    val parts = FloatArray(3)
    colorToHSV(color, parts)
    return Hsv(parts[0], parts[1], parts[2])
}

private fun hexOf(color: Int): String = String.format(Locale.ROOT, "#%06X", color and 0xFFFFFF)

private fun parseHex(text: String): Int? {
    val digits = text.trim().removePrefix("#")
    if (digits.length != 6 || digits.any { it.digitToIntOrNull(16) == null }) return null
    return 0xFF000000.toInt() or digits.toInt(16)
}

@Composable
internal fun ColorEditor(textColor: Int, pageColor: Int, onChanged: (textColor: Int, pageColor: Int) -> Unit) {
    var part by rememberSaveable { mutableStateOf(ColorPart.TEXT) }
    val color = if (part == ColorPart.TEXT) textColor else pageColor
    fun pick(picked: Int) = if (part == ColorPart.TEXT) onChanged(picked, pageColor) else onChanged(textColor, picked)

    // Kept apart from the color, which forgets the hue of a gray and the saturation of a black.
    var hsv by remember(part) { mutableStateOf(hsvOf(color)) }
    LaunchedEffect(part, color) { if (hsv.toArgb() != color) hsv = hsvOf(color) }
    val shown = hsv.toArgb()
    val shownText = if (part == ColorPart.TEXT) shown else textColor
    val shownPage = if (part == ColorPart.BACKGROUND) shown else pageColor

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ConnectedButtons(ColorPart.entries, part, { part = it }) { Text(stringResource(it.label)) }
        Text(
            text = stringResource(R.string.display_color_sample),
            color = Color(shownText),
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(Color(shownPage))
                .padding(16.dp)
        )
        Contrast(contrast(shownText, shownPage))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            PRESETS.forEach { Preset(it, isSelected = it == color) { pick(it) } }
        }
        Channel(
            label = R.string.display_color_hue,
            value = hsv.hue / MAX_HUE,
            colors = (0..6).map { Color.hsv(it * 60f, 1f, 1f) },
            onChanged = { hsv = hsv.copy(hue = it * MAX_HUE) },
            onFinished = { pick(hsv.toArgb()) }
        )
        Channel(
            label = R.string.display_color_saturation,
            value = hsv.saturation,
            colors = listOf(Color.hsv(hsv.hue, 0f, hsv.value), Color.hsv(hsv.hue, 1f, hsv.value)),
            onChanged = { hsv = hsv.copy(saturation = it) },
            onFinished = { pick(hsv.toArgb()) }
        )
        Channel(
            label = R.string.display_color_brightness,
            value = hsv.value,
            colors = listOf(Color.Black, Color.hsv(hsv.hue, hsv.saturation, 1f)),
            onChanged = { hsv = hsv.copy(value = it) },
            onFinished = { pick(hsv.toArgb()) }
        )
        HexField(shown, ::pick)
    }
}

@Composable
private fun Contrast(ratio: Float) {
    val isLow = ratio < READABLE_CONTRAST
    Text(
        // Cut, not rounded, so that a ratio just short of enough never reads as enough.
        text = stringResource(
            if (isLow) R.string.display_contrast_low else R.string.display_contrast,
            (ratio * 10).toInt() / 10f
        ),
        style = MaterialTheme.typography.bodyMedium,
        color = if (isLow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun Preset(color: Int, isSelected: Boolean, onClick: () -> Unit) {
    val description = stringResource(R.string.display_color_preset, hexOf(color))
    Box(
        modifier = Modifier
            .size(48.dp)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color(color))
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (isSelected) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = if (isDark(color)) Color.White else Color.Black
                )
            }
        }
    }
}

// A slider over the colors it moves through.
@Composable
private fun Channel(
    @StringRes label: Int,
    value: Float,
    colors: List<Color>,
    onChanged: (Float) -> Unit,
    onFinished: () -> Unit
) {
    val name = stringResource(label)
    val state = rememberSliderState(value = value)
    LaunchedEffect(value) { state.value = value }
    val track: @Composable (Modifier) -> Unit = { modifier ->
        Slider(
            state = state,
            onValueChange = {
                state.value = it
                onChanged(it)
            },
            onValueChangeFinished = onFinished,
            modifier = modifier.semantics { contentDescription = name },
            track = {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(colors))
                )
            }
        )
    }
    // With a large font the name has no room beside its slider.
    if (LocalDensity.current.fontScale > LARGE_FONT_SCALE) {
        Column {
            Text(name, style = MaterialTheme.typography.labelLarge)
            track(Modifier.fillMaxWidth())
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(name, Modifier.width(88.dp), style = MaterialTheme.typography.labelLarge)
            track(Modifier.weight(1f))
        }
    }
}

@Composable
private fun HexField(color: Int, onPicked: (Int) -> Unit) {
    var text by remember(color) { mutableStateOf(hexOf(color)) }
    val expandSheet = LocalExpandSheet.current

    // Anything that is not a color goes back to the one in use.
    fun commit() {
        val typed = parseHex(text)
        if (typed == null || typed == color) text = hexOf(color) else onPicked(typed)
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it.take(7) },
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { if (it.isFocused) expandSheet() else commit() },
        label = { Text(stringResource(R.string.display_color_hex)) },
        isError = parseHex(text) == null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(onDone = { commit() })
    )
}
