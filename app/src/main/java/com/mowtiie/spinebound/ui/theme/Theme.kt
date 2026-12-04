package com.mowtiie.spinebound.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.mowtiie.spinebound.domain.model.ContrastLevel

@Composable
fun SpineboundTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    contrast: ContrastLevel = ContrastLevel.STANDARD,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        // Dynamic colors follow the system's own contrast setting, so the level applies to these only.
        else -> staticColorScheme(darkTheme, contrast)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SpineboundTypography,
        shapes = SpineboundShapes,
        content = content
    )
}
