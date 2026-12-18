package com.mowtiie.spinebound.data.preferences

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.mowtiie.spinebound.domain.model.AutoBackupSettings
import com.mowtiie.spinebound.domain.model.BackupFrequency
import com.mowtiie.spinebound.domain.model.BackupRunResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupPreferencesRepositoryTest : PreferencesTest() {
    private val folder = "content://docs/tree/backups"

    @Test
    fun `starts off, weekly, keeping five, with nothing recorded`() = runTest {
        val repository = DefaultBackupPreferencesRepository(createDataStore())

        assertEquals(AutoBackupSettings(), repository.settings.first())
    }

    @Test
    fun `each setting is stored`() = runTest {
        val repository = DefaultBackupPreferencesRepository(createDataStore())

        repository.setEnabled(true)
        repository.setFolder(folder)
        repository.setFrequency(BackupFrequency.MONTHLY)
        repository.setBackupsKept(10)

        assertEquals(
            AutoBackupSettings(true, folder, BackupFrequency.MONTHLY, 10),
            repository.settings.first()
        )
    }

    @Test
    fun `a run records its time and result, and what was written only when something was`() = runTest {
        val repository = DefaultBackupPreferencesRepository(createDataStore())
        repository.setFolder(folder)

        repository.recordRun(BackupRunResult.BACKED_UP, at = 100, hash = "abc")
        repository.recordRun(BackupRunResult.FAILED, at = 200)

        val settings = repository.settings.first()
        assertEquals(200L, settings.lastRunAt)
        assertEquals(BackupRunResult.FAILED, settings.lastResult)
        // The last backup that was really written is still the one at 100.
        assertEquals(100L, settings.lastBackupAt)
        assertEquals("abc", settings.lastHash)
    }

    @Test
    fun `the same folder keeps what was recorded, another forgets it`() = runTest {
        val repository = DefaultBackupPreferencesRepository(createDataStore())
        repository.setFolder(folder)
        repository.recordRun(BackupRunResult.BACKED_UP, at = 100, hash = "abc")

        repository.setFolder(folder)
        assertEquals("abc", repository.settings.first().lastHash)

        repository.setFolder("content://docs/tree/other")
        val settings = repository.settings.first()
        assertEquals("content://docs/tree/other", settings.folderUri)
        assertNull(settings.lastHash)
        assertNull(settings.lastBackupAt)
        assertNull(settings.lastRunAt)
        assertNull(settings.lastResult)
    }

    @Test
    fun `values that are not understood fall back to the defaults`() = runTest {
        val dataStore = createDataStore()
        dataStore.edit {
            it[stringPreferencesKey(DefaultBackupPreferencesRepository.KEY_FREQUENCY)] = "HOURLY"
            it[stringPreferencesKey(DefaultBackupPreferencesRepository.KEY_LAST_RESULT)] = "EXPLODED"
            it[intPreferencesKey(DefaultBackupPreferencesRepository.KEY_KEPT)] = 0
        }

        val settings = DefaultBackupPreferencesRepository(dataStore).settings.first()

        assertEquals(BackupFrequency.WEEKLY, settings.frequency)
        assertNull(settings.lastResult)
        // Keeping none would delete every backup.
        assertEquals(1, settings.backupsKept)
    }
}
