package com.mowtiie.spinebound.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource

enum class TooltipIconButtonStyle { STANDARD, FILLED_TONAL }

// An icon-only button names itself in a tooltip on long press or hover, with the same words a screen reader
// says.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TooltipIconButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: TooltipIconButtonStyle = TooltipIconButtonStyle.STANDARD,
    colors: IconButtonColors = when (style) {
        TooltipIconButtonStyle.STANDARD -> IconButtonDefaults.iconButtonColors()
        TooltipIconButtonStyle.FILLED_TONAL -> IconButtonDefaults.filledTonalIconButtonColors()
    }
) {
    Tooltip(label, modifier) {
        val glyph: @Composable () -> Unit = { Icon(painterResource(icon), contentDescription = label) }
        when (style) {
            TooltipIconButtonStyle.STANDARD -> IconButton(onClick, enabled = enabled, colors = colors, content = glyph)

            TooltipIconButtonStyle.FILLED_TONAL ->
                FilledTonalIconButton(onClick, enabled = enabled, colors = colors, content = glyph)
        }
    }
}

// For buttons that are not plain icon buttons, such as toggle buttons.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Tooltip(label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
        modifier = modifier,
        content = content
    )
}
