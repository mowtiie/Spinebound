package com.mowtiie.spinebound.data.db

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mowtiie.spinebound.data.db.entity.BookEntity
import com.mowtiie.spinebound.data.db.entity.BookmarkEntity
import com.mowtiie.spinebound.data.db.entity.WatchedFolderEntity
import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Locator
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
abstract class DatabaseTest {
    protected lateinit var database: AppDatabase

    @Before
    fun openDatabase() {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .build()
    }

    @After
    fun closeDatabase() = database.close()

    protected fun book(uri: String = "content://books/1", addedAt: Long = 1, folderId: Long? = null) = BookEntity(
        uri = uri,
        title = "Middlemarch",
        fileSize = 1024,
        addedAt = addedAt,
        folderId = folderId
    )

    protected fun bookmark(bookId: Long, progression: Float = 0.5f) = BookmarkEntity(
        bookId = bookId,
        locatorJson = locator(progression).toJSON().toString(),
        progression = progression,
        createdAt = 1
    )

    protected fun folder(treeUri: String = "content://tree/books", name: String = "Books") =
        WatchedFolderEntity(treeUri = treeUri, displayName = name)

    protected fun locator(progression: Float = 0.5f): Locator = checkNotNull(
        Locator.fromJSON(
            JSONObject(
                """{"href":"chapter1.xhtml","type":"application/xhtml+xml",""" +
                    """"locations":{"totalProgression":$progression}}"""
            )
        )
    )
}
