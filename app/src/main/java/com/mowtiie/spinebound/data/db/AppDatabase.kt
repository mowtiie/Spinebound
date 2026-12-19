package com.mowtiie.spinebound.data.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.db.dao.BookEditsDao
import com.mowtiie.spinebound.data.db.dao.BookmarkDao
import com.mowtiie.spinebound.data.db.dao.HighlightDao
import com.mowtiie.spinebound.data.db.dao.WatchedFolderDao
import com.mowtiie.spinebound.data.db.entity.BookEditsEntity
import com.mowtiie.spinebound.data.db.entity.BookEntity
import com.mowtiie.spinebound.data.db.entity.BookmarkEntity
import com.mowtiie.spinebound.data.db.entity.HighlightEntity
import com.mowtiie.spinebound.data.db.entity.WatchedFolderEntity

@Database(
    entities = [
        BookEntity::class,
        BookEditsEntity::class,
        BookmarkEntity::class,
        HighlightEntity::class,
        WatchedFolderEntity::class
    ],
    version = 9,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
        AutoMigration(from = 5, to = 6),
        AutoMigration(from = 6, to = 7),
        AutoMigration(from = 7, to = 8),
        AutoMigration(from = 8, to = 9)
    ]
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao

    abstract fun bookEditsDao(): BookEditsDao

    abstract fun bookmarkDao(): BookmarkDao

    abstract fun highlightDao(): HighlightDao

    abstract fun watchedFolderDao(): WatchedFolderDao
}
