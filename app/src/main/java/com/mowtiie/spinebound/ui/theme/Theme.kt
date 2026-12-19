package com.mowtiie.spinebound.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.mowtiie.spinebound.domain.model.ContrastLevel

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SpineboundTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    contrast: ContrastLevel = ContrastLevel.STANDARD,
    content: @Composable () -> Unit
) {
    val isDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colorScheme = when {
        isDynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        // Dynamic colors follow the system's own contrast setting, so the level applies to these only.
        else -> staticColorScheme(darkTheme, contrast)
    }

    val track = progressTrackColor(colorScheme, if (isDynamic) ContrastLevel.STANDARD else contrast)
    CompositionLocalProvider(LocalProgressTrack provides track) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            typography = SpineboundTypography,
            shapes = SpineboundShapes,
            content = content
        )
    }
}

val LocalProgressTrack = staticCompositionLocalOf { LightColorScheme.secondaryContainer }
