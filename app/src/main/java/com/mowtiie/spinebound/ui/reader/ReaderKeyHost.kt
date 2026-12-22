package com.mowtiie.spinebound.ui.reader

import android.view.KeyEvent

// Keys reach the Activity before the page or anything on it, so it passes them on to whoever registers here.
interface ReaderKeyHost {
    var volumeKeyHandler: VolumeKeyHandler?

    // A physical keyboard. True where the key was used.
    var keyboardHandler: ((KeyEvent) -> Boolean)?
}

interface VolumeKeyHandler {
    // A key that is not taken is left to change the volume.
    fun takes(isVolumeDown: Boolean): Boolean

    fun onPress(isVolumeDown: Boolean, isRepeat: Boolean)
}
