package com.mowtiie.spinebound.data.security

import android.app.KeyguardManager
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

// The phone's own screen lock, which the app lock is unlocked with.
interface DeviceLock {
    val isSet: Boolean
}

class KeyguardDeviceLock @Inject constructor(@param:ApplicationContext private val context: Context) : DeviceLock {
    override val isSet: Boolean
        get() = context.getSystemService(KeyguardManager::class.java).isDeviceSecure
}
