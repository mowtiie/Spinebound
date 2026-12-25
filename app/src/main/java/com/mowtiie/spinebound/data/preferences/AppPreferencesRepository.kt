package com.mowtiie.spinebound.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.mowtiie.spinebound.domain.model.AUTO_SCROLL_SPEEDS
import com.mowtiie.spinebound.domain.model.AppLockDelay
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.CENTER_TAP_ZONE
import com.mowtiie.spinebound.domain.model.ContentsTab
import com.mowtiie.spinebound.domain.model.ContrastLevel
import com.mowtiie.spinebound.domain.model.DEFAULT_STATUS_HOLD
import com.mowtiie.spinebound.domain.model.DEFAULT_TOOLBAR
import com.mowtiie.spinebound.domain.model.GroupField
import com.mowtiie.spinebound.domain.model.GroupLevel
import com.mowtiie.spinebound.domain.model.HistorySort
import com.mowtiie.spinebound.domain.model.LibraryLayout
import com.mowtiie.spinebound.domain.model.MissingBooksBehavior
import com.mowtiie.spinebound.domain.model.ProgressStyle
import com.mowtiie.spinebound.domain.model.READ_ALOUD_PITCHES
import com.mowtiie.spinebound.domain.model.READ_ALOUD_SPEEDS
import com.mowtiie.spinebound.domain.model.ReaderAction
import com.mowtiie.spinebound.domain.model.STATUS_HOLD_COUNT
import com.mowtiie.spinebound.domain.model.SortDirection
import com.mowtiie.spinebound.domain.model.TAP_ZONE_COUNT
import com.mowtiie.spinebound.domain.model.TapZonePreset
import com.mowtiie.spinebound.domain.model.ThemeMode
import com.mowtiie.spinebound.domain.model.ToolbarItem
import com.mowtiie.spinebound.domain.model.statusHoldOf
import com.mowtiie.spinebound.domain.model.tapZonesOf
import com.mowtiie.spinebound.domain.model.toolbarOf
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

interface AppPreferencesRepository {
    val settings: Flow<AppSettings>

    suspend fun setThemeMode(themeMode: ThemeMode)

    suspend fun setDynamicColor(enabled: Boolean)

    suspend fun setContrastLevel(contrastLevel: ContrastLevel)

    // Choosing another field goes back to its usual direction; choosing the one already chosen changes nothing.
    suspend fun setLibrarySort(sort: BookSort)

    suspend fun setLibrarySortDirection(direction: SortDirection)

    // As the library's: another field goes back to its usual direction, and the one already chosen changes nothing.
    suspend fun setHistorySort(sort: HistorySort)

    suspend fun setHistorySortDirection(direction: SortDirection)

    suspend fun setLibraryLayout(layout: LibraryLayout)

    suspend fun setLibraryFilters(filters: Set<BookStatus>)

    // In one edit, so two quick taps both count.
    suspend fun toggleLibraryFilter(status: BookStatus)

    suspend fun setLibraryFavoritesOnly(favoritesOnly: Boolean)

    suspend fun setLibraryGroup(level: GroupLevel?)

    suspend fun setContinueReadingCarousel(enabled: Boolean)

    suspend fun setProgressStyle(style: ProgressStyle)

    suspend fun setProgressOnlyReading(onlyReading: Boolean)

    suspend fun setAppLock(enabled: Boolean)

    suspend fun setAppLockDelay(delay: AppLockDelay)

    suspend fun setBlockScreenshots(enabled: Boolean)

    suspend fun setKeepScreenOn(enabled: Boolean)

    suspend fun setTapZones(zones: List<ReaderAction>)

    // The middle zone is fixed and is not changed.
    suspend fun setTapZone(index: Int, action: ReaderAction)

    suspend fun setSwipeAction(up: Boolean, action: ReaderAction)

    suspend fun setVolumeAction(down: Boolean, action: ReaderAction)

    suspend fun setStatusHoldAction(index: Int, action: ReaderAction)

    suspend fun setAutoScrollSpeed(speed: Int)

    suspend fun setReadAloudSpeed(speed: Float)

    suspend fun setReadAloudPitch(pitch: Float)

    // A null voice goes back to the device's default for that language.
    suspend fun setReadAloudVoice(language: String, voice: String?)

    // Changed in one step, so that quick presses do not undo each other.
    suspend fun updateToolbarItems(change: (List<ToolbarItem>) -> List<ToolbarItem>)

