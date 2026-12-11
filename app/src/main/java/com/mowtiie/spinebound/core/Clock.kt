package com.mowtiie.spinebound.core

import javax.inject.Inject

// Open so that a test can set the time.
open class Clock @Inject constructor() {
    open fun now(): Long = System.currentTimeMillis()
}
