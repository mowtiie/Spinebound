package com.mowtiie.spinebound.data.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.mowtiie.spinebound.domain.model.BackupFrequency
import com.mowtiie.spinebound.fake.FakeAutoBackupRepository
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AutoBackupWorkTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun initializeWorkManager() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
    }

    private fun infos(): List<WorkInfo> = WorkManager.getInstance(context).getWorkInfosForUniqueWork(NAME).get()

    @Test
    fun `scheduling repeats at the chosen interval, as one piece of work`() {
        val scheduler = WorkManagerAutoBackupScheduler(context)

        scheduler.schedule(BackupFrequency.WEEKLY, runNow = true)

        val info = infos().single()
        assertEquals(WorkInfo.State.ENQUEUED, info.state)
        assertEquals(TimeUnit.DAYS.toMillis(7), info.periodicityInfo?.repeatIntervalMillis)
    }

    @Test
    fun `changing the frequency updates the work and does not add another`() {
        val scheduler = WorkManagerAutoBackupScheduler(context)
        scheduler.schedule(BackupFrequency.WEEKLY, runNow = true)

        scheduler.schedule(BackupFrequency.DAILY, runNow = false)

        assertEquals(
            TimeUnit.DAYS.toMillis(1),
            infos().single {
                !it.state.isFinished
            }.periodicityInfo?.repeatIntervalMillis
        )
    }

    @Test
    fun `starting over replaces the work`() {
        val scheduler = WorkManagerAutoBackupScheduler(context)
        scheduler.schedule(BackupFrequency.WEEKLY, runNow = true)

        scheduler.schedule(BackupFrequency.MONTHLY, runNow = true)

        assertEquals(
            TimeUnit.DAYS.toMillis(30),
            infos().single {
                !it.state.isFinished
            }.periodicityInfo?.repeatIntervalMillis
        )
    }

    @Test
    fun `turning off cancels it`() {
        val scheduler = WorkManagerAutoBackupScheduler(context)
        scheduler.schedule(BackupFrequency.WEEKLY, runNow = true)

        scheduler.cancel()

        assertTrue(infos().all { it.state == WorkInfo.State.CANCELLED })
    }

    @Test
    fun `the worker runs the scheduled backup once and succeeds`() = runBlocking {
        val backups = FakeAutoBackupRepository()
        val factory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters
            ): ListenableWorker = AutoBackupWorker(appContext, workerParameters, backups)
        }
        val worker = TestListenableWorkerBuilder<AutoBackupWorker>(context).setWorkerFactory(factory).build()

        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertEquals(1, backups.scheduledRuns)
    }

    private companion object {
        const val NAME = "auto_backup"
    }
}
