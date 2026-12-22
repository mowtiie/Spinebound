package com.mowtiie.spinebound.ui.reader

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

// WCAG's least contrast for body text.
const val READABLE_CONTRAST = 4.5f

private fun channel(value: Int): Float {
    val part = (value and 0xFF) / 255f
    return if (part <= 0.03928f) part / 12.92f else ((part + 0.055f) / 1.055f).pow(2.4f)
}

private fun luminance(color: Int): Float =
    0.2126f * channel(color shr 16) + 0.7152f * channel(color shr 8) + 0.0722f * channel(color)

// Whether light text stands out on the color better than dark.
fun isDark(color: Int): Boolean = contrast(color, 0xFFFFFFFF.toInt()) > contrast(color, 0xFF000000.toInt())

fun contrast(first: Int, second: Int): Float {
    val one = luminance(first)
    val other = luminance(second)
    return (max(one, other) + 0.05f) / (min(one, other) + 0.05f)
}

// The one color laid over the other, at the given strength.
fun blend(over: Int, under: Int, strength: Float): Int {
    fun mix(shift: Int): Int {
        val top = over shr shift and 0xFF
        val bottom = under shr shift and 0xFF
        return (bottom + (top - bottom) * strength).toInt().coerceIn(0, 255) shl shift
    }
    return 0xFF000000.toInt() or mix(16) or mix(8) or mix(0)
}
