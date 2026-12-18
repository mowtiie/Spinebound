package com.mowtiie.spinebound.data.db

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConvertersTest : DatabaseTest() {
    private val converters = Converters()

    @Test
    fun `a locator survives the round trip`() {
        assertEquals(locator(), converters.jsonToLocator(converters.locatorToJson(locator())))
    }

    @Test
    fun `missing or unreadable json gives no locator`() {
        assertNull(converters.jsonToLocator(null))
        assertNull(converters.jsonToLocator("not json"))
        assertNull(converters.jsonToLocator("{}"))
    }

    @Test
    fun `a list of strings survives the round trip, with quotes and commas in them`() {
        val strings = listOf("Gothic", "Science fiction, early", "\"Quoted\"")

        assertEquals(strings, converters.jsonToStrings(converters.stringsToJson(strings)))
        assertNull(converters.stringsToJson(null))
    }

    @Test
    fun `missing or unreadable json gives no list`() {
        assertNull(converters.jsonToStrings(null))
        assertNull(converters.jsonToStrings("not json"))
    }
}
