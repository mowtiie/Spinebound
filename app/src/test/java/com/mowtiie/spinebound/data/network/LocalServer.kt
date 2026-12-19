package com.mowtiie.spinebound.data.network

import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress

// A web server on this machine, for the network code to talk to. Addresses it has no answer for are a 404.
class LocalServer : AutoCloseable {
    private class Answer(val status: Int, val type: String?, val body: ByteArray)

    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
    private val answers = mutableMapOf<String, Answer>()

    // Every request, as path and query, in order, including those with no answer.
    val requests = mutableListOf<String>()
    val userAgents = mutableListOf<String?>()
    val url get() = "http://127.0.0.1:${server.address.port}"

    init {
        server.createContext("/") { exchange ->
            requests += exchange.requestURI.toString()
            userAgents += exchange.requestHeaders.getFirst("User-Agent")
            val path = exchange.requestURI.path
            // The longest path that was given an answer; giving one again replaces it.
            val answer = answers.filterKeys { path.startsWith(it) }.maxByOrNull { it.key.length }?.value
                ?: Answer(404, "text/plain", "Not found".toByteArray())
            answer.type?.let { exchange.responseHeaders.add("Content-Type", it) }
            // A length of -1 is no body at all.
            exchange.sendResponseHeaders(answer.status, if (answer.body.isEmpty()) -1 else answer.body.size.toLong())
            if (answer.body.isNotEmpty()) exchange.responseBody.use { it.write(answer.body) } else exchange.close()
        }
        server.start()
    }

    // Answers everything under the path.
    fun answer(path: String, status: Int, type: String?, body: ByteArray) {
        answers[path] = Answer(status, type, body)
    }

    fun answerText(path: String, status: Int, type: String, body: String) =
        answer(path, status, type, body.toByteArray())

    override fun close() = server.stop(0)
}
