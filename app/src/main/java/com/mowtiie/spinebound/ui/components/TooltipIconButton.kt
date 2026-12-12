package com.mowtiie.spinebound.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.PopupPositionProvider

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
        positionProvider = rememberAboveOrBelow(),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
        modifier = modifier,
        content = content
    )
}

// Above, unless that would cover the status bar, as it would for a button in a top app bar.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun rememberAboveOrBelow(): PopupPositionProvider {
    val above = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above)
    val below = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below)
    val statusBar = WindowInsets.statusBars.getTop(LocalDensity.current)
    return remember(above, below, statusBar) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ): IntOffset {
                val provider = if (anchorBounds.top - popupContentSize.height >= statusBar) above else below
                return provider.calculatePosition(anchorBounds, windowSize, layoutDirection, popupContentSize)
            }
        }
    }
}
