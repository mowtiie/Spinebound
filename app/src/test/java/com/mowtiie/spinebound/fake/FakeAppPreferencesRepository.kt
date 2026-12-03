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

/** Read side only; no ViewModel writes preferences yet. */
class FakeAppPreferencesRepository : AppPreferencesRepository {
    private val flow = MutableSharedFlow<AppSettings>(replay = 1)

    override val settings: Flow<AppSettings> = flow

    suspend fun emit(value: AppSettings) = flow.emit(value)

    override suspend fun setThemeMode(themeMode: ThemeMode) = error("Not used")

    override suspend fun setDynamicColor(enabled: Boolean) = error("Not used")

    override suspend fun setContrastLevel(contrastLevel: ContrastLevel) = error("Not used")

    override suspend fun setLibrarySort(sort: BookSort) = error("Not used")

    override suspend fun setLibraryLayout(layout: LibraryLayout) = error("Not used")

    override suspend fun setKeepScreenOn(enabled: Boolean) = error("Not used")

    override suspend fun setVolumeKeysTurnPages(enabled: Boolean) = error("Not used")

    override suspend fun setTapZonesEnabled(enabled: Boolean) = error("Not used")

    override suspend fun setMissingBooksBehavior(behavior: MissingBooksBehavior) = error("Not used")
}
