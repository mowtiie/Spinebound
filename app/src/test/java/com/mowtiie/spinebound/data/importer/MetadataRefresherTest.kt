package com.mowtiie.spinebound.data.importer

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class MetadataRefresherTest : ImporterTest() {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private fun TestScope.refresher() = MetadataRefresher(
        database.bookDao(),
        metadata,
        covers,
        PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher(testScheduler)).backgroundScope,
            produceFile = { File(temporaryFolder.root, "refresh.preferences_pb") }
        ),
        lock
    )

    @Test
    fun `updates authors and adds missing covers once, keeping covers that worked`() = runTest {
        val bare = database.bookDao().insert(book(uri = "picker:a").copy(author = "Everyone"))
        val covered = database.bookDao().insert(book(uri = "picker:b").copy(coverPath = "covers/old.jpg"))
        metadata.add("picker:a", author = "Kenichi", cover = byteArrayOf(1))
        metadata.add("picker:b", author = "Tadashi Kubou", cover = byteArrayOf(2))
        val refresher = refresher()

        refresher.refreshOutdated()

        assertEquals("Kenichi", database.bookDao().getById(bare)?.author)
        assertEquals("covers/0.jpg", database.bookDao().getById(bare)?.coverPath)
        assertEquals("covers/old.jpg", database.bookDao().getById(covered)?.coverPath)

        metadata.add("picker:a", author = "Changed")
        refresher.refreshOutdated()
        assertEquals("Kenichi", database.bookDao().getById(bare)?.author)
    }

    @Test
    fun `leaves removed, missing and unreadable books alone`() = runTest {
        val removed = database.bookDao().insert(book(uri = "picker:removed").copy(isRemoved = true))
        val missing = database.bookDao().insert(book(uri = "picker:missing").copy(isMissing = true))
        val broken = database.bookDao().insert(book(uri = "picker:broken"))
        metadata.add("picker:removed", author = "New")
        metadata.add("picker:missing", author = "New")

        refresher().refreshOutdated()

        listOf(removed, missing, broken).forEach { assertNull(database.bookDao().getById(it)?.author) }
    }
}
