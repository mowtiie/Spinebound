package com.mowtiie.spinebound.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import com.mowtiie.spinebound.core.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

data class BackupDocument(val uri: String, val name: String)

// The documents the user picks to export to and import from, and the folder for automatic backups.
interface BackupFiles {
    // False if it could not be written.
    suspend fun write(uri: String, text: String): Boolean

    // Null if it could not be read, or is far too large to be a backup.
    suspend fun read(uri: String): String?

    // The files directly in the folder, or null when it cannot be listed.
    suspend fun list(treeUri: String): List<BackupDocument>?

    // False if it could not be written, leaving no file behind.
    suspend fun create(treeUri: String, name: String, text: String): Boolean

    suspend fun delete(uri: String)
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

    // Providers throw all kinds of things, none of which is worth a crash.
    override suspend fun list(treeUri: String): List<BackupDocument>? = withContext(dispatcher) {
        runCatching {
            val tree = Uri.parse(treeUri)
            val children =
                DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME)
            context.contentResolver.query(children, columns, null, null, null)?.use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        val uri = DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(0))
                        add(BackupDocument(uri.toString(), cursor.getString(1).orEmpty()))
                    }
                }
            }
        }.getOrNull()
    }

    override suspend fun create(treeUri: String, name: String, text: String): Boolean = withContext(dispatcher) {
        val created = runCatching {
            val tree = Uri.parse(treeUri)
            val folder = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            DocumentsContract.createDocument(context.contentResolver, folder, MIME_TYPE, name)
        }.getOrNull() ?: return@withContext false
        val isWritten = runCatching { write(created.toString(), text) }.getOrDefault(false)
        if (!isWritten) delete(created.toString())
        isWritten
    }

    override suspend fun delete(uri: String) {
        withContext(dispatcher) {
            runCatching { DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(uri)) }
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
        const val MIME_TYPE = "application/json"

        // Many thousands of books with bookmarks stay far below this.
        const val MAX_BYTES = 64 * 1024 * 1024
    }
}
