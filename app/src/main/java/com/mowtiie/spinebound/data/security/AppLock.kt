package com.mowtiie.spinebound.data.security

import android.os.SystemClock
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// A file or folder picker opened from the app may take this long, whatever the delay chosen.
internal const val PICKER_GRACE_MILLIS = 120_000L

// Whether the app has to be unlocked again. It says so whether or not the lock is on; the caller asks both.
@Singleton
class AppLock(private val elapsedRealtime: () -> Long) {
    @Inject
    constructor() : this(SystemClock::elapsedRealtime)

    private val locked = MutableStateFlow(true)

    // Starts locked: a new process has not been unlocked by anyone.
    val isLocked: StateFlow<Boolean> = locked.asStateFlow()

    private var leftAt: Long? = null
    private var delayOnLeaving = 0L
    private var isPickerOpen = false
    private var isPromptDue = true
    private var isPrompting = false

    fun onPickerOpened() {
        isPickerOpen = true
    }

    fun onPickerClosed() {
        isPickerOpen = false
    }

    fun onLeave(delayMillis: Long) {
        leftAt = elapsedRealtime()
        // Kept, as a window made anew on the way back has not read the setting yet.
        delayOnLeaving = delayMillis
        // The device's own unlock screen can cover the app; leaving for it is not a reason to ask again.
        if (!isPrompting) isPromptDue = true
        // At once, so that nothing is seen for a moment on the way back.
        if (delayMillis == 0L && !isPickerOpen) locked.value = true
    }

    fun onReturn() {
        val left = leftAt ?: return
        leftAt = null
        val allowed = if (isPickerOpen) max(delayOnLeaving, PICKER_GRACE_MILLIS) else delayOnLeaving
        if (elapsedRealtime() - left >= allowed) locked.value = true
    }

    // Asked for by the reader, whatever the delay. The prompt waits for the button, or locking would ask at once
    // to be undone; after leaving and coming back it opens by itself as usual.
    fun lockNow() {
        leftAt = null
        isPromptDue = false
        isPrompting = false
        locked.value = true
    }

    fun unlock() {
        leftAt = null
        isPrompting = false
        locked.value = false
    }

    // True once each time the lock screen should open the prompt by itself.
    fun takePrompt(): Boolean {
        if (!isPromptDue) return false
        onPromptOpened()
        return true
    }

    // Also from the Unlock button. Android 10 asks for the PIN on a screen that stops the app, and coming back from
    // it must not open a second one.
    fun onPromptOpened() {
        isPromptDue = false
        isPrompting = true
    }

    // Closed by the system rather than by the reader, it opens again on the way back.
    fun onPromptClosed(bySystem: Boolean) {
        isPrompting = false
        if (bySystem) isPromptDue = true
    }
}
