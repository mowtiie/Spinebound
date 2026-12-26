package com.mowtiie.spinebound.ui.reader

import com.mowtiie.spinebound.domain.model.SpeechVoice

// The voices of one region, in the order they are numbered. A null region holds those that name none.
internal data class VoiceGroup(val region: String?, val voices: List<SpeechVoice>)

// By region name, with the unnamed last.
internal fun voiceGroups(voices: List<SpeechVoice>): List<VoiceGroup> = voices.groupBy { it.region }
    .map { (region, ofRegion) -> VoiceGroup(region, ofRegion) }
    .sortedWith(compareBy(nullsLast()) { it.region })

// The region to show first: the chosen voice's, else the device's own if it has voices.
internal fun startingGroup(groups: List<VoiceGroup>, chosen: String?, deviceRegion: String): VoiceGroup? =
    groups.firstOrNull { group -> group.voices.any { it.id == chosen } }
        ?: groups.firstOrNull { it.region == deviceRegion }
        ?: groups.firstOrNull()
