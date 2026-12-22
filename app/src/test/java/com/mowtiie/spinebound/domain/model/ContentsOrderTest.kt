package com.mowtiie.spinebound.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ContentsOrderTest {
    @Test
    fun `a flat list is turned around`() {
        assertEquals(listOf("c", "b", "a"), reversed("a" to 0, "b" to 0, "c" to 0))
    }

    @Test
    fun `sub-chapters stay under their parent, turned around among themselves`() {
        val titles = reversed("one" to 0, "1a" to 1, "1b" to 1, "1b i" to 2, "two" to 0, "2a" to 1)

        assertEquals(listOf("two", "2a", "one", "1b", "1b i", "1a"), titles)
    }

    @Test
    fun `a level that is skipped stays under its parent`() {
        assertEquals(listOf("two", "one", "deep"), reversed("one" to 0, "deep" to 2, "two" to 0))
    }

    @Test
    fun `nothing stays nothing`() {
        assertEquals(emptyList<String>(), reversed())
    }

    // Each entry as its title and level.
    private fun reversed(vararg entries: Pair<String, Int>) =
        entries.toList().reversedByLevel { it.second }.map { it.first }
}
