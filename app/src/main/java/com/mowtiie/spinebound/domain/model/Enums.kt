package com.mowtiie.spinebound.domain.model

// Entry names are persisted; renaming one resets that preference for existing users.

enum class BookSort { TITLE, AUTHOR, RECENTLY_READ, DATE_ADDED }

enum class LibraryLayout { GRID, LIST }

enum class ReaderTheme { AUTO, DAY, SEPIA, NIGHT }

enum class ReaderFont { PUBLISHER_DEFAULT, SERIF, SANS_SERIF }

enum class ReadingMode { PAGINATED, SCROLL }

enum class SpacingPreset { COMPACT, NORMAL, RELAXED }

enum class TextAlignment { START, JUSTIFIED }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class ContrastLevel { STANDARD, MEDIUM, HIGH }

enum class MissingBooksBehavior { KEEP, REMOVE }
