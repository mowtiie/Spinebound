package com.mowtiie.spinebound.core

import javax.inject.Inject

class Clock @Inject constructor() {
    fun now(): Long = System.currentTimeMillis()
}
