package com.mowtiie.spinebound.domain.model

// How long the app can be away before it asks to be unlocked again.
enum class AppLockDelay(val millis: Long) {
    IMMEDIATELY(0),
    ONE_MINUTE(60_000),
    FIVE_MINUTES(300_000),
    FIFTEEN_MINUTES(900_000)
}
