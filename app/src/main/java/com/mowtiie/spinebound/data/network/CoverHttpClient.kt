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

// The one way the app goes online: a plain GET, with time and size limits, saying only what the app is.
class CoverHttpClient @Inject constructor(@param:IoDispatcher private val dispatcher: CoroutineDispatcher) {
    private sealed interface Response {
        class Ok(val contentType: String?, val bytes: ByteArray) : Response

        data object NotFound : Response

        data object Failed : Response
    }

    // A picture: found, not there (404 or empty), or a failure of any other kind.
    suspend fun image(url: String): FetchedCover = when (val response = get(url, "image/*", MAX_IMAGE_BYTES)) {
        is Response.Ok -> when {
            response.contentType?.startsWith("image/") != true -> FetchedCover.Failed
            response.bytes.isEmpty() -> FetchedCover.NotFound
            else -> FetchedCover.Found(response.bytes)
        }

        Response.NotFound -> FetchedCover.NotFound

        Response.Failed -> FetchedCover.Failed
    }

    // Text, such as a search result; null on any failure.
    suspend fun text(url: String): String? =
        (get(url, "application/json", MAX_TEXT_BYTES) as? Response.Ok)?.bytes?.decodeToString()

    private suspend fun get(url: String, accept: String, limit: Int): Response = withContext(dispatcher) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MILLIS
                readTimeout = TIMEOUT_MILLIS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", accept)
            }
            when (connection.responseCode) {
                HttpURLConnection.HTTP_OK -> {
                    val bytes = connection.inputStream.use { it.readLimited(limit) }
                    if (bytes == null) Response.Failed else Response.Ok(connection.contentType, bytes)
                }

                HttpURLConnection.HTTP_NOT_FOUND -> Response.NotFound

                else -> Response.Failed
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            Response.Failed
        } catch (_: IllegalArgumentException) {
            // Not a web address.
            Response.Failed
        } finally {
            connection?.disconnect()
        }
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

    private companion object {
        const val USER_AGENT = "Spinebound (Android EPUB reader)"
        const val TIMEOUT_MILLIS = 10_000
        const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
        const val MAX_TEXT_BYTES = 1024 * 1024
        const val BUFFER_BYTES = 16 * 1024
    }
}
