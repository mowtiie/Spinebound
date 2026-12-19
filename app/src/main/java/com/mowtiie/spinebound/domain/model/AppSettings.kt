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
    // Statuses the library is narrowed to; none shows every book.
    val libraryFilters: Set<BookStatus> = emptySet(),
    // Narrows the library to favorites, besides any status filters.
    val libraryFavoritesOnly: Boolean = false,
    // Null shows the books ungrouped.
    val libraryGroup: GroupLevel? = null,
    // The books being read, as a row above the library. Off until the reader asks for it.
    val continueReadingCarousel: Boolean = false,
    val keepScreenOn: Boolean = true,
    val volumeKeysTurnPages: Boolean = false,
    val tapZonesEnabled: Boolean = true,
    val missingBooksBehavior: MissingBooksBehavior = MissingBooksBehavior.KEEP
)
