package com.mowtiie.spinebound.data.network

import com.mowtiie.spinebound.domain.model.CoverQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenLibraryCoverSourceTest {
    private val server = LocalServer()
    private val source = OpenLibraryCoverSource(CoverHttpClient(Dispatchers.Unconfined), server.url, server.url)
    private val picture = byteArrayOf(1, 2, 3)

    @After
    fun stop() = server.close()

    private fun found(result: FetchedCover) = (result as FetchedCover.Found).bytes

    @Test
    fun `finds a cover by ISBN, asking for none to be made up`() = runTest {
        server.answer("/b/isbn/", 200, "image/jpeg", picture)

        val result = source.find(CoverQuery("9780141439846", "Dracula", "Bram Stoker"))

        assertArrayEquals(picture, found(result))
        assertEquals(listOf("/b/isbn/9780141439846-L.jpg?default=false"), server.requests)
    }

    @Test
    fun `without an ISBN, or when the ISBN has no cover, the title and author are searched`() = runTest {
        server.answerText("/search.json", 200, "application/json", """{"docs": [{"title": "x"}, {"cover_i": 42}]}""")
        server.answer("/b/id/", 200, "image/jpeg", picture)

        assertArrayEquals(picture, found(source.find(CoverQuery("9780141439846", "Dracula", "Bram Stoker"))))
        assertEquals(
            listOf(
                "/b/isbn/9780141439846-L.jpg?default=false",
                "/search.json?title=Dracula&limit=5&fields=cover_i&author=Bram+Stoker",
                "/b/id/42-L.jpg?default=false"
            ),
            server.requests
        )

        server.requests.clear()
        assertArrayEquals(picture, found(source.find(CoverQuery(null, "Dracula", null))))
        assertEquals(
            listOf("/search.json?title=Dracula&limit=5&fields=cover_i", "/b/id/42-L.jpg?default=false"),
            server.requests
        )
    }

    @Test
    fun `a search with no cover in it finds nothing`() = runTest {
        server.answerText("/search.json", 200, "application/json", """{"docs": [{"title": "x"}], "numFound": 1}""")

        assertEquals(FetchedCover.NotFound, source.find(CoverQuery(null, "Dracula", "Bram Stoker")))
    }

    @Test
    fun `a failing service is a failure, and a failing ISBN lookup is not tried again by title`() = runTest {
        server.answerText("/b/isbn/", 503, "text/plain", "Busy")

        assertEquals(FetchedCover.Failed, source.find(CoverQuery("9780141439846", "Dracula", null)))
        assertEquals(1, server.requests.size)

        server.answerText("/search.json", 200, "application/json", "not json")
        assertEquals(FetchedCover.Failed, source.find(CoverQuery(null, "Dracula", null)))
    }

    @Test
    fun `nothing is asked for a book with neither an ISBN nor a title`() = runTest {
        assertEquals(FetchedCover.NotFound, source.find(CoverQuery(null, "  ", null)))

        assertTrue(server.requests.isEmpty())
    }
}
