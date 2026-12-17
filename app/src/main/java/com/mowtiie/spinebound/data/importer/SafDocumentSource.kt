package com.mowtiie.spinebound.data.importer

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import com.mowtiie.spinebound.core.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

class SafDocumentSource @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : DocumentSource {
    private val resolver get() = context.contentResolver

    override suspend fun info(uri: String): DocumentInfo? = withContext(dispatcher) {
        // Providers throw a range of exceptions for deleted files and revoked permissions.
        runCatching {
            resolver.query(
                Uri.parse(uri),
                arrayOf(Document.COLUMN_DISPLAY_NAME, Document.COLUMN_SIZE),
                null,
                null,
                null
            )
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        DocumentInfo(uri, cursor.getString(0).orEmpty(), cursor.getLong(1))
                    } else {
                        null
                    }
                }
        }.getOrNull()
    }

    override suspend fun listEpubs(treeUri: String): List<DocumentInfo>? = withContext(dispatcher) {
        try {
            val tree = Uri.parse(treeUri)
            val found = mutableListOf<DocumentInfo>()
            val pending = ArrayDeque(listOf(DocumentsContract.getTreeDocumentId(tree)))
            val visited = mutableSetOf<String>()
            while (pending.isNotEmpty()) {
                ensureActive()
                val folderId = pending.removeFirst()
                if (!visited.add(folderId)) continue
                val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, folderId)
                val cursor = resolver.query(children, CHILD_COLUMNS, null, null, null) ?: return@withContext null
                cursor.use {
                    while (it.moveToNext()) {
                        val id = it.getString(0)
                        val name = it.getString(1).orEmpty()
                        val mimeType = it.getString(2)
                        when {
                            mimeType == Document.MIME_TYPE_DIR -> pending.add(id)

                            mimeType == EPUB_MIME_TYPE || name.endsWith(".epub", ignoreCase = true) -> {
                                val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id).toString()
                                found.add(DocumentInfo(uri, name, it.getLong(3)))
                            }
                        }
                    }
                }
            }
            found
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun folderName(treeUri: String): String = withContext(dispatcher) {
        val tree = Uri.parse(treeUri)
        val root = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        info(root.toString())?.name?.ifEmpty { null } ?: displayPath(treeUri)
    }

    override fun documentKey(uri: String): String = runCatching {
        val parsed = Uri.parse(uri)
        "${parsed.authority}/${DocumentsContract.getDocumentId(parsed)}"
    }.getOrDefault(uri)

    override fun displayPath(uri: String): String = runCatching {
        // External storage ids look like "primary:Books/title.epub".
        val parsed = Uri.parse(uri)
        val id = runCatching { DocumentsContract.getDocumentId(parsed) }
            .getOrElse { DocumentsContract.getTreeDocumentId(parsed) }
        id.substringAfter(':')
    }.getOrNull()?.ifEmpty { null } ?: Uri.decode(uri)

    override fun takePermission(uri: String): PermissionResult = take(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)

    override fun takeWritePermission(uri: String): PermissionResult =
        take(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)

    override fun releaseWritePermission(uri: String) {
        if (!isWritable(uri)) return
        runCatching {
            resolver.releasePersistableUriPermission(Uri.parse(uri), Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
    }

    override fun isWritable(uri: String): Boolean {
        val parsed = Uri.parse(uri)
        return resolver.persistedUriPermissions.any { it.uri == parsed && it.isWritePermission }
    }

    private fun take(uri: String, flags: Int): PermissionResult {
        val parsed = Uri.parse(uri)
        val held = resolver.persistedUriPermissions
        // Past its limit Android silently drops the oldest grant, which would break older books.
        if (held.size >= MAX_PERSISTED_GRANTS && held.none { it.uri == parsed }) return PermissionResult.LIMIT_REACHED
        return try {
            resolver.takePersistableUriPermission(parsed, flags)
            PermissionResult.GRANTED
        } catch (_: SecurityException) {
            PermissionResult.FAILED
        }
    }

    override fun releasePermission(uri: String) {
        val parsed = Uri.parse(uri)
        if (resolver.persistedUriPermissions.none { it.uri == parsed }) return
        runCatching { resolver.releasePersistableUriPermission(parsed, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }

    override fun heldPermissions(): List<String> = resolver.persistedUriPermissions.map { it.uri.toString() }

    private companion object {
        const val EPUB_MIME_TYPE = "application/epub+zip"
        val MAX_PERSISTED_GRANTS = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) 512 else 128
        val CHILD_COLUMNS = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE
        )
    }
}
