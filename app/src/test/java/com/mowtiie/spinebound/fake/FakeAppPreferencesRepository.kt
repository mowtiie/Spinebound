package com.mowtiie.spinebound.fake

import com.mowtiie.spinebound.data.preferences.AppPreferencesRepository
import com.mowtiie.spinebound.domain.model.AppLockDelay
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.ContentsTab
import com.mowtiie.spinebound.domain.model.ContrastLevel
import com.mowtiie.spinebound.domain.model.GroupLevel
import com.mowtiie.spinebound.domain.model.HistorySort
import com.mowtiie.spinebound.domain.model.LibraryLayout
import com.mowtiie.spinebound.domain.model.MissingBooksBehavior
import com.mowtiie.spinebound.domain.model.ProgressStyle
import com.mowtiie.spinebound.domain.model.ReaderAction
import com.mowtiie.spinebound.domain.model.SortDirection
import com.mowtiie.spinebound.domain.model.ThemeMode
import com.mowtiie.spinebound.domain.model.ToolbarItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

class FakeAppPreferencesRepository : AppPreferencesRepository {
    private val flow = MutableSharedFlow<AppSettings>(replay = 1)
    private var current = AppSettings()

    override val settings: Flow<AppSettings> = flow

    suspend fun emit(value: AppSettings) {
        current = value
        flow.emit(value)
    }

    override suspend fun setLibrarySort(sort: BookSort) = emit(
        current.copy(
            librarySort = sort,
            // Another field goes back to its usual direction, as the real one does.
            librarySortDirection = if (sort ==
                current.librarySort
            ) {
                current.librarySortDirection
            } else {
                sort.defaultDirection
            }
        )
    )

    override suspend fun setLibrarySortDirection(direction: SortDirection) =
        emit(current.copy(librarySortDirection = direction))

    override suspend fun setHistorySort(sort: HistorySort) = emit(
        current.copy(
            historySort = sort,
            historySortDirection = if (sort ==
                current.historySort
            ) {
                current.historySortDirection
            } else {
                sort.defaultDirection
            }
        )
    )

    override suspend fun setHistorySortDirection(direction: SortDirection) =
        emit(current.copy(historySortDirection = direction))

    override suspend fun setLibraryLayout(layout: LibraryLayout) = emit(current.copy(libraryLayout = layout))

    override suspend fun setLibraryFilters(filters: Set<BookStatus>) = emit(current.copy(libraryFilters = filters))

    override suspend fun toggleLibraryFilter(status: BookStatus) {
        val filters = current.libraryFilters
        emit(current.copy(libraryFilters = if (status in filters) filters - status else filters + status))
    }

    override suspend fun setLibraryFavoritesOnly(favoritesOnly: Boolean) =
        emit(current.copy(libraryFavoritesOnly = favoritesOnly))

    override suspend fun setLibraryGroup(level: GroupLevel?) = emit(current.copy(libraryGroup = level))

    override suspend fun setThemeMode(themeMode: ThemeMode) = emit(current.copy(themeMode = themeMode))

    override suspend fun setDynamicColor(enabled: Boolean) = emit(current.copy(dynamicColor = enabled))

    override suspend fun setContrastLevel(contrastLevel: ContrastLevel) =
        emit(current.copy(contrastLevel = contrastLevel))

    override suspend fun setContinueReadingCarousel(enabled: Boolean) =
        emit(current.copy(continueReadingCarousel = enabled))

    override suspend fun setKeepScreenOn(enabled: Boolean) = emit(current.copy(keepScreenOn = enabled))

    override suspend fun setProgressStyle(style: ProgressStyle) = emit(current.copy(progressStyle = style))

    override suspend fun setProgressOnlyReading(onlyReading: Boolean) =
        emit(current.copy(progressOnlyReading = onlyReading))

    override suspend fun setAppLock(enabled: Boolean) = emit(current.copy(appLock = enabled))

    override suspend fun setAppLockDelay(delay: AppLockDelay) = emit(current.copy(appLockDelay = delay))

    override suspend fun setBlockScreenshots(enabled: Boolean) = emit(current.copy(blockScreenshots = enabled))

    override suspend fun setTapZones(zones: List<ReaderAction>) = emit(current.copy(tapZones = zones))

    override suspend fun setTapZone(index: Int, action: ReaderAction) =
        emit(current.copy(tapZones = current.tapZones.toMutableList().also { it[index] = action }))

    override suspend fun setSwipeAction(up: Boolean, action: ReaderAction) =
        emit(if (up) current.copy(swipeUpAction = action) else current.copy(swipeDownAction = action))

    override suspend fun setVolumeAction(down: Boolean, action: ReaderAction) =
        emit(if (down) current.copy(volumeDownAction = action) else current.copy(volumeUpAction = action))

    override suspend fun setAutoScrollSpeed(speed: Int) = emit(current.copy(autoScrollSpeed = speed))

    override suspend fun setReadAloudSpeed(speed: Float) = emit(current.copy(readAloudSpeed = speed))

    override suspend fun setReadAloudPitch(pitch: Float) = emit(current.copy(readAloudPitch = pitch))

    override suspend fun setReadAloudVoice(language: String, voice: String?) = emit(
        current.copy(
            readAloudVoices = if (voice == null) {
                current.readAloudVoices - language
            } else {
                current.readAloudVoices + (language to voice)
            }
        )
    )

    override suspend fun updateToolbarItems(change: (List<ToolbarItem>) -> List<ToolbarItem>) =
        emit(current.copy(toolbarItems = change(current.toolbarItems)))

    override suspend fun updateReversedContentsTabs(change: (Set<ContentsTab>) -> Set<ContentsTab>) =
        emit(current.copy(reversedContentsTabs = change(current.reversedContentsTabs)))

    override suspend fun setRailExpanded(expanded: Boolean) = emit(current.copy(isRailExpanded = expanded))

    override suspend fun setStatusHoldAction(index: Int, action: ReaderAction) =
        emit(current.copy(statusHoldActions = current.statusHoldActions.toMutableList().also { it[index] = action }))

    override suspend fun setMissingBooksBehavior(behavior: MissingBooksBehavior) =
        emit(current.copy(missingBooksBehavior = behavior))
}
