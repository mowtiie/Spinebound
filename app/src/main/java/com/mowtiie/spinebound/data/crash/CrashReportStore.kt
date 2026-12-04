package com.mowtiie.spinebound.data.crash

import android.content.Context
import android.net.Uri
import com.mowtiie.spinebound.core.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

interface CrashReportStore {
    // The report of the last crash, or null if there is none to show.
    suspend fun read(): String?

    suspend fun delete()

    // Writes the report to a document the user chose. False if it could not be written.
    suspend fun export(uri: String): Boolean
}

class FileCrashReportStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : CrashReportStore {
    override suspend fun read(): String? = withContext(dispatcher) {
        try {
            // A write cut short, as by a full disk, can leave an empty file, which is no report.
            crashReportFile(context).takeIf { it.exists() }?.readText()?.ifBlank { null }
        } catch (_: IOException) {
            null
        }
    }

    override suspend fun delete() {
        withContext(dispatcher) { crashReportFile(context).delete() }
    }

    override suspend fun export(uri: String): Boolean = withContext(dispatcher) {
        val report = read() ?: return@withContext false
        try {
            // "wt" empties a file that is being overwritten; plain "w" may leave its old end behind.
            val stream = context.contentResolver.openOutputStream(Uri.parse(uri), "wt")
                ?: return@withContext false
            stream.use { it.write(report.toByteArray()) }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Document providers throw all sorts, and a crash here would replace the report being saved.
            false
        }
    }
}
