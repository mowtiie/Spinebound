package com.mowtiie.spinebound.data.preferences

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.cash.turbine.test
import com.mowtiie.spinebound.domain.model.AppLockDelay
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.CENTER_TAP_ZONE
import com.mowtiie.spinebound.domain.model.ContrastLevel
import com.mowtiie.spinebound.domain.model.GroupField
import com.mowtiie.spinebound.domain.model.GroupLevel
import com.mowtiie.spinebound.domain.model.HistorySort
import com.mowtiie.spinebound.domain.model.LibraryLayout
import com.mowtiie.spinebound.domain.model.MissingBooksBehavior
import com.mowtiie.spinebound.domain.model.ProgressStyle
import com.mowtiie.spinebound.domain.model.ReaderAction
import com.mowtiie.spinebound.domain.model.SortDirection
import com.mowtiie.spinebound.domain.model.TapZonePreset
import com.mowtiie.spinebound.domain.model.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class AppPreferencesRepositoryTest : PreferencesTest() {
    @Test
    fun `starts with the defaults`() = runTest {
        val repository = DefaultAppPreferencesRepository(createDataStore())

        assertEquals(AppSettings(), repository.settings.first())
    }

    @Test
    fun `every setter is reflected in the flow`() = runTest {
        val repository = DefaultAppPreferencesRepository(createDataStore())

        repository.setThemeMode(ThemeMode.DARK)
        repository.setDynamicColor(true)
        repository.setContrastLevel(ContrastLevel.HIGH)
        repository.setLibrarySort(BookSort.AUTHOR)
        repository.setLibraryLayout(LibraryLayout.LIST)
        repository.setContinueReadingCarousel(true)
        repository.setProgressStyle(ProgressStyle.BOTH)
        repository.setProgressOnlyReading(true)
        repository.setAppLock(true)
        repository.setAppLockDelay(AppLockDelay.FIVE_MINUTES)
        repository.setBlockScreenshots(true)
        repository.setKeepScreenOn(false)
        repository.setVolumeAction(down = true, ReaderAction.NEXT_PAGE)
        repository.setTapZones(TapZonePreset.OFF.zones)
        repository.setMissingBooksBehavior(MissingBooksBehavior.REMOVE)

        assertEquals(
            AppSettings(
                themeMode = ThemeMode.DARK,
                dynamicColor = true,
                contrastLevel = ContrastLevel.HIGH,
                librarySort = BookSort.AUTHOR,
                libraryLayout = LibraryLayout.LIST,
                continueReadingCarousel = true,
                progressStyle = ProgressStyle.BOTH,
                progressOnlyReading = true,
                appLock = true,
                appLockDelay = AppLockDelay.FIVE_MINUTES,
                blockScreenshots = true,
                keepScreenOn = false,
                volumeDownAction = ReaderAction.NEXT_PAGE,
                tapZones = TapZonePreset.OFF.zones,
                missingBooksBehavior = MissingBooksBehavior.REMOVE
            ),
            repository.settings.first()
        )
    }

    @Test
    fun `emits when a value changes`() = runTest {
        val repository = DefaultAppPreferencesRepository(createDataStore())

        repository.settings.test {
            assertEquals(ThemeMode.SYSTEM, awaitItem().themeMode)
            repository.setThemeMode(ThemeMode.LIGHT)
            assertEquals(ThemeMode.LIGHT, awaitItem().themeMode)
        }
    }

    @Test
    fun `the switches from before 1_3 become zones and key actions`() = runTest {
        val dataStore = createDataStore()
        dataStore.edit {
            it[booleanPreferencesKey(DefaultAppPreferencesRepository.KEY_TAP_ZONES_ENABLED)] = false
            it[booleanPreferencesKey(DefaultAppPreferencesRepository.KEY_VOLUME_KEYS_TURN_PAGES)] = true
        }

        val settings = DefaultAppPreferencesRepository(dataStore).settings.first()

        assertEquals(TapZonePreset.OFF.zones, settings.tapZones)
        assertEquals(ReaderAction.PREVIOUS_PAGE, settings.volumeUpAction)
        assertEquals(ReaderAction.NEXT_PAGE, settings.volumeDownAction)
    }

    @Test
    fun `one zone changes at a time, and the middle never does`() = runTest {
        val repository = DefaultAppPreferencesRepository(createDataStore())

        repository.setTapZone(0, ReaderAction.BOOKMARK)
        repository.setTapZone(CENTER_TAP_ZONE, ReaderAction.NOTHING)

        val zones = repository.settings.first().tapZones
        assertEquals(ReaderAction.BOOKMARK, zones[0])
        assertEquals(ReaderAction.CONTROLS, zones[CENTER_TAP_ZONE])
    }

    @Test
    fun `an unknown stored name falls back to the default`() = runTest {
        val dataStore = createDataStore()
        dataStore.edit { it[stringPreferencesKey(DefaultAppPreferencesRepository.KEY_THEME_MODE)] = "SEPIA" }

        assertEquals(ThemeMode.SYSTEM, DefaultAppPreferencesRepository(dataStore).settings.first().themeMode)
    }

    @Test
    fun `the grouping is stored with its value, and cleared`() = runTest {
        val repository = DefaultAppPreferencesRepository(createDataStore())

        repository.setLibraryGroup(GroupLevel(GroupField.AUTHOR, "Jane Austen"))
        assertEquals(GroupLevel(GroupField.AUTHOR, "Jane Austen"), repository.settings.first().libraryGroup)

        repository.setLibraryGroup(GroupLevel(GroupField.SERIES))
        assertEquals(GroupLevel(GroupField.SERIES), repository.settings.first().libraryGroup)

        repository.setLibraryGroup(null)
        assertEquals(null, repository.settings.first().libraryGroup)
    }

    @Test
    fun `a value without a known field is not read`() = runTest {
        val dataStore = createDataStore()
        dataStore.edit { it[stringPreferencesKey(DefaultAppPreferencesRepository.KEY_LIBRARY_GROUP_VALUE)] = "Austen" }
        assertEquals(null, DefaultAppPreferencesRepository(dataStore).settings.first().libraryGroup)

        dataStore.edit { it[stringPreferencesKey(DefaultAppPreferencesRepository.KEY_LIBRARY_GROUP_FIELD)] = "SHELF" }
        assertEquals(null, DefaultAppPreferencesRepository(dataStore).settings.first().libraryGroup)
    }

    @Test
    fun `a sort direction is kept, and another field goes back to its usual one`() = runTest {
        val repository = DefaultAppPreferencesRepository(createDataStore())
        assertEquals(SortDirection.DESCENDING, repository.settings.first().librarySortDirection)

        repository.setLibrarySort(BookSort.TITLE)
        assertEquals(SortDirection.ASCENDING, repository.settings.first().librarySortDirection)

        repository.setLibrarySortDirection(SortDirection.DESCENDING)
        assertEquals(SortDirection.DESCENDING, repository.settings.first().librarySortDirection)

        // The same field again changes nothing.
        repository.setLibrarySort(BookSort.TITLE)
        assertEquals(SortDirection.DESCENDING, repository.settings.first().librarySortDirection)

        repository.setLibrarySort(BookSort.RATING)
        assertEquals(SortDirection.DESCENDING, repository.settings.first().librarySortDirection)
        repository.setLibrarySort(BookSort.AUTHOR)
        assertEquals(SortDirection.ASCENDING, repository.settings.first().librarySortDirection)
    }

    @Test
    fun `an install from before directions sorts each field the usual way`() = runTest {
        val dataStore = createDataStore()
        dataStore.edit { it[stringPreferencesKey(DefaultAppPreferencesRepository.KEY_LIBRARY_SORT)] = "TITLE" }

        val settings = DefaultAppPreferencesRepository(dataStore).settings.first()

        assertEquals(BookSort.TITLE, settings.librarySort)
        assertEquals(SortDirection.ASCENDING, settings.librarySortDirection)
    }

    @Test
    fun `the history sort and its direction are kept, and another field goes back to its usual one`() = runTest {
        val repository = DefaultAppPreferencesRepository(createDataStore())
        assertEquals(HistorySort.LAST_READ, repository.settings.first().historySort)
        assertEquals(SortDirection.DESCENDING, repository.settings.first().historySortDirection)

        repository.setHistorySort(HistorySort.TITLE)
        assertEquals(SortDirection.ASCENDING, repository.settings.first().historySortDirection)

        repository.setHistorySortDirection(SortDirection.DESCENDING)
        repository.setHistorySort(HistorySort.TITLE)
        assertEquals(SortDirection.DESCENDING, repository.settings.first().historySortDirection)

        repository.setHistorySort(HistorySort.PROGRESS)
        assertEquals(SortDirection.DESCENDING, repository.settings.first().historySortDirection)
        // The library's own sort is separate.
        assertEquals(BookSort.RECENTLY_READ, repository.settings.first().librarySort)
    }
}
