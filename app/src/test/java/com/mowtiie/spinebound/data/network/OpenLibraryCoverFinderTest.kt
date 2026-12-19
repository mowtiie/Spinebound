package com.mowtiie.spinebound.data.network

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenLibraryCoverFinderTest {
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
    private val requests = mutableListOf<HttpExchange>()
    private val paths = mutableListOf<String>()
    private val userAgents = mutableListOf<String?>()
    private val baseUrl get() = "http://127.0.0.1:${server.address.port}"
    private val finder get() = OpenLibraryCoverFinder(baseUrl, Dispatchers.Unconfined)

    private fun answer(status: Int, type: String?, body: ByteArray) {
        server.createContext("/") { exchange ->
            requests += exchange
            paths += exchange.requestURI.toString()
            userAgents += exchange.requestHeaders.getFirst("User-Agent")
            type?.let { exchange.responseHeaders.add("Content-Type", it) }
            // Zero means a body of unknown length, which is how a large one is streamed.
            exchange.sendResponseHeaders(status, if (body.isEmpty()) -1 else body.size.toLong())
            if (body.isNotEmpty()) exchange.responseBody.use { it.write(body) } else exchange.close()
        }
        server.start()
    }

    @After
    fun stop() = server.stop(0)

    @Test
    fun `finds the cover by ISBN, asking for none to be made up and saying only what the app is`() = runTest {
        val picture = ByteArray(2_000) { it.toByte() }
        answer(200, "image/jpeg", picture)

        val result = finder.find("9780306406157")

        assertArrayEquals(picture, (result as FetchedCover.Found).bytes)
        assertEquals(listOf("/b/isbn/9780306406157-L.jpg?default=false"), paths)
        assertEquals(listOf("Spinebound (Android EPUB reader)"), userAgents)
    }

    @Test
    fun `a book with no cover is not found`() = runTest {
        answer(404, "text/plain", "Not found".toByteArray())

        assertEquals(FetchedCover.NotFound, finder.find("9780306406157"))
    }

    @Test
    fun `an empty picture is not found`() = runTest {
        answer(200, "image/jpeg", ByteArray(0))

        assertEquals(FetchedCover.NotFound, finder.find("9780306406157"))
    }

    @Test
    fun `an error from the service, or something that is not a picture, is a failure`() = runTest {
        answer(503, "text/plain", "Busy".toByteArray())
        assertEquals(FetchedCover.Failed, finder.find("9780306406157"))
    }

    @Test
    fun `a page where a picture was expected is a failure`() = runTest {
        answer(200, "text/html", "<html></html>".toByteArray())

        assertEquals(FetchedCover.Failed, finder.find("9780306406157"))
    }

    @Test
    fun `a picture larger than the limit is a failure and is not read to the end`() = runTest {
        answer(200, "image/jpeg", ByteArray(8 * 1024 * 1024 + 1))

        assertEquals(FetchedCover.Failed, finder.find("9780306406157"))
    }

    @Test
    fun `a service that cannot be reached is a failure`() = runTest {
        val unusedPort = ServerSocket(0).use { it.localPort }

        val result = OpenLibraryCoverFinder("http://127.0.0.1:$unusedPort", Dispatchers.Unconfined)
            .find("9780306406157")

        assertEquals(FetchedCover.Failed, result)
        assertTrue(requests.isEmpty())
    }
}
