package com.mowtiie.spinebound.domain.model

val READ_ALOUD_SPEEDS = 0.5f..3f
val READ_ALOUD_PITCHES = 0.5f..2f
const val DEFAULT_READ_ALOUD_SPEED = 1f
const val DEFAULT_READ_ALOUD_PITCH = 1f
const val READ_ALOUD_STEP = 0.25f

// minutes is null where no time is counted.
enum class SleepTimer(val minutes: Int? = null) {
    OFF,
    MINUTES_15(15),
    MINUTES_30(30),
    MINUTES_45(45),
    MINUTES_60(60),
    END_OF_CHAPTER
}

// One of the device's voices for the language of the book. region is as people read it, such as "United States".
data class SpeechVoice(val id: String, val region: String?, val needsNetwork: Boolean)
