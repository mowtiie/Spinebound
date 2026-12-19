package com.mowtiie.spinebound.di

import android.content.Context
import androidx.room.Room
import com.mowtiie.spinebound.core.DATABASE_NAME
import com.mowtiie.spinebound.data.db.AppDatabase
import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.db.dao.BookEditsDao
import com.mowtiie.spinebound.data.db.dao.BookmarkDao
import com.mowtiie.spinebound.data.db.dao.HighlightDao
import com.mowtiie.spinebound.data.db.dao.WatchedFolderDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, DATABASE_NAME).build()

    @Provides
    fun provideBookDao(database: AppDatabase): BookDao = database.bookDao()

    @Provides
    fun provideBookEditsDao(database: AppDatabase): BookEditsDao = database.bookEditsDao()

    @Provides
    fun provideBookmarkDao(database: AppDatabase): BookmarkDao = database.bookmarkDao()

    @Provides
    fun provideHighlightDao(database: AppDatabase): HighlightDao = database.highlightDao()

    @Provides
    fun provideWatchedFolderDao(database: AppDatabase): WatchedFolderDao = database.watchedFolderDao()
}
