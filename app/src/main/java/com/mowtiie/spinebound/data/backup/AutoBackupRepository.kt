package com.mowtiie.spinebound.data.backup

import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.db.dao.WatchedFolderDao
import com.mowtiie.spinebound.data.importer.DocumentSource
import com.mowtiie.spinebound.data.importer.LibraryLock
import com.mowtiie.spinebound.data.importer.PermissionResult
import com.mowtiie.spinebound.data.importer.releaseUnusedFolderPermissions
import com.mowtiie.spinebound.data.preferences.BackupPreferencesRepository
import com.mowtiie.spinebound.domain.model.AutoBackupSettings
import com.mowtiie.spinebound.domain.model.AutoBackupState
import com.mowtiie.spinebound.domain.model.BackupFrequency
import com.mowtiie.spinebound.domain.model.BackupRunResult
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val AUTO_BACKUP_NAME = Regex("""spinebound-auto-\d{4}-\d{2}-\d{2}-\d{6}\.json""")

private val NAME_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss", Locale.ROOT)

interface AutoBackupRepository {
    val state: Flow<AutoBackupState>

    // Takes the folder, turns automatic backups on and backs up. False if the folder cannot be used.
    suspend fun chooseFolder(uri: String): Boolean

    // Turning it on needs a folder that is already usable.
    suspend fun setEnabled(enabled: Boolean)

    suspend fun setFrequency(frequency: BackupFrequency)

    suspend fun setBackupsKept(count: Int)

    // Writes a backup even if nothing has changed.
    suspend fun backUpNow(): BackupRunResult

    // Does nothing when turned off.
    suspend fun runScheduled()
}

class DefaultAutoBackupRepository @Inject constructor(
    private val preferences: BackupPreferencesRepository,
    private val backups: BackupRepository,
    private val files: BackupFiles,
    private val scheduler: AutoBackupScheduler,
    private val documentSource: DocumentSource,
    private val folderDao: WatchedFolderDao,
    private val bookDao: BookDao,
    private val lock: LibraryLock,
    private val clock: Clock
) : AutoBackupRepository {
    private val running = MutableStateFlow(false)

    // One backup at a time, so the scheduled one sees what "Back up now" just wrote.
    private val runLock = Mutex()

    override val state: Flow<AutoBackupState> = combine(preferences.settings, running) { settings, isRunning ->
        val folder = settings.folderUri
        AutoBackupState(
            settings = settings,
            folderPath = folder?.let(documentSource::displayPath),
            isFolderUsable = folder != null && documentSource.isWritable(folder),
            isRunning = isRunning
        )
    }

    override suspend fun chooseFolder(uri: String): Boolean {
        if (documentSource.takeWritePermission(uri) != PermissionResult.GRANTED) return false
        val old = preferences.settings.first().folderUri
        preferences.setFolder(uri)
        preferences.setEnabled(true)
        if (old != null && old != uri) release(old)
        scheduler.schedule(preferences.settings.first().frequency, runNow = true)
        return true
    }

    override suspend fun setEnabled(enabled: Boolean) {
        preferences.setEnabled(enabled)
        if (enabled) {
            scheduler.schedule(preferences.settings.first().frequency, runNow = true)
        } else {
            scheduler.cancel()
        }
    }

    override suspend fun setFrequency(frequency: BackupFrequency) {
        preferences.setFrequency(frequency)
        if (preferences.settings.first().isEnabled) scheduler.schedule(frequency, runNow = false)
    }

    override suspend fun setBackupsKept(count: Int) = preferences.setBackupsKept(count)

    override suspend fun backUpNow(): BackupRunResult =
        runLock.withLock { run(preferences.settings.first(), isForced = true) }

    override suspend fun runScheduled() {
        runLock.withLock {
            val settings = preferences.settings.first()
            if (settings.isEnabled) run(settings, isForced = false)
        }
    }

    // The folder may still be watched or hold books, and is then kept for reading.
    private suspend fun release(folder: String) {
        documentSource.releaseWritePermission(folder)
        lock.withLock { releaseUnusedFolderPermissions(folderDao, bookDao, documentSource, lock.awaitingUndo) }
    }

    // Finishes once started, so that leaving the screen does not leave half a file behind.
    private suspend fun run(settings: AutoBackupSettings, isForced: Boolean) = withContext(NonCancellable) {
        running.value = true
        try {
            write(settings, isForced)
        } finally {
            running.value = false
        }
    }

    private suspend fun write(settings: AutoBackupSettings, isForced: Boolean): BackupRunResult {
        val now = clock.now()
        suspend fun record(result: BackupRunResult, hash: String? = null) =
            result.also { preferences.recordRun(it, now, hash) }

        val folder = settings.folderUri?.takeIf(documentSource::isWritable)
        val existing = folder?.let { files.list(it) }
        if (folder == null || existing == null) return record(BackupRunResult.FOLDER_UNAVAILABLE)
        val snapshot = backups.snapshot()
        if (snapshot.isEmpty) return record(BackupRunResult.NOTHING_TO_BACK_UP)
        val hasBackup = existing.any { AUTO_BACKUP_NAME.matches(it.name) }
        if (!isForced && hasBackup && snapshot.hash == settings.lastHash) return record(BackupRunResult.BACKED_UP)
        val time = NAME_TIME.format(Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()))
        if (!files.create(folder, "spinebound-auto-$time.json", snapshot.text)) return record(BackupRunResult.FAILED)
        prune(folder, settings.backupsKept)
        return record(BackupRunResult.BACKED_UP, snapshot.hash)
    }

    // Only files this made: the dated names sort oldest to newest.
    private suspend fun prune(folder: String, kept: Int) {
        files.list(folder).orEmpty()
            .filter { AUTO_BACKUP_NAME.matches(it.name) }
            .sortedByDescending { it.name }
            .drop(kept)
            .forEach { files.delete(it.uri) }
    }
}
