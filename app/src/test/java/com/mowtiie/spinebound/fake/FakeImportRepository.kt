package com.mowtiie.spinebound.fake

import com.mowtiie.spinebound.data.repository.ImportRepository
import com.mowtiie.spinebound.domain.model.ImportState
import kotlinx.coroutines.flow.MutableStateFlow

class FakeImportRepository : ImportRepository {
    override val state = MutableStateFlow(ImportState())
    val calls = mutableListOf<String>()

    override fun importFiles(uris: List<String>) {
        calls += "files $uris"
    }

    override fun addFolder(treeUri: String) {
        calls += "folder $treeUri"
    }

    override fun rescan() {
        calls += "rescan"
    }

    override fun consumeSummary() {
        calls += "consume"
    }
}