    suspend fun updateReversedContentsTabs(change: (Set<ContentsTab>) -> Set<ContentsTab>)

    suspend fun setRailExpanded(expanded: Boolean)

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

    override suspend fun setLibrarySort(sort: BookSort) {
        dataStore.edit {
            val isChange = it.enum(LIBRARY_SORT, AppSettings().librarySort) != sort
            it[LIBRARY_SORT] = sort.name
            if (isChange) it[LIBRARY_SORT_DIRECTION] = sort.defaultDirection.name
        }
    }

    override suspend fun setLibrarySortDirection(direction: SortDirection) = set(LIBRARY_SORT_DIRECTION, direction.name)

    override suspend fun setHistorySort(sort: HistorySort) {
        dataStore.edit {
            val isChange = it.enum(HISTORY_SORT, AppSettings().historySort) != sort
            it[HISTORY_SORT] = sort.name
            if (isChange) it[HISTORY_SORT_DIRECTION] = sort.defaultDirection.name
        }
    }

    override suspend fun setHistorySortDirection(direction: SortDirection) = set(HISTORY_SORT_DIRECTION, direction.name)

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

    override suspend fun setLibraryGroup(level: GroupLevel?) {
        dataStore.edit {
            it.remove(GROUP_FIELD)
            it.remove(GROUP_VALUE)
            if (level != null) {
                it[GROUP_FIELD] = level.field.name
                level.value?.let { value -> it[GROUP_VALUE] = value }
            }
        }
    }

    override suspend fun setContinueReadingCarousel(enabled: Boolean) = set(CONTINUE_READING_CAROUSEL, enabled)

    override suspend fun setProgressStyle(style: ProgressStyle) = set(PROGRESS_STYLE, style.name)

    override suspend fun setProgressOnlyReading(onlyReading: Boolean) = set(PROGRESS_ONLY_READING, onlyReading)

    override suspend fun setAppLock(enabled: Boolean) = set(APP_LOCK, enabled)

    override suspend fun setAppLockDelay(delay: AppLockDelay) = set(APP_LOCK_DELAY, delay.name)

    override suspend fun setBlockScreenshots(enabled: Boolean) = set(BLOCK_SCREENSHOTS, enabled)

    override suspend fun setKeepScreenOn(enabled: Boolean) = set(KEEP_SCREEN_ON, enabled)

    override suspend fun setTapZones(zones: List<ReaderAction>) = set(TAP_ZONES, zones.stored())

    override suspend fun setTapZone(index: Int, action: ReaderAction) {
        if (index == CENTER_TAP_ZONE || index !in 0 until TAP_ZONE_COUNT) return
        dataStore.edit {
            it[TAP_ZONES] = it.tapZones().toMutableList().also { zones -> zones[index] = action }.stored()
        }
    }

    override suspend fun setSwipeAction(up: Boolean, action: ReaderAction) =
        set(if (up) SWIPE_UP else SWIPE_DOWN, action.name)

    override suspend fun setVolumeAction(down: Boolean, action: ReaderAction) =
        set(if (down) VOLUME_DOWN else VOLUME_UP, action.name)

    override suspend fun setAutoScrollSpeed(speed: Int) = set(AUTO_SCROLL_SPEED, speed.coerceIn(AUTO_SCROLL_SPEEDS))

    override suspend fun setReadAloudSpeed(speed: Float) = set(READ_ALOUD_SPEED, speed.coerceIn(READ_ALOUD_SPEEDS))

    override suspend fun setReadAloudPitch(pitch: Float) = set(READ_ALOUD_PITCH, pitch.coerceIn(READ_ALOUD_PITCHES))

    override suspend fun setReadAloudVoice(language: String, voice: String?) {
        dataStore.edit {
            val voices = it.readAloudVoices()
            val changed = if (voice == null) voices - language else voices + (language to voice)
            it[READ_ALOUD_VOICES] = changed.map { (of, id) -> "$of$VOICE_SEPARATOR$id" }.toSet()
        }
    }

    private fun Preferences.readAloudVoices(): Map<String, String> = this[READ_ALOUD_VOICES].orEmpty()
        .filter { VOICE_SEPARATOR in it }
        .associate { it.substringBefore(VOICE_SEPARATOR) to it.substringAfter(VOICE_SEPARATOR) }

