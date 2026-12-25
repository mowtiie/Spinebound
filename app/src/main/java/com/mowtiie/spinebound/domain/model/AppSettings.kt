package com.mowtiie.spinebound.domain.model

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val contrastLevel: ContrastLevel = ContrastLevel.STANDARD,
    val librarySort: BookSort = BookSort.RECENTLY_READ,
    val librarySortDirection: SortDirection = librarySort.defaultDirection,
    val historySort: HistorySort = HistorySort.LAST_READ,
    val historySortDirection: SortDirection = historySort.defaultDirection,
    val libraryLayout: LibraryLayout = LibraryLayout.GRID,
    val progressStyle: ProgressStyle = ProgressStyle.BAR,
    // Leaves progress off books not started, finished or missing.
    val progressOnlyReading: Boolean = false,
    // Security settings are this device's own: a library export does not carry them.
    val appLock: Boolean = false,
    val appLockDelay: AppLockDelay = AppLockDelay.IMMEDIATELY,
    val blockScreenshots: Boolean = false,
    // Statuses the library is narrowed to; none shows every book.
    val libraryFilters: Set<BookStatus> = emptySet(),
    // Narrows the library to favorites, besides any status filters.
    val libraryFavoritesOnly: Boolean = false,
    // Null shows the books ungrouped.
    val libraryGroup: GroupLevel? = null,
    // The books being read, as a row above the library. Off until the reader asks for it.
    val continueReadingCarousel: Boolean = false,
    val keepScreenOn: Boolean = true,
    val tapZones: List<ReaderAction> = TapZonePreset.THIRDS.zones,
    val swipeUpAction: ReaderAction = ReaderAction.NOTHING,
    val swipeDownAction: ReaderAction = ReaderAction.NOTHING,
    // NOTHING leaves a volume key changing the volume.
    val volumeUpAction: ReaderAction = ReaderAction.NOTHING,
    val volumeDownAction: ReaderAction = ReaderAction.NOTHING,
    val statusHoldActions: List<ReaderAction> = DEFAULT_STATUS_HOLD,
    val autoScrollSpeed: Int = DEFAULT_AUTO_SCROLL_SPEED,
    val readAloudSpeed: Float = DEFAULT_READ_ALOUD_SPEED,
    val readAloudPitch: Float = DEFAULT_READ_ALOUD_PITCH,
    // The voice picked for a language, by its code; one without takes the device's default.
    val readAloudVoices: Map<String, String> = emptyMap(),
    val toolbarItems: List<ToolbarItem> = DEFAULT_TOOLBAR,
    // Tabs of the reader's contents sheet listed last to first.
    val reversedContentsTabs: Set<ContentsTab> = emptySet(),
    // The navigation rail of a large window, left open.
    val isRailExpanded: Boolean = false,
    val missingBooksBehavior: MissingBooksBehavior = MissingBooksBehavior.KEEP
)
