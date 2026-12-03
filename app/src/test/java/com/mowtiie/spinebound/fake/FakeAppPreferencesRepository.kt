package com.mowtiie.spinebound.fake

import com.mowtiie.spinebound.data.preferences.AppPreferencesRepository
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.ContrastLevel
import com.mowtiie.spinebound.domain.model.LibraryLayout
import com.mowtiie.spinebound.domain.model.MissingBooksBehavior
import com.mowtiie.spinebound.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

// Only what the ViewModels write is implemented.
class FakeAppPreferencesRepository : AppPreferencesRepository {
    private val flow = MutableSharedFlow<AppSettings>(replay = 1)
    private var current = AppSettings()

    override val settings: Flow<AppSettings> = flow

    suspend fun emit(value: AppSettings) {
        current = value
        flow.emit(value)
    }

    override suspend fun setLibrarySort(sort: BookSort) = emit(current.copy(librarySort = sort))

    override suspend fun setLibraryLayout(layout: LibraryLayout) = emit(current.copy(libraryLayout = layout))

    override suspend fun setThemeMode(themeMode: ThemeMode) = error("Not used")

    override suspend fun setDynamicColor(enabled: Boolean) = error("Not used")

    override suspend fun setContrastLevel(contrastLevel: ContrastLevel) = error("Not used")

    override suspend fun setKeepScreenOn(enabled: Boolean) = error("Not used")

    override suspend fun setVolumeKeysTurnPages(enabled: Boolean) = error("Not used")

    override suspend fun setTapZonesEnabled(enabled: Boolean) = error("Not used")

    override suspend fun setMissingBooksBehavior(behavior: MissingBooksBehavior) = error("Not used")
}
