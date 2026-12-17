package com.mowtiie.spinebound.data.importer

import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.db.dao.WatchedFolderDao

// Whether the document at uri is read through the permission held for the folder.
fun isInFolder(uri: String, treeUri: String): Boolean = uri.startsWith("$treeUri/document/")

// Whether the document came from a folder, watched or not, rather than from the file picker.
fun isFolderDocument(uri: String): Boolean = "/tree/" in uri && "/document/" in uri

private fun isFolder(uri: String): Boolean = "/tree/" in uri && "/document/" !in uri

// A folder that is no longer watched keeps its permission while a book is still read through it, and the backup
// folder, the one held for writing, is always kept. Call with the
// library lock held, so a folder being added or a book being restored is not missed.
suspend fun releaseUnusedFolderPermissions(
    folderDao: WatchedFolderDao,
    bookDao: BookDao,
    documentSource: DocumentSource,
    awaitingUndo: Set<Long>
) {
    val watched = folderDao.getAll().map { it.treeUri }.toSet()
    val uris = bookDao.getAll().filter { !it.isRemoved || it.id in awaitingUndo }.map { it.uri }
    documentSource.heldPermissions()
        .filter { held -> isFolder(held) && held !in watched && uris.none { isInFolder(it, held) } }
        .filterNot(documentSource::isWritable)
        .forEach { documentSource.releasePermission(it) }
}
