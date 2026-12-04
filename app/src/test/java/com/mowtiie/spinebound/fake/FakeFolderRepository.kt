package com.mowtiie.spinebound.fake

import com.mowtiie.spinebound.data.importer.PermissionResult
import com.mowtiie.spinebound.data.repository.FolderRepository
import com.mowtiie.spinebound.domain.model.WatchedFolder
import kotlinx.coroutines.flow.MutableSharedFlow

class FakeFolderRepository : FolderRepository {
    val folders = MutableSharedFlow<List<WatchedFolder>>(replay = 1)
    val removed = mutableListOf<Pair<Long, Boolean>>()

    override fun observe() = folders

    override suspend fun add(treeUri: String) = error("Not used")

    override suspend fun remove(id: Long, removeBooks: Boolean) {
        removed += id to removeBooks
    }

    override suspend fun releaseIfUnused(uri: String) = error("Not used")
}
