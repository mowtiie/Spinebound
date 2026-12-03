package com.mowtiie.spinebound.data.readium

import android.graphics.Bitmap
import android.util.Size
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.coverFitting

class CoverExtractor @Inject constructor() {
    suspend fun extract(publication: Publication): ByteArray? {
        val bitmap = publication.coverFitting(Size(MAX_WIDTH, MAX_HEIGHT)) ?: return null
        return ByteArrayOutputStream().use { output ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
            output.toByteArray()
        }
    }

    private companion object {
        const val MAX_WIDTH = 400
        const val MAX_HEIGHT = 600
        const val JPEG_QUALITY = 85
    }
}
