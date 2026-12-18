package com.mowtiie.spinebound.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.ContrastLevel
import com.mowtiie.spinebound.domain.model.GroupField
import com.mowtiie.spinebound.domain.model.GroupLevel
import com.mowtiie.spinebound.domain.model.LibraryLayout
import com.mowtiie.spinebound.domain.model.MAX_GROUP_LEVELS
import com.mowtiie.spinebound.domain.model.MissingBooksBehavior
import com.mowtiie.spinebound.domain.model.ThemeMode
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

interface AppPreferencesRepository {
    val settings: Flow<AppSettings>

    suspend fun setThemeMode(themeMode: ThemeMode)

    suspend fun setDynamicColor(enabled: Boolean)

    suspend fun setContrastLevel(contrastLevel: ContrastLevel)

    suspend fun setLibrarySort(sort: BookSort)

    suspend fun setLibraryLayout(layout: LibraryLayout)

    suspend fun setLibraryFilters(filters: Set<BookStatus>)

    // In one edit, so two quick taps both count.
    suspend fun toggleLibraryFilter(status: BookStatus)

    suspend fun setLibraryFavoritesOnly(favoritesOnly: Boolean)

    // At most two levels; a second one for the same field is dropped.
    suspend fun setLibraryGroups(levels: List<GroupLevel>)

    suspend fun setKeepScreenOn(enabled: Boolean)

    suspend fun setVolumeKeysTurnPages(enabled: Boolean)

    suspend fun setTapZonesEnabled(enabled: Boolean)

    suspend fun setMissingBooksBehavior(behavior: MissingBooksBehavior)
}

