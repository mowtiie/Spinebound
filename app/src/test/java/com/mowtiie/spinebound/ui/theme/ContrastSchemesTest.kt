package com.mowtiie.spinebound.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.mowtiie.spinebound.domain.model.ContrastLevel
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastSchemesTest {
    private fun ratio(a: Color, b: Color): Float {
        val (darker, lighter) = listOf(a.luminance(), b.luminance()).sorted()
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    private fun ColorScheme.textPairs() = mapOf(
        "primary" to (primary to onPrimary),
        "primary container" to (primaryContainer to onPrimaryContainer),
        "secondary" to (secondary to onSecondary),
        "secondary container" to (secondaryContainer to onSecondaryContainer),
        "tertiary" to (tertiary to onTertiary),
        "tertiary container" to (tertiaryContainer to onTertiaryContainer),
        "error" to (error to onError),
        "error container" to (errorContainer to onErrorContainer),
        "surface" to (surface to onSurface),
        "surface variant text" to (surface to onSurfaceVariant),
        "variant text on the highest container" to (surfaceContainerHighest to onSurfaceVariant),
        "primary text" to (surface to primary),
        "error text" to (surface to error)
    )

    // WCAG asks 4.5 of text and 3 of outlines at the least; the higher levels have to do better. The theme's
    // medium level keeps its containers at the lower figure.
    private fun check(contrast: ContrastLevel, text: Float, outline: Float, containerText: Float = text) {
        listOf(false, true).forEach { isDark ->
            val scheme = staticColorScheme(isDark, contrast)
            val theme = "$contrast ${if (isDark) "dark" else "light"}"
            scheme.textPairs().forEach { (name, pair) ->
                val found = ratio(pair.first, pair.second)
                val asked = if (name.endsWith(" container")) containerText else text
                assertTrue("$theme $name is $found, under $asked", found >= asked)
            }
            val found = ratio(scheme.surface, scheme.outline)
            assertTrue("$theme outline is $found, under $outline", found >= outline)
        }
    }

    @Test
    fun `standard contrast is readable`() = check(ContrastLevel.STANDARD, text = 4.5f, outline = 3f)

    @Test
    fun `medium contrast is stronger`() = check(ContrastLevel.MEDIUM, text = 5.5f, outline = 4.5f, containerText = 4.5f)

    @Test
    fun `high contrast is stronger still`() = check(ContrastLevel.HIGH, text = 7f, outline = 7f)

    // A progress bar draws primary over its track, and the two must stay apart.
    @Test
    fun `progress stays visible at every level`() = ContrastLevel.entries.forEach { contrast ->
        listOf(false, true).forEach { isDark ->
            val scheme = staticColorScheme(isDark, contrast)
            val found = ratio(scheme.primary, progressTrackColor(scheme, contrast))
            assertTrue("$contrast dark=$isDark progress is $found", found >= 3f)
        }
    }
}
