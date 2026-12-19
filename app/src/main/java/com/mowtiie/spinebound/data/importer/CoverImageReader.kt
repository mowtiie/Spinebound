package com.mowtiie.spinebound.data.importer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import androidx.core.net.toUri
import com.mowtiie.spinebound.core.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

interface CoverImageReader {
    // The picture, trimmed from its middle to the shape of a cover and scaled down, as JPEG bytes. Null when it
    // cannot be read as a picture.
    suspend fun read(source: String): ByteArray?
}

class ContentCoverImageReader @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : CoverImageReader {
    override suspend fun read(source: String): ByteArray? = withContext(dispatcher) {
        try {
            val picture = decode(source)
            compress(trim(picture))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // A picture that is gone, too large or not a picture must not crash the editor.
            null
        }
    }

    private fun decode(source: String): Bitmap {
        val imageSource = ImageDecoder.createSource(context.contentResolver, source.toUri())
        return ImageDecoder.decodeBitmap(imageSource) { decoder, info, _ ->
            // Software, so that the picture can be cut and compressed.
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            // Sampled down while decoding, so a very large picture is never held at full size.
            var sample = 1
            while (info.size.width / (sample * 2) >= MAX_WIDTH && info.size.height / (sample * 2) >= MAX_HEIGHT) {
                sample *= 2
            }
            decoder.setTargetSampleSize(sample)
        }
    }

    private fun trim(picture: Bitmap): Bitmap {
        val wanted = MAX_WIDTH.toFloat() / MAX_HEIGHT
        val width = min(picture.width.toFloat(), picture.height * wanted).roundToInt().coerceAtLeast(1)
        val height = min(picture.height.toFloat(), picture.width / wanted).roundToInt().coerceAtLeast(1)
        val cut = Bitmap.createBitmap(
            picture,
            (picture.width - width) / 2,
            (picture.height - height) / 2,
            width,
            height
        )
        if (cut.width <= MAX_WIDTH && cut.height <= MAX_HEIGHT) return cut
        return Bitmap.createScaledBitmap(cut, MAX_WIDTH, MAX_HEIGHT, true)
    }

    private fun compress(bitmap: Bitmap): ByteArray = ByteArrayOutputStream().use { output ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
        output.toByteArray()
    }

    private companion object {
        // Larger than a library cover, since the cover is also shown full screen.
        const val MAX_WIDTH = 1200
        const val MAX_HEIGHT = 1800
        const val JPEG_QUALITY = 88
    }
}
