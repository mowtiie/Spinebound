package com.mowtiie.spinebound.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.mowtiie.spinebound.domain.model.ContrastLevel

// The static scheme with text and strong colors pushed further from their backgrounds. Surfaces and
// containers stay as they are: darker containers would swallow the progress bars drawn over them.
fun staticColorScheme(isDark: Boolean, contrast: ContrastLevel): ColorScheme = when (contrast) {
    ContrastLevel.STANDARD -> if (isDark) DarkColorScheme else LightColorScheme
    ContrastLevel.MEDIUM -> if (isDark) DarkMediumColorScheme else LightMediumColorScheme
    ContrastLevel.HIGH -> if (isDark) DarkHighColorScheme else LightHighColorScheme
}

private val LightMediumColorScheme = LightColorScheme.copy(
    primary = Color(0xFF58300A),
    onPrimaryContainer = Color(0xFF4B2800),
    surfaceTint = Color(0xFF58300A),
    secondary = Color(0xFF47321F),
    onSecondaryContainer = Color(0xFF3F2A18),
    tertiary = Color(0xFF323A14),
    onTertiaryContainer = Color(0xFF2B340F),
    error = Color(0xFF740006),
    onErrorContainer = Color(0xFF690005),
    onBackground = Color(0xFF17100B),
    onSurface = Color(0xFF17100B),
    onSurfaceVariant = Color(0xFF3F342A),
    outline = Color(0xFF5D5046),
    outlineVariant = Color(0xFF796A60)
)

private val LightHighColorScheme = LightColorScheme.copy(
    primary = Color(0xFF3B1F00),
    onPrimaryContainer = Color(0xFF2A1500),
    surfaceTint = Color(0xFF3B1F00),
    secondary = Color(0xFF341F0E),
    onSecondaryContainer = Color(0xFF291808),
    tertiary = Color(0xFF202705),
    onTertiaryContainer = Color(0xFF171D00),
    error = Color(0xFF4E0002),
    onErrorContainer = Color(0xFF410002),
    onBackground = Color(0xFF000000),
    onSurface = Color(0xFF000000),
    onSurfaceVariant = Color(0xFF211810),
    outline = Color(0xFF362B22),
    outlineVariant = Color(0xFF54473D)
)

private val DarkMediumColorScheme = DarkColorScheme.copy(
    primary = Color(0xFFFFD4B1),
    onPrimary = Color(0xFF3B1F00),
    onPrimaryContainer = Color(0xFFFFEDE1),
    surfaceTint = Color(0xFFFFD4B1),
    secondary = Color(0xFFF9D6BB),
    onSecondary = Color(0xFF35210F),
    onSecondaryContainer = Color(0xFFFFEDE1),
    tertiary = Color(0xFFD7E2AD),
    onTertiary = Color(0xFF202905),
    onTertiaryContainer = Color(0xFFF1FACB),
    error = Color(0xFFFFD2CC),
    onError = Color(0xFF540003),
    onErrorContainer = Color(0xFFFFEDEA),
    onBackground = Color(0xFFFFFFFF),
    onSurface = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFFECD9CB),
    outline = Color(0xFFC1AFA2),
    outlineVariant = Color(0xFF9E8E82)
)

private val DarkHighColorScheme = DarkColorScheme.copy(
    primary = Color(0xFFFFECDF),
    onPrimary = Color(0xFF000000),
    onPrimaryContainer = Color(0xFFFFFFFF),
    surfaceTint = Color(0xFFFFECDF),
    secondary = Color(0xFFFFECDF),
    onSecondary = Color(0xFF000000),
    onSecondaryContainer = Color(0xFFFFFFFF),
    tertiary = Color(0xFFEAF6BF),
    onTertiary = Color(0xFF000000),
    onTertiaryContainer = Color(0xFFFFFFFF),
    error = Color(0xFFFFECE9),
    onError = Color(0xFF000000),
    onErrorContainer = Color(0xFFFFFFFF),
    onBackground = Color(0xFFFFFFFF),
    onSurface = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFFFFFFFF),
    outline = Color(0xFFFDEDE0),
    outlineVariant = Color(0xFFD2BFB2)
)
