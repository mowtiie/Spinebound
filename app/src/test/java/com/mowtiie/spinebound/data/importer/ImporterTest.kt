package com.mowtiie.spinebound.data.importer

import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.data.db.DatabaseTest
import com.mowtiie.spinebound.fake.FakeCoverStore
import com.mowtiie.spinebound.fake.FakeDocumentSource
import com.mowtiie.spinebound.fake.FakeMetadataReader
import org.junit.Before

abstract class ImporterTest : DatabaseTest() {
    protected val documents = FakeDocumentSource()
    protected val metadata = FakeMetadataReader()
    protected val covers = FakeCoverStore()
    protected val lock = LibraryLock()
    protected lateinit var importer: BookImporter

    @Before
    fun createImporter() {
        importer =
            BookImporter(database.bookDao(), database.watchedFolderDao(), documents, metadata, covers, Clock(), lock)
    }

    // A readable EPUB at the given URI.
    protected fun epub(uri: String, title: String = "Middlemarch", size: Long = 100): DocumentInfo {
        metadata.add(uri, title = title)
        return documents.file(uri, size)
    }

    protected suspend fun books() = database.bookDao().getAll()
}
