package com.mowtiie.spinebound.data.crash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashReportTest {
    private val context = CrashContext("now", "app", "1.0.0 (2)", "Maker Phone", "17 (API 37)")

    @Test
    fun `drops messages that may name a file`() {
        listOf(
            "open failed: /storage/emulated/0/Light Novels/Some Title.epub",
            "No permission for content://com.android.externalstorage.documents/tree/primary%3ABooks",
            "Cannot read Some Title.epub",
            "Resource OEBPS\\Text\\map.xhtml is missing",
            "primary:Books is not a document",
            "No root for 1A2B-3C4D:My Folder",
            "Bad id home%3ASome Title",
            "Cannot parse Some Title.kepub"
        ).forEach { message ->
            assertEquals(message, "(message removed: it may name a file)", withoutFileNames(message))
        }
    }

    @Test
    fun `keeps messages that cannot name one`() {
        val message = "Index 5 out of bounds for length 3 in java.util.ArrayList"

        assertEquals(message, withoutFileNames(message))
    }

    @Test
    fun `lists the error and its causes in the form retrace reads`() {
        val cause = IllegalArgumentException("bad /sdcard/secret.epub")
        val report = buildCrashReport(context, "main", IllegalStateException("outer", cause))

        assertTrue(report.contains("Version: 1.0.0 (2)"))
        assertTrue(report.contains("java.lang.IllegalStateException: outer\n\tat "))
        assertTrue(report.contains("Caused by: java.lang.IllegalArgumentException: (message removed"))
        assertFalse(report.contains("secret"))
    }

    @Test
    fun `survives causes that loop`() {
        val first = RuntimeException("first")
        val second = RuntimeException("second", first)
        first.initCause(second)

        val report = buildCrashReport(context, "main", first)

        assertEquals(1, Regex("Caused by:").findAll(report).count())
    }

    @Test
    fun `a huge message does not push out the stack trace`() {
        val report = buildCrashReport(context, "main", IllegalStateException("word ".repeat(30_000)))

        assertTrue(report.contains("\tat "))
        assertTrue(report.length < 20_000)
    }
}
