package com.mowtiie.spinebound.data.readaloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.mediatype.MediaType
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SpokenTextTest {
    private fun place(words: String?, before: String? = null, after: String? = null, selector: String? = null) =
        Locator(
            href = checkNotNull(Url("a.xhtml")),
            mediaType = MediaType.XHTML,
            locations = Locator.Locations(
                otherLocations = selector?.let { mapOf("cssSelector" to it) }.orEmpty()
            ),
            text = Locator.Text(before = before, highlight = words, after = after)
        )

    @Test
    fun `a single chosen word is told apart by what follows it`() {
        val selection = place("cat", before = "Then the ", after = " sat on the mat.")

        assertFalse(place("The cat ran. ").holdsStartOf(selection))
        assertTrue(place("Then the cat sat on the mat.").holdsStartOf(selection))
    }

    @Test
    fun `words running on into the next paragraph are still found where they begin`() {
        val top = place("seasonable relief to them all. The morrow produced")

        assertTrue(place("He was a seasonable relief to them all. ").holdsStartOf(top))
        assertFalse(place("Nothing of the sort.").holdsStartOf(top))
    }

    @Test
    fun `a selector the page cannot follow is left out`() {
        val namespaced = place("Words.", selector = "html > body > sb|link > p:nth-child(2)")
        val plain = place("Words.", selector = "#p")

        assertTrue(namespaced.usableOnPage().locations.otherLocations.isEmpty())
        assertEquals(plain, plain.usableOnPage())
    }
}
