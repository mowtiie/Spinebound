package com.mowtiie.spinebound.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    @Test
    fun migrate2To3_keepsLibrary_andMarksNothingRemovedWithItsFolder() {
        helper.createDatabase(DATABASE, 2).use { database ->
            database.execSQL(
                "INSERT INTO watched_folders (id, tree_uri, display_name) VALUES (1, 'content://tree/books', 'Books')"
            )
            database.execSQL(
                "INSERT INTO books (id, uri, title, file_size, added_at, progression, locator_json, is_finished, " +
                    "is_missing, folder_id, is_removed) " +
                    "VALUES (1, 'content://books/1', 'Middlemarch', 1024, 5, 0.5, '{}', 0, 0, 1, 0), " +
                    "(2, 'content://books/2', 'Emma', 2048, 6, 0.0, NULL, 1, 1, NULL, 1)"
            )
            database.execSQL(
                "INSERT INTO bookmarks (id, book_id, locator_json, progression, created_at) VALUES (1, 1, '{}', 0.5, 7)"
            )
        }

        helper.runMigrationsAndValidate(DATABASE, 3, true).use { database ->
            database.query("SELECT title, folder_id, is_removed, removed_with_folder FROM books ORDER BY id")
                .use { cursor ->
                    assertEquals(2, cursor.count)
                    cursor.moveToFirst()
                    assertEquals("Middlemarch", cursor.getString(0))
                    assertEquals(1, cursor.getInt(1))
                    assertEquals(0, cursor.getInt(2))
                    assertEquals(0, cursor.getInt(3))
                    cursor.moveToNext()
                    assertEquals(1, cursor.getInt(2))
                    assertEquals(0, cursor.getInt(3))
                }
            database.query("SELECT COUNT(*) FROM bookmarks").use { cursor ->
                cursor.moveToFirst()
                assertEquals(1, cursor.getInt(0))
            }
        }
    }

    @Test
    fun migrate3To4_keepsBookmarks_withNoNote() {
        helper.createDatabase(DATABASE, 3).use { database ->
            database.execSQL(
                "INSERT INTO books (id, uri, title, file_size, added_at, progression, locator_json, is_finished, " +
                    "is_missing, folder_id, is_removed, removed_with_folder) " +
                    "VALUES (1, 'content://books/1', 'Middlemarch', 1024, 5, 0.5, '{}', 0, 0, NULL, 0, 0)"
            )
            database.execSQL(
                "INSERT INTO bookmarks (id, book_id, locator_json, chapter_title, snippet, progression, created_at) " +
                    "VALUES (1, 1, '{}', 'One', 'Some words', 0.5, 7)"
            )
        }

        helper.runMigrationsAndValidate(DATABASE, 4, true).use { database ->
            database.query("SELECT chapter_title, snippet, note FROM bookmarks").use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                assertEquals("One", cursor.getString(0))
                assertEquals("Some words", cursor.getString(1))
                assertTrue(cursor.isNull(2))
            }
        }
    }

    @Test
    fun migrate4To5_keepsBooks_notFavoriteAndUnrated() {
        helper.createDatabase(DATABASE, 4).use { database ->
            database.execSQL(
                "INSERT INTO books (id, uri, title, file_size, added_at, progression, locator_json, is_finished, " +
                    "is_missing, folder_id, is_removed, removed_with_folder) " +
                    "VALUES (1, 'content://books/1', 'Middlemarch', 1024, 5, 0.5, '{}', 1, 0, NULL, 0, 0)"
            )
        }

        helper.runMigrationsAndValidate(DATABASE, 5, true).use { database ->
            database.query("SELECT title, is_finished, is_favorite, rating FROM books").use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                assertEquals("Middlemarch", cursor.getString(0))
                assertEquals(1, cursor.getInt(1))
                assertEquals(0, cursor.getInt(2))
                assertTrue(cursor.isNull(3))
            }
        }
    }

    @Test
    fun migrate5To6_keepsBooksAndBookmarks_andStartsWithNoHighlights() {
        helper.createDatabase(DATABASE, 5).use { database ->
            database.execSQL(
                "INSERT INTO books (id, uri, title, file_size, added_at, progression, locator_json, is_finished, " +
                    "is_missing, folder_id, is_removed, removed_with_folder, is_favorite, rating) " +
                    "VALUES (1, 'content://books/1', 'Middlemarch', 1024, 5, 0.5, '{}', 0, 0, NULL, 0, 0, 1, 4)"
            )
            database.execSQL(
                "INSERT INTO bookmarks (id, book_id, locator_json, progression, created_at) VALUES (1, 1, '{}', 0.5, 7)"
            )
        }

        helper.runMigrationsAndValidate(DATABASE, 6, true).use { database ->
            database.query("SELECT COUNT(*) FROM books").use { cursor ->
                cursor.moveToFirst()
                assertEquals(1, cursor.getInt(0))
            }
            database.query("SELECT COUNT(*) FROM bookmarks").use { cursor ->
                cursor.moveToFirst()
                assertEquals(1, cursor.getInt(0))
            }
            database.query("SELECT COUNT(*) FROM highlights").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    @Test
    fun migrate6To7_keepsHighlights_asFilledOnes() {
        helper.createDatabase(DATABASE, 6).use { database ->
            database.execSQL(
                "INSERT INTO books (id, uri, title, file_size, added_at, progression, locator_json, is_finished, " +
                    "is_missing, folder_id, is_removed, removed_with_folder, is_favorite, rating) " +
                    "VALUES (1, 'content://books/1', 'Middlemarch', 1024, 5, 0.5, '{}', 0, 0, NULL, 0, 0, 0, NULL)"
            )
            database.execSQL(
                "INSERT INTO highlights (id, book_id, locator_json, text, color, note, progression, created_at) " +
                    "VALUES (1, 1, '{}', 'words', 'GREEN', NULL, 0.5, 7)"
            )
        }

        helper.runMigrationsAndValidate(DATABASE, 7, true).use { database ->
            database.query("SELECT style, color FROM highlights").use { cursor ->
                cursor.moveToFirst()
                assertEquals("HIGHLIGHT", cursor.getString(0))
                assertEquals("GREEN", cursor.getString(1))
            }
        }
    }

    @Test
    fun migrate7To8_keepsBooks_withNoSeriesOrSubjectsYet() {
        helper.createDatabase(DATABASE, 7).use { database ->
            database.execSQL(
                "INSERT INTO books (id, uri, title, author, file_size, added_at, progression, locator_json, " +
                    "is_finished, is_missing, folder_id, is_removed, removed_with_folder, is_favorite, rating) " +
                    "VALUES (1, 'content://books/1', 'Middlemarch', 'George Eliot', 1024, 5, 0.5, '{}', 0, 0, NULL, " +
                    "0, 0, 1, 4)"
            )
        }

        helper.runMigrationsAndValidate(DATABASE, 8, true).use { database ->
            database.query("SELECT title, author, rating, series, series_index, subjects FROM books").use { cursor ->
                cursor.moveToFirst()
                assertEquals("Middlemarch", cursor.getString(0))
                assertEquals("George Eliot", cursor.getString(1))
                assertEquals(4, cursor.getInt(2))
                assertTrue(cursor.isNull(3))
                assertTrue(cursor.isNull(4))
                assertTrue(cursor.isNull(5))
            }
        }
    }

    @Test
    fun migrate8To9_keepsBooks_withNoNewDetailsAndNoEdits() {
        helper.createDatabase(DATABASE, 8).use { database ->
            database.execSQL(
                "INSERT INTO books (id, uri, title, author, file_size, added_at, progression, locator_json, " +
                    "is_finished, is_missing, folder_id, is_removed, removed_with_folder, is_favorite, rating, " +
                    "series, series_index, subjects) " +
                    "VALUES (1, 'content://books/1', 'Middlemarch', 'George Eliot', 1024, 5, 0.5, '{}', 0, 0, NULL, " +
                    "0, 0, 1, 4, 'The Saga', 2.0, '[\"Gothic\"]')"
            )
        }

        helper.runMigrationsAndValidate(DATABASE, 9, true).use { database ->
            database.query(
                "SELECT title, series, subjects, subtitle, isbn, published_at, translator, editor, illustrator FROM books"
            ).use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                assertEquals("Middlemarch", cursor.getString(0))
                assertEquals("The Saga", cursor.getString(1))
                assertEquals("[\"Gothic\"]", cursor.getString(2))
                for (column in 3..8) assertTrue(cursor.isNull(column))
            }
            database.query("SELECT COUNT(*) FROM book_edits").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
            // Edits go with their book.
            database.execSQL("INSERT INTO book_edits (book_id, title) VALUES (1, 'Changed')")
            database.execSQL("PRAGMA foreign_keys = ON")
            database.execSQL("DELETE FROM books WHERE id = 1")
            database.query("SELECT COUNT(*) FROM book_edits").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    private companion object {
        const val DATABASE = "migration-test"
    }
}
