package com.mowtiie.spinebound.data.importer

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import com.mowtiie.spinebound.core.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

interface CoverExporter {
    // Saves a picture where the reader can find it, as a file of its own. False if it could not be written.
    suspend fun save(name: String, jpeg: ByteArray): Boolean
}

// Into the Pictures folder, which needs no permission to write to on the Android versions this app supports.
class MediaStoreCoverExporter @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : CoverExporter {
    override suspend fun save(name: String, jpeg: ByteArray): Boolean = withContext(dispatcher) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "${fileName(name)}.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$FOLDER")
            // Hidden from other apps until it is complete.
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext false
        try {
            val output = resolver.openOutputStream(uri) ?: throw IOException("No output for $uri")
            output.use { it.write(jpeg) }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            true
        } catch (_: IOException) {
            resolver.delete(uri, null, null)
            false
        }
    }

    private fun fileName(name: String): String =
        name.replace(UNSAFE_CHARACTERS, "_").trim().take(MAX_NAME_LENGTH).ifEmpty { "cover" }

    private companion object {
        const val FOLDER = "Spinebound"
        const val MAX_NAME_LENGTH = 80
        val UNSAFE_CHARACTERS = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]")
    }
}
