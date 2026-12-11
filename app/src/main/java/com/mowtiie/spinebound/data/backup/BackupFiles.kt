package com.mowtiie.spinebound.data.backup

import android.content.Context
import android.net.Uri
import com.mowtiie.spinebound.core.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

// The documents the user picks to export to and import from.
interface BackupFiles {
    // False if it could not be written.
    suspend fun write(uri: String, text: String): Boolean

    // Null if it could not be read, or is far too large to be a backup.
    suspend fun read(uri: String): String?
}

class SafBackupFiles @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BackupFiles {
    override suspend fun write(uri: String, text: String): Boolean = withContext(dispatcher) {
        try {
            // "wt" truncates, so a shorter backup written over a longer one leaves nothing behind.
            context.contentResolver.openOutputStream(Uri.parse(uri), "wt")?.use { it.write(text.toByteArray()) } != null
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    override suspend fun read(uri: String): String? = withContext(dispatcher) {
        try {
            context.contentResolver.openInputStream(Uri.parse(uri))?.use { it.readAtMost(MAX_BYTES) }
                ?.toString(Charsets.UTF_8)
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    // Null when there is more than the limit.
    private fun InputStream.readAtMost(limit: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_SIZE)
        while (true) {
            val read = read(buffer)
            if (read < 0) return out.toByteArray()
            if (out.size() + read > limit) return null
            out.write(buffer, 0, read)
        }
    }

    private companion object {
        const val BUFFER_SIZE = 64 * 1024

        // Many thousands of books with bookmarks stay far below this.
        const val MAX_BYTES = 64 * 1024 * 1024
    }
}