class DefaultAppPreferencesRepository @Inject constructor(private val dataStore: DataStore<Preferences>) :
    AppPreferencesRepository {
    override val settings: Flow<AppSettings> = dataStore.safeData()
        .map { it.toAppSettings() }
        .distinctUntilChanged()

    override suspend fun setThemeMode(themeMode: ThemeMode) = set(THEME_MODE, themeMode.name)

    override suspend fun setDynamicColor(enabled: Boolean) = set(DYNAMIC_COLOR, enabled)

    override suspend fun setContrastLevel(contrastLevel: ContrastLevel) = set(CONTRAST_LEVEL, contrastLevel.name)

    override suspend fun setLibrarySort(sort: BookSort) = set(LIBRARY_SORT, sort.name)

    override suspend fun setLibraryLayout(layout: LibraryLayout) = set(LIBRARY_LAYOUT, layout.name)

    override suspend fun setLibraryFilters(filters: Set<BookStatus>) = set(
        LIBRARY_FILTERS,
        filters.map {
            it.name
        }.toSet()
    )

    override suspend fun toggleLibraryFilter(status: BookStatus) {
        dataStore.edit {
            val current = it[LIBRARY_FILTERS].orEmpty()
            it[LIBRARY_FILTERS] = if (status.name in current) current - status.name else current + status.name
        }
    }

    override suspend fun setLibraryFavoritesOnly(favoritesOnly: Boolean) = set(LIBRARY_FAVORITES_ONLY, favoritesOnly)

    override suspend fun setLibraryGroups(levels: List<GroupLevel>) {
        val kept = levels.distinctBy { it.field }.take(MAX_GROUP_LEVELS)
        dataStore.edit {
            it.remove(GROUP_1_FIELD)
            it.remove(GROUP_1_VALUE)
            it.remove(GROUP_2_FIELD)
            it.remove(GROUP_2_VALUE)
            kept.getOrNull(0)?.let { level ->
                it[GROUP_1_FIELD] = level.field.name
                level.value?.let { value -> it[GROUP_1_VALUE] = value }
            }
            kept.getOrNull(1)?.let { level ->
                it[GROUP_2_FIELD] = level.field.name
                level.value?.let { value -> it[GROUP_2_VALUE] = value }
            }
        }
    }

    override suspend fun setKeepScreenOn(enabled: Boolean) = set(KEEP_SCREEN_ON, enabled)

    override suspend fun setVolumeKeysTurnPages(enabled: Boolean) = set(VOLUME_KEYS_TURN_PAGES, enabled)

    override suspend fun setTapZonesEnabled(enabled: Boolean) = set(TAP_ZONES_ENABLED, enabled)

    override suspend fun setMissingBooksBehavior(behavior: MissingBooksBehavior) =
        set(MISSING_BOOKS_BEHAVIOR, behavior.name)

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        dataStore.edit { it[key] = value }
    }

    private fun Preferences.toAppSettings(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            themeMode = enum(THEME_MODE, defaults.themeMode),
            dynamicColor = this[DYNAMIC_COLOR] ?: defaults.dynamicColor,
            contrastLevel = enum(CONTRAST_LEVEL, defaults.contrastLevel),
            librarySort = enum(LIBRARY_SORT, defaults.librarySort),
            libraryLayout = enum(LIBRARY_LAYOUT, defaults.libraryLayout),
            // A name this version does not know is dropped, not a reason to fail.
            libraryFilters = this[LIBRARY_FILTERS].orEmpty()
                .mapNotNull { name -> BookStatus.entries.firstOrNull { it.name == name } }
                .toSet(),
            libraryFavoritesOnly = this[LIBRARY_FAVORITES_ONLY] ?: defaults.libraryFavoritesOnly,
            libraryGroups = groupLevels(),
            keepScreenOn = this[KEEP_SCREEN_ON] ?: defaults.keepScreenOn,
            volumeKeysTurnPages = this[VOLUME_KEYS_TURN_PAGES] ?: defaults.volumeKeysTurnPages,
            tapZonesEnabled = this[TAP_ZONES_ENABLED] ?: defaults.tapZonesEnabled,
            missingBooksBehavior = enum(MISSING_BOOKS_BEHAVIOR, defaults.missingBooksBehavior)
        )
    }

    // A second level only counts with a first, and never for the same field.
    private fun Preferences.groupLevels(): List<GroupLevel> {
        val first = groupField(GROUP_1_FIELD) ?: return emptyList()
        val second = groupField(GROUP_2_FIELD)?.takeIf { it != first }
        return listOfNotNull(
            GroupLevel(first, this[GROUP_1_VALUE]),
            second?.let { GroupLevel(it, this[GROUP_2_VALUE]) }
        )
    }

    private fun Preferences.groupField(key: Preferences.Key<String>): GroupField? =
        GroupField.entries.firstOrNull { it.name == this[key] }

    companion object {
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_DYNAMIC_COLOR = "dynamic_color"
        const val KEY_CONTRAST_LEVEL = "contrast_level"
        const val KEY_LIBRARY_SORT = "library_sort"
        const val KEY_LIBRARY_LAYOUT = "library_layout"
        const val KEY_LIBRARY_FILTERS = "library_filters"
        const val KEY_LIBRARY_FAVORITES_ONLY = "library_favorites_only"
        const val KEY_LIBRARY_GROUP_1_FIELD = "library_group_1_field"
        const val KEY_LIBRARY_GROUP_1_VALUE = "library_group_1_value"
        const val KEY_LIBRARY_GROUP_2_FIELD = "library_group_2_field"
        const val KEY_LIBRARY_GROUP_2_VALUE = "library_group_2_value"
        const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        const val KEY_VOLUME_KEYS_TURN_PAGES = "volume_keys_turn_pages"
        const val KEY_TAP_ZONES_ENABLED = "tap_zones_enabled"
        const val KEY_MISSING_BOOKS_BEHAVIOR = "missing_books_behavior"

        private val THEME_MODE = stringPreferencesKey(KEY_THEME_MODE)
        private val DYNAMIC_COLOR = booleanPreferencesKey(KEY_DYNAMIC_COLOR)
        private val CONTRAST_LEVEL = stringPreferencesKey(KEY_CONTRAST_LEVEL)
        private val LIBRARY_SORT = stringPreferencesKey(KEY_LIBRARY_SORT)
        private val LIBRARY_LAYOUT = stringPreferencesKey(KEY_LIBRARY_LAYOUT)
        private val LIBRARY_FILTERS = stringSetPreferencesKey(KEY_LIBRARY_FILTERS)
        private val LIBRARY_FAVORITES_ONLY = booleanPreferencesKey(KEY_LIBRARY_FAVORITES_ONLY)
        private val GROUP_1_FIELD = stringPreferencesKey(KEY_LIBRARY_GROUP_1_FIELD)
        private val GROUP_1_VALUE = stringPreferencesKey(KEY_LIBRARY_GROUP_1_VALUE)
        private val GROUP_2_FIELD = stringPreferencesKey(KEY_LIBRARY_GROUP_2_FIELD)
        private val GROUP_2_VALUE = stringPreferencesKey(KEY_LIBRARY_GROUP_2_VALUE)
        private val KEEP_SCREEN_ON = booleanPreferencesKey(KEY_KEEP_SCREEN_ON)
        private val VOLUME_KEYS_TURN_PAGES = booleanPreferencesKey(KEY_VOLUME_KEYS_TURN_PAGES)
        private val TAP_ZONES_ENABLED = booleanPreferencesKey(KEY_TAP_ZONES_ENABLED)
        private val MISSING_BOOKS_BEHAVIOR = stringPreferencesKey(KEY_MISSING_BOOKS_BEHAVIOR)
    }
}
