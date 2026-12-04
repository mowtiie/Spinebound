package com.mowtiie.spinebound.data.repository

import com.mowtiie.spinebound.core.DefaultDispatcher
import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.db.dao.WatchedFolderDao
import com.mowtiie.spinebound.data.db.entity.WatchedFolderEntity
import com.mowtiie.spinebound.data.importer.DocumentSource
import com.mowtiie.spinebound.data.importer.LibraryLock
import com.mowtiie.spinebound.data.importer.PermissionResult
import com.mowtiie.spinebound.data.importer.releaseUnusedFolderPermissions
import com.mowtiie.spinebound.domain.model.WatchedFolder
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

interface FolderRepository {
    // By name.
    fun observe(): Flow<List<WatchedFolder>>

    suspend fun add(treeUri: String): PermissionResult

    // Stops watching a folder. Its books stay, or leave the library until they are added again. Files are
    // never touched.
    suspend fun remove(id: Long, removeBooks: Boolean)

    // Gives up the permission for a picked file that no book is read through.
    suspend fun releaseIfUnused(uri: String)
}

class DefaultFolderRepository @Inject constructor(
    private val folderDao: WatchedFolderDao,
    private val bookDao: BookDao,
    private val documentSource: DocumentSource,
    private val lock: LibraryLock,
    @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher
) : FolderRepository {
    override fun observe(): Flow<List<WatchedFolder>> = folderDao.observeAll()
        .map { folders ->
            folders.map {
                val path = documentSource.displayPath(it.treeUri)
                WatchedFolder(it.id, it.treeUri, it.displayName, it.lastScannedAt, path)
            }
        }
        .flowOn(dispatcher)

    override suspend fun add(treeUri: String): PermissionResult = lock.withLock {
        val result = documentSource.takePermission(treeUri)
        if (result == PermissionResult.GRANTED) {
            folderDao.insert(
                WatchedFolderEntity(treeUri = treeUri, displayName = documentSource.folderName(treeUri))
            )
        }
        result
    }

    // Finishes even if the screen that asked is left while it waits for a scan or import to let go.
    override suspend fun remove(id: Long, removeBooks: Boolean) = withContext(NonCancellable + dispatcher) {
        lock.withLock {
            val folder = folderDao.getAll().firstOrNull { it.id == id } ?: return@withLock
            // Books already removed by hand stay as they are, unless Undo could still bring them back.
            val removed = if (removeBooks) {
                bookDao.getAll()
                    .filter { it.folderId == id && (!it.isRemoved || it.id in lock.awaitingUndo) }
                    .map { it.id }
            } else {
                emptyList()
            }
            // The books left behind lose their folder, which the database does by itself.
            folderDao.deleteWithBooks(folder, removed)
            releaseUnusedFolderPermissions(folderDao, bookDao, documentSource, lock.awaitingUndo)
        }
    }

    override suspend fun releaseIfUnused(uri: String) {
        if (bookDao.getAll().none { it.uri == uri }) documentSource.releasePermission(uri)
    }
}
