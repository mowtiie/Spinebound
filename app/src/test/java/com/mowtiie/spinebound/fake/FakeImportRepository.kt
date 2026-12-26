package com.mowtiie.spinebound.fake

import com.mowtiie.spinebound.data.repository.ImportRepository
import com.mowtiie.spinebound.domain.model.ImportState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

class FakeImportRepository : ImportRepository {
    override suspend fun resume() = Unit

    override val isBusy = MutableStateFlow(false)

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

    // Completed by a test to end the scan.
    var scan = CompletableDeferred<Unit>()

    override suspend fun scanNow() {
        calls += "scan"
        scan.await()
    }

    override fun consumeSummary() {
        calls += "consume"
        state.value = state.value.copy(summary = null)
    }
}
