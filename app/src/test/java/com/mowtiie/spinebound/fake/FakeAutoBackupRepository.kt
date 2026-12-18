package com.mowtiie.spinebound.fake

import com.mowtiie.spinebound.data.backup.AutoBackupRepository
import com.mowtiie.spinebound.domain.model.AutoBackupState
import com.mowtiie.spinebound.domain.model.BackupFrequency
import com.mowtiie.spinebound.domain.model.BackupRunResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeAutoBackupRepository : AutoBackupRepository {
    override val state = MutableStateFlow(AutoBackupState())
    var result = BackupRunResult.BACKED_UP
    var isFolderAccepted = true

    override suspend fun chooseFolder(uri: String): Boolean {
        if (isFolderAccepted) {
            state.update { it.copy(settings = it.settings.copy(isEnabled = true, folderUri = uri)) }
        }
        return isFolderAccepted
    }

    override suspend fun setEnabled(enabled: Boolean) =
        state.update { it.copy(settings = it.settings.copy(isEnabled = enabled)) }

    override suspend fun setFrequency(frequency: BackupFrequency) =
        state.update { it.copy(settings = it.settings.copy(frequency = frequency)) }

    override suspend fun setBackupsKept(count: Int) =
        state.update { it.copy(settings = it.settings.copy(backupsKept = count)) }

    override suspend fun backUpNow(): BackupRunResult = result

    var scheduledRuns = 0

    override suspend fun runScheduled() {
        scheduledRuns++
    }
}
