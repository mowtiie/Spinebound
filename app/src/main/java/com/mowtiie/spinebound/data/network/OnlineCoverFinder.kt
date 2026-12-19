package com.mowtiie.spinebound.data.network

import com.mowtiie.spinebound.core.IoDispatcher
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

sealed interface FetchedCover {
    class Found(val bytes: ByteArray) : FetchedCover

    data object NotFound : FetchedCover

    data object Failed : FetchedCover
}

// The one place the app goes online, and only when the reader asks for a cover.
interface OnlineCoverFinder {
    // The ISBN has to be a valid one without hyphens; it is the only thing that is sent.
    suspend fun find(isbn: String): FetchedCover
}

class OpenLibraryCoverFinder(private val baseUrl: String, private val dispatcher: CoroutineDispatcher) :
    OnlineCoverFinder {
    @Inject
    constructor(@IoDispatcher dispatcher: CoroutineDispatcher) : this(BASE_URL, dispatcher)

    override suspend fun find(isbn: String): FetchedCover = withContext(dispatcher) {
        var connection: HttpURLConnection? = null
        try {
            // Without a default, a book with no cover is a 404 and not a picture of nothing.
            connection =
                (URL("$baseUrl/b/isbn/$isbn-L.jpg?default=false").openConnection() as HttpURLConnection).apply {
                    connectTimeout = TIMEOUT_MILLIS
                    readTimeout = TIMEOUT_MILLIS
                    setRequestProperty("User-Agent", USER_AGENT)
                    setRequestProperty("Accept", "image/*")
                }
            when (connection.responseCode) {
                HttpURLConnection.HTTP_OK -> read(connection)
                HttpURLConnection.HTTP_NOT_FOUND -> FetchedCover.NotFound
                else -> FetchedCover.Failed
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            FetchedCover.Failed
        } finally {
            connection?.disconnect()
        }
    }

    private fun read(connection: HttpURLConnection): FetchedCover {
        if (connection.contentType?.startsWith("image/") != true) return FetchedCover.Failed
        val bytes = connection.inputStream.use { it.readLimited(MAX_BYTES) } ?: return FetchedCover.Failed
        return if (bytes.isEmpty()) FetchedCover.NotFound else FetchedCover.Found(bytes)
    }

    // Null when there is more than the limit, so that nothing unreasonably large is held in memory.
    private fun InputStream.readLimited(limit: Int): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_BYTES)
        while (true) {
            val count = read(buffer)
            if (count < 0) return output.toByteArray()
            if (output.size() + count > limit) return null
            output.write(buffer, 0, count)
        }
    }

    companion object {
        const val BASE_URL = "https://covers.openlibrary.org"
        private const val USER_AGENT = "Spinebound (Android EPUB reader)"
        private const val TIMEOUT_MILLIS = 10_000
        private const val MAX_BYTES = 8 * 1024 * 1024
        private const val BUFFER_BYTES = 16 * 1024
    }
}
