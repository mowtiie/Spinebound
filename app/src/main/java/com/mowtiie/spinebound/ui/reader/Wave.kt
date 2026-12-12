package com.mowtiie.spinebound.ui.reader

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

// A squiggle from left to right along y, matching the one drawn on the page.
internal fun DrawScope.drawWave(color: Color, left: Float, right: Float, y: Float) {
    val half = 4.dp.toPx()
    val rise = 2.dp.toPx()
    val wave = Path().apply {
        moveTo(left, y)
        var x = left
        var up = true
        while (x < right) {
            val next = minOf(x + half, right)
            quadraticTo((x + next) / 2, if (up) y - rise * 2 else y + rise * 2, next, y)
            x = next
            up = !up
        }
    }
    drawPath(wave, color, style = Stroke(width = 1.5.dp.toPx()))
}
