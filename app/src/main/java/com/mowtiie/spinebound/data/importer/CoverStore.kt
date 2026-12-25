package com.mowtiie.spinebound.data.importer

import android.content.Context
import androidx.core.net.toUri
import com.mowtiie.spinebound.core.IoDispatcher
import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.db.dao.CoverChange
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

// Stands for a cover not read yet, as after an import: the backup file carries none.
const val COVER_PENDING = "pending"

internal suspend fun CoverStore.needsCover(path: String?): Boolean =
    path != null && (path == COVER_PENDING || !exists(path))

// As setReadCover, for a change written later with others. Null leaves the cover as it is, to be tried again.
internal suspend fun CoverStore.coverChange(id: Long, previous: String?, cover: ByteArray?): CoverChange? {
    if (cover == null) return CoverChange(id, previous, null)
    return save(cover)?.let { CoverChange(id, previous, it) }
}

// With no cover to read the book stops waiting for one. A cover that cannot be written is tried again later.
internal suspend fun BookDao.setReadCover(coverStore: CoverStore, id: Long, cover: ByteArray?) {
    if (cover == null) setCoverPath(id, null) else coverStore.save(cover)?.let { setCoverPath(id, it) }
}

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
