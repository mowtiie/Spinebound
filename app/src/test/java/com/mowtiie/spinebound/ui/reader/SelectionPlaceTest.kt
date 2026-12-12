package com.mowtiie.spinebound.ui.reader

import com.mowtiie.spinebound.fake.testLocator
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Locator
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SelectionPlaceTest {
    @Test
    fun `the answer is a quoted selector or nothing`() {
        assertEquals("body > p:nth-of-type(3)", parseSelector("\"body > p:nth-of-type(3)\""))
        assertNull(parseSelector("null"))
        assertNull(parseSelector(null))
        assertNull(parseSelector("\"\""))
    }

    @Test
    fun `the element stays with the locator when it is stored`() {
        val place = testLocator(progression = 0.5).within("body > p:nth-of-type(3)")

        val stored = checkNotNull(Locator.fromJSON(JSONObject(place.toJSON().toString())))

        assertEquals("body > p:nth-of-type(3)", stored.locations.otherLocations["cssSelector"])
        assertEquals(0.5, stored.locations.totalProgression)
    }

    @Test
    fun `without an element the locator is left as it was`() {
        val place = testLocator(progression = 0.5)

        assertEquals(place, place.within(null))
    }
}
