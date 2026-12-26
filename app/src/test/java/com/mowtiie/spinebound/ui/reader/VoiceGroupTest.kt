package com.mowtiie.spinebound.ui.reader

import com.mowtiie.spinebound.domain.model.SpeechVoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceGroupTest {
    private fun voice(id: String, region: String?) = SpeechVoice(id, region, needsNetwork = false)

    private val groups = voiceGroups(
        listOf(
            voice("us1", "United States"),
            voice("any", null),
            voice("uk", "United Kingdom"),
            voice("us2", "United States")
        )
    )

    @Test
    fun `regions are listed by name with the unnamed last, each keeping its voices' order`() {
        assertEquals(listOf("United Kingdom", "United States", null), groups.map { it.region })
        assertEquals(listOf("us1", "us2"), groups[1].voices.map { it.id })
    }

    @Test
    fun `the chosen voice's region is shown first, then the device's`() {
        assertEquals(null, startingGroup(groups, "any", "United States")?.region)
        assertEquals("United States", startingGroup(groups, null, "United States")?.region)
    }

    @Test
    fun `a saved voice the device lacks, and a region without voices, fall back to the first`() {
        assertEquals("United Kingdom", startingGroup(groups, "gone", "France")?.region)
        assertNull(startingGroup(emptyList(), null, "France"))
    }
}
