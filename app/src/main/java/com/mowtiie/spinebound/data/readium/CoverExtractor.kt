package com.mowtiie.spinebound.data.readium

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Size
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import kotlin.math.min
import kotlin.math.roundToInt
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.coverFitting
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.getOrElse
import org.readium.r2.shared.util.use

class CoverExtractor @Inject constructor() {
    suspend fun extract(publication: Publication): ByteArray? {
        val bitmap = publication.coverFitting(Size(MAX_WIDTH, MAX_HEIGHT)) ?: undeclaredCover(publication)
        return bitmap?.let { compress(it) }
    }

    // Some books hold a cover without declaring it: look for an image named like one, then for the picture
    // on a first page that has little else on it.
    private suspend fun undeclaredCover(publication: Publication): Bitmap? {
        val named = (publication.resources + publication.readingOrder).filter {
            it.mediaType?.isBitmap == true && it.url().filename?.contains("cover", ignoreCase = true) == true
        }
        for (link in named) {
            decode(publication, link.url())?.let { return it }
        }
        val firstPage = publication.readingOrder.firstOrNull() ?: return null
        return pictureOn(publication, firstPage)?.let { decode(publication, it) }
    }

    private suspend fun pictureOn(publication: Publication, page: Link): Url? {
        val markup = read(publication, page.url())?.decodeToString() ?: return null
        val text = markup.replace(HEAD, "").replace(TAG, "").trim()
        if (text.length > MAX_COVER_PAGE_TEXT) return null
        val source = IMAGE_SOURCE.find(markup)?.groupValues?.get(1) ?: return null
        return Url(source)?.let { page.url().resolve(it) }
    }

    private suspend fun read(publication: Publication, url: Url): ByteArray? =
        publication.get(url)?.use { resource -> resource.read().getOrElse { null } }

    private suspend fun decode(publication: Publication, url: Url): Bitmap? {
        val bytes = read(publication, url) ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        // Sampled down while decoding, so a very large picture is never held at full size.
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= MAX_WIDTH && bounds.outHeight / (sample * 2) >= MAX_HEIGHT) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
        val scale = min(MAX_WIDTH.toFloat() / decoded.width, MAX_HEIGHT.toFloat() / decoded.height)
        if (scale >= 1f) return decoded
        return Bitmap.createScaledBitmap(
            decoded,
            (decoded.width * scale).roundToInt().coerceAtLeast(1),
            (decoded.height * scale).roundToInt().coerceAtLeast(1),
            true
        )
    }

    private fun compress(bitmap: Bitmap): ByteArray = ByteArrayOutputStream().use { output ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
        output.toByteArray()
    }

    private companion object {
        const val MAX_WIDTH = 400
        const val MAX_HEIGHT = 600
        const val JPEG_QUALITY = 85
        const val MAX_COVER_PAGE_TEXT = 100
        val HEAD = Regex("<head\\b.*?</head>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        val TAG = Regex("<[^>]*>")
        val IMAGE_SOURCE = Regex("<(?:img|image)\\b[^>]*?\\s(?:src|xlink:href|href)\\s*=\\s*[\"']([^\"']+)[\"']")
    }
}
