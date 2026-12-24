package com.mowtiie.spinebound.fake

import com.mowtiie.spinebound.data.preferences.BackupPreferencesRepository
import com.mowtiie.spinebound.domain.model.AutoBackupSettings
import com.mowtiie.spinebound.domain.model.BackupFrequency
import com.mowtiie.spinebound.domain.model.BackupRunResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeBackupPreferencesRepository : BackupPreferencesRepository {
    override val settings = MutableStateFlow(AutoBackupSettings())

    override suspend fun setEnabled(enabled: Boolean) = settings.update { it.copy(isEnabled = enabled) }

    override suspend fun setFolder(uri: String) = settings.update {
        if (it.folderUri == uri) it else it.copy(folderUri = uri, lastBackupAt = null, lastHash = null)
    }

    override suspend fun setFrequency(frequency: BackupFrequency) = settings.update { it.copy(frequency = frequency) }

    override suspend fun setBackupsKept(count: Int) = settings.update { it.copy(backupsKept = count) }

    override suspend fun recordRun(result: BackupRunResult, at: Long, hash: String?) = settings.update {
        it.copy(
            lastRunAt = at,
            lastResult = result,
            lastBackupAt = if (hash != null) at else it.lastBackupAt,
            lastHash = hash ?: it.lastHash
        )
    }
}
