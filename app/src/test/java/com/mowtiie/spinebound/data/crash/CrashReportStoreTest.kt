package com.mowtiie.spinebound.data.crash

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CrashReportStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val store = FileCrashReportStore(context, Dispatchers.Unconfined)

    @Test
    fun `reads the report until it is deleted`() = runTest {
        crashReportFile(context).writeText("report")

        assertEquals("report", store.read())
        store.delete()
        assertNull(store.read())
    }

    @Test
    fun `an empty file is no report`() = runTest {
        crashReportFile(context).writeText("")

        assertNull(store.read())
    }

    @Test
    fun `an export that cannot be written fails without throwing`() = runTest {
        crashReportFile(context).writeText("report")

        assertFalse(store.export("content://no.such.provider/document"))
        assertEquals("report", store.read())
    }
}
