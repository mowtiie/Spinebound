package com.mowtiie.spinebound.data.network

import java.net.ServerSocket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoverHttpClientTest {
    private val server = LocalServer()
    private val client = CoverHttpClient(Dispatchers.Unconfined)

    @After
    fun stop() = server.close()

    @Test
    fun `a picture is found, and the only thing said about the app is what it is`() = runTest {
        val picture = ByteArray(2_000) { it.toByte() }
        server.answer("/cover", 200, "image/jpeg", picture)

        val result = client.image("${server.url}/cover")

        assertArrayEquals(picture, (result as FetchedCover.Found).bytes)
        assertEquals(listOf("Spinebound (Android EPUB reader)"), server.userAgents)
    }

    @Test
    fun `a missing picture and an empty one are not found`() = runTest {
        server.answer("/empty", 200, "image/jpeg", ByteArray(0))

        assertEquals(FetchedCover.NotFound, client.image("${server.url}/nothing-here"))
        assertEquals(FetchedCover.NotFound, client.image("${server.url}/empty"))
    }

    @Test
    fun `an error, a page where a picture was expected, and too large a picture are failures`() = runTest {
        server.answerText("/busy", 503, "text/plain", "Busy")
        server.answerText("/page", 200, "text/html", "<html></html>")
        // Larger than the limit, which is not read to the end.
        server.answer("/huge", 200, "image/jpeg", ByteArray(8 * 1024 * 1024 + 1))

        assertEquals(FetchedCover.Failed, client.image("${server.url}/busy"))
        assertEquals(FetchedCover.Failed, client.image("${server.url}/page"))
        assertEquals(FetchedCover.Failed, client.image("${server.url}/huge"))
    }

    @Test
    fun `a server that cannot be reached, or an address that is none, is a failure`() = runTest {
        val unusedPort = ServerSocket(0).use { it.localPort }

        assertEquals(FetchedCover.Failed, client.image("http://127.0.0.1:$unusedPort/cover"))
        assertEquals(FetchedCover.Failed, client.image("not an address"))
    }

    @Test
    fun `text is read, and null when it cannot be`() = runTest {
        server.answerText("/search", 200, "application/json", """{"docs": []}""")
        server.answerText("/broken", 500, "text/plain", "Oops")

        assertEquals("""{"docs": []}""", client.text("${server.url}/search"))
        assertNull(client.text("${server.url}/broken"))
        assertNull(client.text("${server.url}/nothing-here"))
    }
}
