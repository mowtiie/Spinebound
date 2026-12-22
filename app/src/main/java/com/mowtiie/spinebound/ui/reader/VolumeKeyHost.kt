package com.mowtiie.spinebound.ui.reader

// Volume keys only reach the Activity, so it passes them on to whoever registers here.
interface VolumeKeyHost {
    var volumeKeyHandler: VolumeKeyHandler?
}

interface VolumeKeyHandler {
    // A key that is not taken is left to change the volume.
    fun takes(isVolumeDown: Boolean): Boolean

    fun onPress(isVolumeDown: Boolean, isRepeat: Boolean)
}
