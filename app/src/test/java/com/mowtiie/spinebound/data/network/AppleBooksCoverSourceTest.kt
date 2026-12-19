package com.mowtiie.spinebound.data.network

import com.mowtiie.spinebound.domain.model.CoverQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class AppleBooksCoverSourceTest {
    private val server = LocalServer()
    private val source = AppleBooksCoverSource(CoverHttpClient(Dispatchers.Unconfined), server.url)
    private val picture = byteArrayOf(4, 5, 6)

    @After
    fun stop() = server.close()

    private fun results(vararg titles: String) = """{"resultCount": ${titles.size}, "results": [""" +
        titles.withIndex().joinToString(",") { (index, title) ->
            """{"trackName": "$title", "artworkUrl100": "${server.url}/art/$index/100x100bb.jpg"}"""
        } + "]}"

    @Test
    fun `finds a cover by title and author, at a larger size than the one the search gives`() = runTest {
        server.answerText("/search", 200, "application/json", results("Dracula"))
        server.answer("/art/", 200, "image/jpeg", picture)

        val result = source.find(CoverQuery(null, "Dracula", "Bram Stoker"))

        assertArrayEquals(picture, (result as FetchedCover.Found).bytes)
        assertEquals(
            listOf("/search?term=Dracula+Bram+Stoker&entity=ebook&limit=5", "/art/0/1200x1200bb.jpg"),
            server.requests
        )
    }

    @Test
    fun `the ISBN is tried first, and the title when it finds nothing that is the book`() = runTest {
        // The ISBN gives other books; the title gives the right one.
        server.answerText("/search", 200, "application/json", results("A Different Book"))
        assertEquals(FetchedCover.NotFound, source.find(CoverQuery("9780141439846", "Dracula", null)))
        assertEquals(
            listOf(
                "/search?term=9780141439846&entity=ebook&limit=5",
                "/search?term=Dracula&entity=ebook&limit=5"
            ),
            server.requests
        )
    }

    @Test
    fun `a result counts when its title and the book's contain one another, whatever the case or marks`() = runTest {
        server.answerText("/search", 200, "application/json", results("Other", "DRACULA: A Novel"))
        server.answer("/art/", 200, "image/jpeg", picture)

        val result = source.find(CoverQuery(null, "Dracula", null))

        assertArrayEquals(picture, (result as FetchedCover.Found).bytes)
        // The second result's picture, since the first is another book.
        assertEquals("/art/1/1200x1200bb.jpg", server.requests.last())
    }

    @Test
    fun `a failing service or a search that is not understood is a failure`() = runTest {
        server.answerText("/search", 500, "text/plain", "Oops")
        assertEquals(FetchedCover.Failed, source.find(CoverQuery(null, "Dracula", null)))

        server.answerText("/search", 200, "application/json", "[]")
        assertEquals(FetchedCover.Failed, source.find(CoverQuery(null, "Dracula", null)))
    }

    @Test
    fun `the size in a picture's address is asked for larger, and other addresses are left`() {
        assertEquals(
            "https://example.com/x/9780141910932.jpg/1200x1200bb.jpg",
            AppleBooksCoverSource.larger("https://example.com/x/9780141910932.jpg/100x100bb.jpg")
        )
        assertEquals("https://example.com/cover.png", AppleBooksCoverSource.larger("https://example.com/cover.png"))
    }
}
