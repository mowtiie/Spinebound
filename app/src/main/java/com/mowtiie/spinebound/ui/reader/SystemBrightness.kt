package com.mowtiie.spinebound.ui.reader

import android.content.Context
import android.provider.Settings

private const val MAX_SYSTEM_BRIGHTNESS = 255f

// Where the reader's own brightness starts from, so that taking over does not jump. Devices differ in how
// this number maps to light, so it is only near.
internal fun systemBrightness(context: Context): Float =
    Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) / MAX_SYSTEM_BRIGHTNESS
