package com.mowtiie.spinebound.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// Robolectric supplies an SDK level; without one DataStore renames in a way that fails on Windows.
@RunWith(RobolectricTestRunner::class)
@OptIn(ExperimentalCoroutinesApi::class)
abstract class PreferencesTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    protected fun TestScope.createDataStore(): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        scope = TestScope(UnconfinedTestDispatcher(testScheduler)).backgroundScope,
        produceFile = { File(temporaryFolder.root, "test.preferences_pb") }
    )
}
