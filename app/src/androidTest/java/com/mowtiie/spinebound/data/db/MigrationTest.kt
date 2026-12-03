package com.mowtiie.spinebound.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test
    fun migrate1To2_keepsBooksAndBookmarks_andMarksNothingRemoved() {
        helper.createDatabase(DATABASE, 1).use { database ->
            database.execSQL(
                "INSERT INTO books (id, uri, title, file_size, added_at, progression, locator_json, " +
                    "is_finished, is_missing) VALUES (1, 'content://books/1', 'Middlemarch', 1024, 5, 0.5, '{}', 0, 0)"
            )
            database.execSQL(
                "INSERT INTO bookmarks (id, book_id, locator_json, progression, created_at) VALUES (1, 1, '{}', 0.5, 6)"
            )
        }

        helper.runMigrationsAndValidate(DATABASE, 2, true).use { database ->
            database.query("SELECT title, progression, is_removed FROM books").use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                assertEquals("Middlemarch", cursor.getString(0))
                assertEquals(0.5f, cursor.getFloat(1), 0f)
                assertEquals(0, cursor.getInt(2))
            }
            database.query("SELECT COUNT(*) FROM bookmarks").use { cursor ->
                cursor.moveToFirst()
                assertEquals(1, cursor.getInt(0))
            }
        }
    }

    private companion object {
        const val DATABASE = "migration-test"
    }
}
