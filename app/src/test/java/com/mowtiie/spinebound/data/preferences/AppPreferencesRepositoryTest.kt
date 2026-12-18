package com.mowtiie.spinebound.data.preferences

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.cash.turbine.test
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.ContrastLevel
import com.mowtiie.spinebound.domain.model.GroupField
import com.mowtiie.spinebound.domain.model.GroupLevel
import com.mowtiie.spinebound.domain.model.LibraryLayout
import com.mowtiie.spinebound.domain.model.MissingBooksBehavior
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
        repository.setKeepScreenOn(false)
        repository.setVolumeKeysTurnPages(true)
        repository.setTapZonesEnabled(false)
        repository.setMissingBooksBehavior(MissingBooksBehavior.REMOVE)

        assertEquals(
            AppSettings(
                themeMode = ThemeMode.DARK,
                dynamicColor = true,
                contrastLevel = ContrastLevel.HIGH,
                librarySort = BookSort.AUTHOR,
                libraryLayout = LibraryLayout.LIST,
                keepScreenOn = false,
                volumeKeysTurnPages = true,
                tapZonesEnabled = false,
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
    fun `an unknown stored name falls back to the default`() = runTest {
        val dataStore = createDataStore()
        dataStore.edit { it[stringPreferencesKey(DefaultAppPreferencesRepository.KEY_THEME_MODE)] = "SEPIA" }

        assertEquals(ThemeMode.SYSTEM, DefaultAppPreferencesRepository(dataStore).settings.first().themeMode)
    }

    @Test
    fun `the grouping is stored with its values, at most two levels and no field twice`() = runTest {
        val repository = DefaultAppPreferencesRepository(createDataStore())

        repository.setLibraryGroups(
            listOf(
                GroupLevel(GroupField.AUTHOR, "Jane Austen"),
                GroupLevel(GroupField.AUTHOR),
                GroupLevel(GroupField.SERIES),
                GroupLevel(GroupField.TAGS)
            )
        )
        assertEquals(
            listOf(GroupLevel(GroupField.AUTHOR, "Jane Austen"), GroupLevel(GroupField.SERIES)),
            repository.settings.first().libraryGroups
        )

        repository.setLibraryGroups(emptyList())
        assertEquals(emptyList<GroupLevel>(), repository.settings.first().libraryGroups)
    }

    @Test
    fun `a second level without a first, or for the same field, is not read`() = runTest {
        val dataStore = createDataStore()
        dataStore.edit { it[stringPreferencesKey(DefaultAppPreferencesRepository.KEY_LIBRARY_GROUP_2_FIELD)] = "TAGS" }
        assertEquals(emptyList<GroupLevel>(), DefaultAppPreferencesRepository(dataStore).settings.first().libraryGroups)

        dataStore.edit {
            it[stringPreferencesKey(DefaultAppPreferencesRepository.KEY_LIBRARY_GROUP_1_FIELD)] = "TAGS"
            it[stringPreferencesKey(DefaultAppPreferencesRepository.KEY_LIBRARY_GROUP_2_FIELD)] = "TAGS"
        }
        assertEquals(
            listOf(GroupLevel(GroupField.TAGS)),
            DefaultAppPreferencesRepository(dataStore).settings.first().libraryGroups
        )
    }
}
