package com.mowtiie.spinebound.di

import com.mowtiie.spinebound.data.backup.AutoBackupRepository
import com.mowtiie.spinebound.data.backup.AutoBackupScheduler
import com.mowtiie.spinebound.data.backup.BackupFiles
import com.mowtiie.spinebound.data.backup.BackupRepository
import com.mowtiie.spinebound.data.backup.DefaultAutoBackupRepository
import com.mowtiie.spinebound.data.backup.DefaultBackupRepository
import com.mowtiie.spinebound.data.backup.SafBackupFiles
import com.mowtiie.spinebound.data.backup.WorkManagerAutoBackupScheduler
import com.mowtiie.spinebound.data.crash.CrashReportStore
import com.mowtiie.spinebound.data.crash.FileCrashReportStore
import com.mowtiie.spinebound.data.importer.ContentCoverImageReader
import com.mowtiie.spinebound.data.importer.CoverExporter
import com.mowtiie.spinebound.data.importer.CoverImageReader
import com.mowtiie.spinebound.data.importer.CoverStore
import com.mowtiie.spinebound.data.importer.DocumentSource
import com.mowtiie.spinebound.data.importer.FileCoverStore
import com.mowtiie.spinebound.data.importer.ImportKeepAlive
import com.mowtiie.spinebound.data.importer.MediaStoreCoverExporter
import com.mowtiie.spinebound.data.importer.SafDocumentSource
import com.mowtiie.spinebound.data.importer.ScanRunner
import com.mowtiie.spinebound.data.importer.ScanScheduler
import com.mowtiie.spinebound.data.importer.WorkManagerImportKeepAlive
import com.mowtiie.spinebound.data.network.DefaultOnlineCoverFinder
import com.mowtiie.spinebound.data.network.OnlineCoverFinder
import com.mowtiie.spinebound.data.preferences.AppPreferencesRepository
import com.mowtiie.spinebound.data.preferences.BackupPreferencesRepository
import com.mowtiie.spinebound.data.preferences.DefaultAppPreferencesRepository
import com.mowtiie.spinebound.data.preferences.DefaultBackupPreferencesRepository
import com.mowtiie.spinebound.data.preferences.DefaultReaderPreferencesRepository
import com.mowtiie.spinebound.data.preferences.ReaderPreferencesRepository
import com.mowtiie.spinebound.data.readaloud.ReadAloudHost
import com.mowtiie.spinebound.data.readaloud.ReadiumSpeechEngine
import com.mowtiie.spinebound.data.readaloud.ServiceReadAloudHost
import com.mowtiie.spinebound.data.readaloud.SpeechEngine
import com.mowtiie.spinebound.data.readium.PublicationMetadataReader
import com.mowtiie.spinebound.data.readium.ReadiumMetadataReader
import com.mowtiie.spinebound.data.repository.BookRepository
import com.mowtiie.spinebound.data.repository.BookmarkRepository
import com.mowtiie.spinebound.data.repository.DefaultBookRepository
import com.mowtiie.spinebound.data.repository.DefaultBookmarkRepository
import com.mowtiie.spinebound.data.repository.DefaultFolderRepository
import com.mowtiie.spinebound.data.repository.DefaultHighlightRepository
import com.mowtiie.spinebound.data.repository.DefaultImportRepository
import com.mowtiie.spinebound.data.repository.DefaultReadingRepository
import com.mowtiie.spinebound.data.repository.FolderRepository
import com.mowtiie.spinebound.data.repository.HighlightRepository
import com.mowtiie.spinebound.data.repository.ImportRepository
import com.mowtiie.spinebound.data.repository.ReadingRepository
import com.mowtiie.spinebound.data.security.DeviceLock
import com.mowtiie.spinebound.data.security.KeyguardDeviceLock
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
interface RepositoryModule {
    @Binds
    @Singleton
    fun bindBookRepository(repository: DefaultBookRepository): BookRepository

    @Binds
    @Singleton
    fun bindAppPreferencesRepository(repository: DefaultAppPreferencesRepository): AppPreferencesRepository

    @Binds
    @Singleton
    fun bindReaderPreferencesRepository(repository: DefaultReaderPreferencesRepository): ReaderPreferencesRepository

    @Binds
    fun bindBookmarkRepository(repository: DefaultBookmarkRepository): BookmarkRepository

    @Binds
    fun bindHighlightRepository(repository: DefaultHighlightRepository): HighlightRepository

    @Binds
    fun bindFolderRepository(repository: DefaultFolderRepository): FolderRepository

    @Binds
    fun bindReadingRepository(repository: DefaultReadingRepository): ReadingRepository

    @Binds
    fun bindImportRepository(repository: DefaultImportRepository): ImportRepository

    @Binds
    fun bindDocumentSource(source: SafDocumentSource): DocumentSource

    @Binds
    fun bindCoverStore(store: FileCoverStore): CoverStore

    @Binds
    fun bindCoverImageReader(reader: ContentCoverImageReader): CoverImageReader

    @Binds
    fun bindCoverExporter(exporter: MediaStoreCoverExporter): CoverExporter

    @Binds
    fun bindOnlineCoverFinder(finder: DefaultOnlineCoverFinder): OnlineCoverFinder

    @Binds
    fun bindCrashReportStore(store: FileCrashReportStore): CrashReportStore

    @Binds
    fun bindScanScheduler(runner: ScanRunner): ScanScheduler

    @Binds
    fun bindImportKeepAlive(keepAlive: WorkManagerImportKeepAlive): ImportKeepAlive

    @Binds
    fun bindMetadataReader(reader: ReadiumMetadataReader): PublicationMetadataReader

    @Binds
    fun bindBackupRepository(repository: DefaultBackupRepository): BackupRepository

    @Binds
    fun bindBackupFiles(files: SafBackupFiles): BackupFiles

    @Binds
    @Singleton
    fun bindAutoBackupRepository(repository: DefaultAutoBackupRepository): AutoBackupRepository

    @Binds
    fun bindAutoBackupScheduler(scheduler: WorkManagerAutoBackupScheduler): AutoBackupScheduler

    @Binds
    @Singleton
    fun bindBackupPreferencesRepository(repository: DefaultBackupPreferencesRepository): BackupPreferencesRepository

    @Binds
    abstract fun bindDeviceLock(lock: KeyguardDeviceLock): DeviceLock

    @Binds
    abstract fun bindSpeechEngine(engine: ReadiumSpeechEngine): SpeechEngine

    @Binds
    abstract fun bindReadAloudHost(host: ServiceReadAloudHost): ReadAloudHost
}
