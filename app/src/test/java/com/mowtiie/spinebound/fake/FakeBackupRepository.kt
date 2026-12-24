package com.mowtiie.spinebound.fake

import com.mowtiie.spinebound.data.backup.BackupRepository
import com.mowtiie.spinebound.data.backup.BackupSnapshot
import com.mowtiie.spinebound.domain.model.BackupOutcome

class FakeBackupRepository : BackupRepository {
    var outcome: BackupOutcome = BackupOutcome.Exported
    val calls = mutableListOf<String>()

    override suspend fun export(uri: String): BackupOutcome = outcome.also { calls += "export $uri" }

    var snapshot = BackupSnapshot("backup", "hash", isEmpty = false)

    override suspend fun snapshot(): BackupSnapshot = snapshot

    override suspend fun import(uri: String, restoreSettings: Boolean): BackupOutcome =
        outcome.also { calls += "import $uri" + if (restoreSettings) " with settings" else "" }
}
