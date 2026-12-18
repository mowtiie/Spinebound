package com.mowtiie.spinebound.domain.model

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val contrastLevel: ContrastLevel = ContrastLevel.STANDARD,
    val librarySort: BookSort = BookSort.RECENTLY_READ,
    val libraryLayout: LibraryLayout = LibraryLayout.GRID,
    // Statuses the library is narrowed to; none shows every book.
    val libraryFilters: Set<BookStatus> = emptySet(),
    // Narrows the library to favorites, besides any status filters.
    val libraryFavoritesOnly: Boolean = false,
    // From the outer level in; empty shows the books ungrouped.
    val libraryGroups: List<GroupLevel> = emptyList(),
    val keepScreenOn: Boolean = true,
    val volumeKeysTurnPages: Boolean = false,
    val tapZonesEnabled: Boolean = true,
    val missingBooksBehavior: MissingBooksBehavior = MissingBooksBehavior.KEEP
)
