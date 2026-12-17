package com.mowtiie.spinebound.data.backup

import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.data.importer.ImporterTest
import com.mowtiie.spinebound.data.importer.PermissionResult
import com.mowtiie.spinebound.data.importer.releaseUnusedFolderPermissions
import com.mowtiie.spinebound.data.preferences.BackupPreferencesRepository
import com.mowtiie.spinebound.domain.model.AutoBackupSettings
import com.mowtiie.spinebound.domain.model.BackupFrequency
import com.mowtiie.spinebound.domain.model.BackupRunResult
import com.mowtiie.spinebound.fake.FakeBackupRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private const val FOLDER = "content://docs/tree/backups"

class AutoBackupRepositoryTest : ImporterTest() {
    private class FakePreferences : BackupPreferencesRepository {
        override val settings = MutableStateFlow(AutoBackupSettings())

        override suspend fun setEnabled(enabled: Boolean) = settings.update { it.copy(isEnabled = enabled) }

        override suspend fun setFolder(uri: String) = settings.update {
            if (it.folderUri == uri) it else it.copy(folderUri = uri, lastBackupAt = null, lastHash = null)
        }

        override suspend fun setFrequency(frequency: BackupFrequency) =
            settings.update { it.copy(frequency = frequency) }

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

    private class FakeFiles : BackupFiles {
        val names = mutableListOf<String>()
        var isListable = true
        var isWritable = true

        override suspend fun write(uri: String, text: String) = false

        override suspend fun read(uri: String): String? = null

        override suspend fun list(treeUri: String) = names.map { BackupDocument(it, it) }.takeIf { isListable }

        override suspend fun create(treeUri: String, name: String, text: String): Boolean {
            if (isWritable) names += name
            return isWritable
        }

        override suspend fun delete(uri: String) {
            names -= uri
        }
    }

    private class FakeScheduler : AutoBackupScheduler {
        val calls = mutableListOf<String>()

        override fun schedule(frequency: BackupFrequency, runNow: Boolean) {
            calls += "$frequency $runNow"
        }

        override fun cancel() {
            calls += "cancel"
        }
    }

    private class SteppingClock : Clock() {
        private var time = 0L

        override fun now(): Long {
            time += 1000
            return time
        }
    }

    private val preferences = FakePreferences()
    private val backups = FakeBackupRepository()
    private val files = FakeFiles()
    private val scheduler = FakeScheduler()
    private lateinit var repository: AutoBackupRepository

    @Before
    fun createRepository() {
        repository = DefaultAutoBackupRepository(
            preferences,
            backups,
            files,
            scheduler,
            documents,
            database.watchedFolderDao(),
            database.bookDao(),
            lock,
            SteppingClock()
        )
    }

    private val settings get() = preferences.settings.value

    @Test
    fun `choosing a folder turns backups on and schedules one right away`() = runTest {
        assertTrue(repository.chooseFolder(FOLDER))

        assertTrue(settings.isEnabled)
        assertTrue(repository.state.first().isFolderUsable)
        assertEquals(listOf("WEEKLY true"), scheduler.calls)
    }

    @Test
    fun `a folder that cannot be taken changes nothing`() = runTest {
        documents.permissionResult = PermissionResult.LIMIT_REACHED

        assertFalse(repository.chooseFolder(FOLDER))

        assertFalse(settings.isEnabled)
        assertTrue(scheduler.calls.isEmpty())
    }

    @Test
    fun `frequency and turning off reach the scheduler`() = runTest {
        repository.chooseFolder(FOLDER)

        repository.setFrequency(BackupFrequency.DAILY)
        repository.setEnabled(false)
        repository.setFrequency(BackupFrequency.MONTHLY)

        assertEquals(listOf("WEEKLY true", "DAILY false", "cancel"), scheduler.calls)
    }

    @Test
    fun `an unchanged library is not written again, unless asked for or the files are gone`() = runTest {
        repository.chooseFolder(FOLDER)

        repository.runScheduled()
        repository.runScheduled()
        assertEquals(1, files.names.size)

        repository.backUpNow()
        assertEquals(2, files.names.size)

        files.names.clear()
        repository.runScheduled()
        assertEquals(1, files.names.size)
    }

    @Test
    fun `an empty library is not written`() = runTest {
        repository.chooseFolder(FOLDER)
        backups.snapshot = BackupSnapshot("", "empty", isEmpty = true)

        assertEquals(BackupRunResult.NOTHING_TO_BACK_UP, repository.backUpNow())
        assertTrue(files.names.isEmpty())
    }

    @Test
    fun `only the newest automatic backups are kept, and other files are left alone`() = runTest {
        val others = listOf("spinebound-library-2020-01-01.json", "spinebound-auto-2000-01-01-000000 (1).json")
        files.names += others
        repository.chooseFolder(FOLDER)
        repository.setBackupsKept(2)

        repeat(4) { repository.backUpNow() }

        assertEquals(2, files.names.count { it !in others })
        assertTrue(files.names.containsAll(others))
    }

    @Test
    fun `failures are recorded and delete nothing`() = runTest {
        repository.chooseFolder(FOLDER)
        repository.setBackupsKept(1)
        repository.backUpNow()

        files.isWritable = false
        assertEquals(BackupRunResult.FAILED, repository.backUpNow())
        assertEquals(1, files.names.size)

        files.isListable = false
        assertEquals(BackupRunResult.FOLDER_UNAVAILABLE, repository.backUpNow())
        assertEquals(BackupRunResult.FOLDER_UNAVAILABLE, settings.lastResult)
    }

    @Test
    fun `scheduled runs do nothing when turned off`() = runTest {
        repository.chooseFolder(FOLDER)
        repository.setEnabled(false)

        repository.runScheduled()

        assertTrue(files.names.isEmpty())
    }

    @Test
    fun `the backup folder keeps its permission until another is chosen`() = runTest {
        repository.chooseFolder(FOLDER)
        releaseUnusedFolderPermissions(database.watchedFolderDao(), database.bookDao(), documents, emptySet())
        assertTrue(documents.released.isEmpty())

        repository.chooseFolder("content://docs/tree/other")

        assertEquals(listOf(FOLDER), documents.released)
    }
}
