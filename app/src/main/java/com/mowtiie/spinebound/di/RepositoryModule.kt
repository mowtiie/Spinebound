package com.mowtiie.spinebound.di

import com.mowtiie.spinebound.data.preferences.AppPreferencesRepository
import com.mowtiie.spinebound.data.preferences.DefaultAppPreferencesRepository
import com.mowtiie.spinebound.data.preferences.DefaultReaderPreferencesRepository
import com.mowtiie.spinebound.data.preferences.ReaderPreferencesRepository
import com.mowtiie.spinebound.data.repository.BookRepository
import com.mowtiie.spinebound.data.repository.DefaultBookRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
interface RepositoryModule {
    @Binds
    @Singleton
    fun bindBookRepository(repository: DefaultBookRepository): BookRepository

    @Binds
    @Singleton
    fun bindAppPreferencesRepository(repository: DefaultAppPreferencesRepository): AppPreferencesRepository

    @Binds
    @Singleton
    fun bindReaderPreferencesRepository(repository: DefaultReaderPreferencesRepository): ReaderPreferencesRepository
}
