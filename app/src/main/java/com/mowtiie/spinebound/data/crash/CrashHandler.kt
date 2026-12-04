package com.mowtiie.spinebound.data.crash

import android.content.Context
import android.os.Build
import com.mowtiie.spinebound.BuildConfig
import java.io.File
import java.util.Date

private const val REPORT_FILE = "last_crash.txt"

// Not part of the Android backup, which only takes the database and preferences.
fun crashReportFile(context: Context): File = File(context.filesDir, REPORT_FILE)

// Saves a report of an uncaught error, then lets the app crash as it would have. Nothing is sent anywhere.
class CrashHandler private constructor(
    private val context: Context,
    private val previous: Thread.UncaughtExceptionHandler?
) : Thread.UncaughtExceptionHandler {
    override fun uncaughtException(thread: Thread, error: Throwable) {
        try {
            val details = CrashContext(
                time = Date().toString(),
                packageName = context.packageName,
                version = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                device = "${Build.MANUFACTURER} ${Build.MODEL}",
                android = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
            )
            crashReportFile(context).writeText(buildCrashReport(details, thread.name, error))
        } catch (_: Throwable) {
            // A failure here must never hide the crash itself.
        }
        previous?.uncaughtException(thread, error)
    }

    companion object {
        // Called before anything else starts, so that a crash during startup is caught too.
        fun install(context: Context) {
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler(CrashHandler(context, previous))
        }
    }
}
