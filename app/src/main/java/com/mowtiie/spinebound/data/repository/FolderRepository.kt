package com.mowtiie.spinebound.data.repository

import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.db.dao.WatchedFolderDao
import com.mowtiie.spinebound.data.db.entity.WatchedFolderEntity
import com.mowtiie.spinebound.data.importer.DocumentSource
import com.mowtiie.spinebound.data.importer.PermissionResult
import javax.inject.Inject

class FolderRepository @Inject constructor(
    private val folderDao: WatchedFolderDao,
    private val bookDao: BookDao,
    private val documentSource: DocumentSource
) {
    suspend fun add(treeUri: String): PermissionResult {
        val result = documentSource.takePermission(treeUri)
        if (result == PermissionResult.GRANTED) {
            folderDao.insert(
                WatchedFolderEntity(treeUri = treeUri, displayName = documentSource.folderName(treeUri))
            )
        }
        return result
    }

    suspend fun releaseIfUnused(uri: String) {
        if (bookDao.getAll().none { it.uri == uri }) documentSource.releasePermission(uri)
    }
}
