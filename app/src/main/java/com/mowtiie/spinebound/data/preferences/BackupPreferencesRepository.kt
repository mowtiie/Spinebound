package com.mowtiie.spinebound.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.mowtiie.spinebound.domain.model.AutoBackupSettings
import com.mowtiie.spinebound.domain.model.BackupFrequency
import com.mowtiie.spinebound.domain.model.BackupRunResult
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

// Kept apart from the app's settings. An export takes how automatic backup is set, but never the folder or how the
// runs went.
interface BackupPreferencesRepository {
    val settings: Flow<AutoBackupSettings>

    suspend fun setEnabled(enabled: Boolean)

    // Forgets what was written to the folder before.
    suspend fun setFolder(uri: String)

    suspend fun setFrequency(frequency: BackupFrequency)

    suspend fun setBackupsKept(count: Int)

    // hash is given only when a file was written.
    suspend fun recordRun(result: BackupRunResult, at: Long, hash: String? = null)
}

class DefaultBackupPreferencesRepository @Inject constructor(private val dataStore: DataStore<Preferences>) :
    BackupPreferencesRepository {
    override val settings: Flow<AutoBackupSettings> = dataStore.safeData()
        .map { it.toSettings() }
        .distinctUntilChanged()

    override suspend fun setEnabled(enabled: Boolean) {
        dataStore.edit { it[ENABLED] = enabled }
    }

    override suspend fun setFolder(uri: String) {
        dataStore.edit {
            if (it[FOLDER] == uri) return@edit
            it[FOLDER] = uri
            it.remove(LAST_BACKUP_AT)
            it.remove(LAST_HASH)
            it.remove(LAST_RUN_AT)
            it.remove(LAST_RESULT)
        }
    }

    override suspend fun setFrequency(frequency: BackupFrequency) {
        dataStore.edit { it[FREQUENCY] = frequency.name }
    }

    override suspend fun setBackupsKept(count: Int) {
        dataStore.edit { it[KEPT] = count }
    }

    override suspend fun recordRun(result: BackupRunResult, at: Long, hash: String?) {
        dataStore.edit {
            it[LAST_RUN_AT] = at
            it[LAST_RESULT] = result.name
            if (hash != null) {
                it[LAST_BACKUP_AT] = at
                it[LAST_HASH] = hash
            }
        }
    }

    private fun Preferences.toSettings(): AutoBackupSettings {
        val defaults = AutoBackupSettings()
        return AutoBackupSettings(
            isEnabled = this[ENABLED] ?: defaults.isEnabled,
            folderUri = this[FOLDER],
            frequency = enum(FREQUENCY, defaults.frequency),
            backupsKept = this[KEPT]?.coerceAtLeast(1) ?: defaults.backupsKept,
            lastBackupAt = this[LAST_BACKUP_AT],
            lastHash = this[LAST_HASH],
            lastRunAt = this[LAST_RUN_AT],
            lastResult = BackupRunResult.entries.firstOrNull { it.name == this[LAST_RESULT] }
        )
    }

    companion object {
        const val KEY_ENABLED = "auto_backup_enabled"
        const val KEY_FOLDER = "auto_backup_folder"
        const val KEY_FREQUENCY = "auto_backup_frequency"
        const val KEY_KEPT = "auto_backup_kept"
        const val KEY_LAST_BACKUP_AT = "auto_backup_last_backup_at"
        const val KEY_LAST_HASH = "auto_backup_last_hash"
        const val KEY_LAST_RUN_AT = "auto_backup_last_run_at"
        const val KEY_LAST_RESULT = "auto_backup_last_result"

        private val ENABLED = booleanPreferencesKey(KEY_ENABLED)
        private val FOLDER = stringPreferencesKey(KEY_FOLDER)
        private val FREQUENCY = stringPreferencesKey(KEY_FREQUENCY)
        private val KEPT = intPreferencesKey(KEY_KEPT)
        private val LAST_BACKUP_AT = longPreferencesKey(KEY_LAST_BACKUP_AT)
        private val LAST_HASH = stringPreferencesKey(KEY_LAST_HASH)
        private val LAST_RUN_AT = longPreferencesKey(KEY_LAST_RUN_AT)
        private val LAST_RESULT = stringPreferencesKey(KEY_LAST_RESULT)
    }
}