    override suspend fun updateToolbarItems(change: (List<ToolbarItem>) -> List<ToolbarItem>) {
        dataStore.edit {
            val items = toolbarOf(change(it.toolbarItems()).map(ToolbarItem::name)) ?: return@edit
            it[TOOLBAR_ITEMS] = items.joinToString(SEPARATOR) { item -> item.name }
        }
    }

    override suspend fun updateReversedContentsTabs(change: (Set<ContentsTab>) -> Set<ContentsTab>) {
        dataStore.edit {
            it[REVERSED_CONTENTS_TABS] = change(it.reversedContentsTabs()).map(ContentsTab::name).toSet()
        }
    }

    override suspend fun setRailExpanded(expanded: Boolean) = set(RAIL_EXPANDED, expanded)

    override suspend fun setStatusHoldAction(index: Int, action: ReaderAction) {
        if (index !in 0 until STATUS_HOLD_COUNT) return
        dataStore.edit {
            it[STATUS_HOLD] = it.statusHold().toMutableList().also { held -> held[index] = action }.stored()
        }
    }

    override suspend fun setMissingBooksBehavior(behavior: MissingBooksBehavior) =
        set(MISSING_BOOKS_BEHAVIOR, behavior.name)

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        dataStore.edit { it[key] = value }
    }

    private fun Preferences.toAppSettings(): AppSettings {
        val defaults = AppSettings()
        val librarySort = enum(LIBRARY_SORT, defaults.librarySort)
        val historySort = enum(HISTORY_SORT, defaults.historySort)
        return AppSettings(
            themeMode = enum(THEME_MODE, defaults.themeMode),
            dynamicColor = this[DYNAMIC_COLOR] ?: defaults.dynamicColor,
            contrastLevel = enum(CONTRAST_LEVEL, defaults.contrastLevel),
            librarySort = librarySort,
            // Without one chosen, the field's usual direction, which is how an install from before it had none sorts.
            librarySortDirection = enum(LIBRARY_SORT_DIRECTION, librarySort.defaultDirection),
            historySort = historySort,
            historySortDirection = enum(HISTORY_SORT_DIRECTION, historySort.defaultDirection),
            libraryLayout = enum(LIBRARY_LAYOUT, defaults.libraryLayout),
            // A name this version does not know is dropped, not a reason to fail.
            libraryFilters = this[LIBRARY_FILTERS].orEmpty()
                .mapNotNull { name -> BookStatus.entries.firstOrNull { it.name == name } }
                .toSet(),
            libraryFavoritesOnly = this[LIBRARY_FAVORITES_ONLY] ?: defaults.libraryFavoritesOnly,
            libraryGroup = groupLevel(),
            continueReadingCarousel = this[CONTINUE_READING_CAROUSEL] ?: defaults.continueReadingCarousel,
            progressStyle = enum(PROGRESS_STYLE, defaults.progressStyle),
            progressOnlyReading = this[PROGRESS_ONLY_READING] ?: defaults.progressOnlyReading,
            appLock = this[APP_LOCK] ?: defaults.appLock,
            appLockDelay = enum(APP_LOCK_DELAY, defaults.appLockDelay),
            blockScreenshots = this[BLOCK_SCREENSHOTS] ?: defaults.blockScreenshots,
            keepScreenOn = this[KEEP_SCREEN_ON] ?: defaults.keepScreenOn,
            tapZones = tapZones(),
            swipeUpAction = enum(SWIPE_UP, defaults.swipeUpAction),
            swipeDownAction = enum(SWIPE_DOWN, defaults.swipeDownAction),
            // Before 1.3 there was one switch for both keys.
            volumeUpAction = enum(VOLUME_UP, legacyVolumeAction(ReaderAction.PREVIOUS_PAGE)),
            volumeDownAction = enum(VOLUME_DOWN, legacyVolumeAction(ReaderAction.NEXT_PAGE)),
            statusHoldActions = statusHold(),
            toolbarItems = toolbarItems(),
            reversedContentsTabs = reversedContentsTabs(),
            isRailExpanded = this[RAIL_EXPANDED] ?: false,
            autoScrollSpeed = this[AUTO_SCROLL_SPEED]?.coerceIn(AUTO_SCROLL_SPEEDS) ?: defaults.autoScrollSpeed,
            readAloudSpeed = this[READ_ALOUD_SPEED]?.coerceIn(READ_ALOUD_SPEEDS) ?: defaults.readAloudSpeed,
            readAloudPitch = this[READ_ALOUD_PITCH]?.coerceIn(READ_ALOUD_PITCHES) ?: defaults.readAloudPitch,
            readAloudVoices = readAloudVoices(),
            missingBooksBehavior = enum(MISSING_BOOKS_BEHAVIOR, defaults.missingBooksBehavior)
        )
    }

    // Before 1.3 the zones could only be switched off.
    private fun Preferences.tapZones(): List<ReaderAction> = this[TAP_ZONES]?.let { tapZonesOf(it.split(SEPARATOR)) }
        ?: if (this[TAP_ZONES_ENABLED] == false) TapZonePreset.OFF.zones else TapZonePreset.THIRDS.zones

    private fun Preferences.toolbarItems(): List<ToolbarItem> =
        this[TOOLBAR_ITEMS]?.let { toolbarOf(it.split(SEPARATOR)) } ?: DEFAULT_TOOLBAR

    private fun Preferences.reversedContentsTabs(): Set<ContentsTab> = this[REVERSED_CONTENTS_TABS].orEmpty()
        .mapNotNull { name -> ContentsTab.entries.firstOrNull { it.name == name } }
        .toSet()

    private fun Preferences.statusHold(): List<ReaderAction> =
        this[STATUS_HOLD]?.let { statusHoldOf(it.split(SEPARATOR)) } ?: DEFAULT_STATUS_HOLD

    private fun Preferences.legacyVolumeAction(whenOn: ReaderAction): ReaderAction =
        if (this[VOLUME_KEYS_TURN_PAGES] == true) whenOn else ReaderAction.NOTHING

    private fun List<ReaderAction>.stored() = joinToString(SEPARATOR) { it.name }

    // A value alone, without a field, is nothing.
    private fun Preferences.groupLevel(): GroupLevel? {
        val field = GroupField.entries.firstOrNull { it.name == this[GROUP_FIELD] } ?: return null
        return GroupLevel(field, this[GROUP_VALUE])
    }

    companion object {
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_DYNAMIC_COLOR = "dynamic_color"
        const val KEY_CONTRAST_LEVEL = "contrast_level"
        const val KEY_LIBRARY_SORT = "library_sort"
        const val KEY_LIBRARY_SORT_DIRECTION = "library_sort_direction"
        const val KEY_HISTORY_SORT = "history_sort"
        const val KEY_HISTORY_SORT_DIRECTION = "history_sort_direction"
        const val KEY_LIBRARY_LAYOUT = "library_layout"
        const val KEY_LIBRARY_FILTERS = "library_filters"
        const val KEY_LIBRARY_FAVORITES_ONLY = "library_favorites_only"
        const val KEY_LIBRARY_GROUP_FIELD = "library_group_field"
        const val KEY_LIBRARY_GROUP_VALUE = "library_group_value"
        const val KEY_CONTINUE_READING_CAROUSEL = "continue_reading_carousel"
        const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        const val KEY_PROGRESS_STYLE = "library_progress_style"
        const val KEY_PROGRESS_ONLY_READING = "library_progress_only_reading"
        const val KEY_APP_LOCK = "app_lock"
        const val KEY_APP_LOCK_DELAY = "app_lock_delay"
        const val KEY_BLOCK_SCREENSHOTS = "block_screenshots"
        const val KEY_VOLUME_KEYS_TURN_PAGES = "volume_keys_turn_pages"
        const val KEY_TAP_ZONES_ENABLED = "tap_zones_enabled"
        const val KEY_MISSING_BOOKS_BEHAVIOR = "missing_books_behavior"
        const val KEY_TAP_ZONES = "tap_zones"
        const val KEY_SWIPE_UP = "swipe_up"
        const val KEY_SWIPE_DOWN = "swipe_down"
        const val KEY_VOLUME_UP = "volume_up"
        const val KEY_VOLUME_DOWN = "volume_down"
        const val KEY_STATUS_HOLD = "status_hold"
        const val KEY_AUTO_SCROLL_SPEED = "auto_scroll_speed"
        const val KEY_READ_ALOUD_SPEED = "read_aloud_speed"
        const val KEY_READ_ALOUD_PITCH = "read_aloud_pitch"
        const val KEY_READ_ALOUD_VOICES = "read_aloud_voices"
        private val READ_ALOUD_SPEED = floatPreferencesKey(KEY_READ_ALOUD_SPEED)
        private val READ_ALOUD_PITCH = floatPreferencesKey(KEY_READ_ALOUD_PITCH)
        private val READ_ALOUD_VOICES = stringSetPreferencesKey(KEY_READ_ALOUD_VOICES)
        private const val VOICE_SEPARATOR = "="
        const val KEY_TOOLBAR_ITEMS = "toolbar_items"
        const val KEY_REVERSED_CONTENTS_TABS = "reversed_contents_tabs"
        const val KEY_RAIL_EXPANDED = "rail_expanded"
        private val RAIL_EXPANDED = booleanPreferencesKey(KEY_RAIL_EXPANDED)
        private val REVERSED_CONTENTS_TABS = stringSetPreferencesKey(KEY_REVERSED_CONTENTS_TABS)
        private val TOOLBAR_ITEMS = stringPreferencesKey(KEY_TOOLBAR_ITEMS)
        private val AUTO_SCROLL_SPEED = intPreferencesKey(KEY_AUTO_SCROLL_SPEED)
        private const val SEPARATOR = ","

        private val TAP_ZONES = stringPreferencesKey(KEY_TAP_ZONES)
        private val SWIPE_UP = stringPreferencesKey(KEY_SWIPE_UP)
        private val SWIPE_DOWN = stringPreferencesKey(KEY_SWIPE_DOWN)
        private val VOLUME_UP = stringPreferencesKey(KEY_VOLUME_UP)
        private val VOLUME_DOWN = stringPreferencesKey(KEY_VOLUME_DOWN)
        private val STATUS_HOLD = stringPreferencesKey(KEY_STATUS_HOLD)

        private val THEME_MODE = stringPreferencesKey(KEY_THEME_MODE)
        private val DYNAMIC_COLOR = booleanPreferencesKey(KEY_DYNAMIC_COLOR)
        private val CONTRAST_LEVEL = stringPreferencesKey(KEY_CONTRAST_LEVEL)
        private val LIBRARY_SORT = stringPreferencesKey(KEY_LIBRARY_SORT)
        private val LIBRARY_SORT_DIRECTION = stringPreferencesKey(KEY_LIBRARY_SORT_DIRECTION)
        private val HISTORY_SORT = stringPreferencesKey(KEY_HISTORY_SORT)
        private val HISTORY_SORT_DIRECTION = stringPreferencesKey(KEY_HISTORY_SORT_DIRECTION)
        private val LIBRARY_LAYOUT = stringPreferencesKey(KEY_LIBRARY_LAYOUT)
        private val LIBRARY_FILTERS = stringSetPreferencesKey(KEY_LIBRARY_FILTERS)
        private val LIBRARY_FAVORITES_ONLY = booleanPreferencesKey(KEY_LIBRARY_FAVORITES_ONLY)
        private val GROUP_FIELD = stringPreferencesKey(KEY_LIBRARY_GROUP_FIELD)
        private val GROUP_VALUE = stringPreferencesKey(KEY_LIBRARY_GROUP_VALUE)
        private val CONTINUE_READING_CAROUSEL = booleanPreferencesKey(KEY_CONTINUE_READING_CAROUSEL)
        private val KEEP_SCREEN_ON = booleanPreferencesKey(KEY_KEEP_SCREEN_ON)
        private val PROGRESS_STYLE = stringPreferencesKey(KEY_PROGRESS_STYLE)
        private val PROGRESS_ONLY_READING = booleanPreferencesKey(KEY_PROGRESS_ONLY_READING)
        private val APP_LOCK = booleanPreferencesKey(KEY_APP_LOCK)
        private val APP_LOCK_DELAY = stringPreferencesKey(KEY_APP_LOCK_DELAY)
        private val BLOCK_SCREENSHOTS = booleanPreferencesKey(KEY_BLOCK_SCREENSHOTS)
        private val VOLUME_KEYS_TURN_PAGES = booleanPreferencesKey(KEY_VOLUME_KEYS_TURN_PAGES)
        private val TAP_ZONES_ENABLED = booleanPreferencesKey(KEY_TAP_ZONES_ENABLED)
        private val MISSING_BOOKS_BEHAVIOR = stringPreferencesKey(KEY_MISSING_BOOKS_BEHAVIOR)
    }
}
