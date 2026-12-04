package com.mowtiie.spinebound.ui.reader

// Volume keys only reach the Activity, so it passes them on to whoever registers here.
interface VolumeKeyHost {
    // The argument is true for volume down, which turns forward.
    var volumeKeyHandler: ((forward: Boolean) -> Unit)?
}
