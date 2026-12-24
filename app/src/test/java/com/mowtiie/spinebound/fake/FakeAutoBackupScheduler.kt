package com.mowtiie.spinebound.fake

import com.mowtiie.spinebound.data.backup.AutoBackupScheduler
import com.mowtiie.spinebound.domain.model.BackupFrequency

class FakeAutoBackupScheduler : AutoBackupScheduler {
    val calls = mutableListOf<String>()

    override fun schedule(frequency: BackupFrequency, runNow: Boolean) {
        calls += "$frequency $runNow"
    }

    override fun cancel() {
        calls += "cancel"
    }
}
