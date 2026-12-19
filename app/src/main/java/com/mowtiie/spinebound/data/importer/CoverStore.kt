package com.mowtiie.spinebound.data.importer

import android.content.Context
import androidx.core.net.toUri
import com.mowtiie.spinebound.core.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

interface CoverStore {
    // Returns the path of the saved file, or null if it could not be written.
    suspend fun save(cover: ByteArray): String?

    suspend fun exists(path: String): Boolean

    // A picture kept for a while, such as one just found online, which the editor shows and may then save. Returns
    // its URI, or null if it could not be written. Only the newest is kept.
    suspend fun saveDraft(cover: ByteArray): String?

    // Null when the file is gone or cannot be read.
    suspend fun read(path: String): ByteArray?

    suspend fun delete(path: String)
}

class FileCoverStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : CoverStore {
    override suspend fun save(cover: ByteArray): String? = withContext(dispatcher) {
        try {
            val directory = File(context.filesDir, DIRECTORY).apply { mkdirs() }
            File(directory, "${UUID.randomUUID()}.jpg").apply { writeBytes(cover) }.absolutePath
        } catch (_: IOException) {
            null
        }
    }

    override suspend fun exists(path: String): Boolean = withContext(dispatcher) { File(path).exists() }

    override suspend fun saveDraft(cover: ByteArray): String? = withContext(dispatcher) {
        try {
            val directory = File(context.cacheDir, DRAFTS).apply { mkdirs() }
            directory.listFiles()?.forEach { it.delete() }
            File(directory, "${UUID.randomUUID()}.jpg").apply { writeBytes(cover) }.toUri().toString()
        } catch (_: IOException) {
            null
        }
    }

    override suspend fun read(path: String): ByteArray? = withContext(dispatcher) {
        try {
            File(path).readBytes()
        } catch (_: IOException) {
            null
        }
    }

    override suspend fun delete(path: String) {
        withContext(dispatcher) { File(path).delete() }
    }

    private companion object {
        const val DIRECTORY = "covers"
        const val DRAFTS = "cover-drafts"
    }
}
