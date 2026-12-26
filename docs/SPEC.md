# Spinebound — Product & Architecture Spec

Open-source (GPLv3) Android EPUB reader with a Material 3 Expressive interface, in the spirit of Moon+ Reader.
Package: `com.mowtiie.spinebound` · minSdk 29 (Android 10) · target SDK 36 · compile SDK 37.1 · one app module (`:app`) and a test-only `:baselineprofile` module (baseline profile and benchmarks, see `docs/PERFORMANCE.md`).

## 1. Decisions

| Topic | Decision |
|---|---|
| Language / UI | Kotlin, Jetpack Compose, Material 3 (Expressive components where stable), Material 3 Adaptive |
| Architecture | MVVM + unidirectional data flow; domain layer (use cases) only where logic is shared or complex |
| DI | Hilt (KSP) |
| Database | Room (KSP) with exported schemas and migration tests |
| Settings storage | DataStore Preferences |
| Reading engine | Readium Kotlin Toolkit (shared, streamer, navigator) |
| Navigation | Navigation Compose with type-safe `@Serializable` routes |
| Images | Coil (covers) |
| Theme | Spinebound's own scheme (primary #415F91) with standard, medium and high contrast; dynamic color on Android 12+ is optional and off by default |
| Background work | WorkManager (automatic backup, and keeping the app running during an import) |
| Formats in v1.0 | EPUB only |
| Importing | Both: pick files, and watched folders that are rescanned |
| File storage | Read in place via SAF URIs with persistable permissions; no copying |
| Default reading mode | Paginated |
| Reader page theme | Follows app light/dark by default ("Auto"), user can override |
| v1.0 features | Library, reader, reader customization, bookmarks with optional notes, highlights and notes on selected text, favorites and star ratings, in-book search, library import/export |
| Added in 1.4 | Read aloud (the device's text-to-speech), app lock and screenshot blocking |
| Later | Reading stats, PDF/CBZ, OPDS, WebDAV sync |
| License | GPLv3; no proprietary dependencies (keeps F-Droid possible) |
| Formatting | ktlint (android_studio style) via the ktlint Gradle plugin |
| Icons | Material Symbols Rounded, outlined; filled only for a selected or on state |

### Icons

- Material Symbols, Rounded style, weight 400, 24dp, added one by one as vector drawables from `google/material-design-icons` (Apache 2.0). There is no icon library dependency.
- Icons are outlined. The `_filled` variant is only for a selected or on state: the grid/list switch, the alignment buttons, a selected book's mark and the bookmark toggle. The one exception is the Add menu, whose Files and Folder icons are filled. Status marks and actions stay outlined.
- Where a symbol has no separate filled shape (list, alignment), the button's own highlight shows the selection.
- `Aa`, `A−` and `A+` in the reader stay text. The launcher icon and empty-shelf artwork are not interface icons.

## 2. Architecture

```
UI (Compose)            Route → Screen(UiState, events)
                          │
ViewModel               StateFlow<UiState>, event functions
                          │
Domain (optional)       Use cases for shared/complex logic
                          │
Data                    Repositories → Room DAOs · DataStore · Readium · SAF
```

- Screens are stateless; Routes connect ViewModels and navigation.
- ViewModels hold no Android `Context`; anything needing it lives in the data layer.
- Repositories map entities to domain models and expose `Flow`s.
- Coroutines with injected dispatchers; no blocking I/O on the main thread.

### Package layout

```
com.mowtiie.spinebound
├── SpineboundApplication.kt        (@HiltAndroidApp)
├── MainActivity.kt                 (FragmentActivity, edge-to-edge, hosts NavHost)
├── core/                           constants, dispatchers qualifiers, result helpers
├── di/                             DatabaseModule, ReadiumModule, DataStoreModule, DispatchersModule
├── data/
│   ├── db/                         AppDatabase, Converters, migration/
│   ├── db/dao/                     BookDao, BookmarkDao, HighlightDao, WatchedFolderDao
│   ├── db/entity/                  BookEntity, BookmarkEntity, HighlightEntity, WatchedFolderEntity
│   ├── preferences/                AppPreferencesRepository, ReaderPreferencesRepository (DataStore)
│   ├── readium/                    ReadiumServices, CoverExtractor, PublicationMetadataReader
│   ├── backup/                     BackupRepository, LibraryBackup (import/export file)
│   ├── importer/                   BookImporter, FolderScanWorker
│   ├── readaloud/                  ReadAloudController, ReadAloudService, SpeechEngine (Readium TTS)
│   ├── security/                   AppLock, DeviceLock
│   └── repository/                 BookRepository, BookmarkRepository, HighlightRepository, FolderRepository
├── domain/
│   ├── model/                      Book, Bookmark, Highlight, WatchedFolder, ReaderSettings, enums
│   └── usecase/                    only when needed (e.g. ImportBooksUseCase)
└── ui/
    ├── theme/                      Theme, Color, Type, Shape
    ├── navigation/                 Routes, SpineboundNavHost
    ├── components/                 shared composables (BookCover, EmptyState, ...)
    ├── library/  details/  reader/  settings/  folders/
```

## 3. Data model (Room, version 8)

**books** (`BookEntity`)

| Column | Type | Notes |
|---|---|---|
| id | Long, PK autoGenerate | |
| uri | String, unique index | SAF document URI |
| title | String | |
| author | String? | |
| description | String? | |
| publisher | String? | |
| language | String? | |
| cover_path | String? | cached cover file in app storage |
| file_size | Long | bytes |
| added_at | Long | epoch millis |
| last_opened_at | Long? | indexed (Recently read sort) |
| progression | Float | 0..1, for library cards |
| locator_json | String? | Readium `Locator` |
| is_finished | Boolean | |
| is_missing | Boolean | URI no longer readable |
| folder_id | Long? | FK → watched_folders, SET NULL |
| is_removed | Boolean | removed from the library but remembered (version 2) |
| removed_with_folder | Boolean | removed along with its watched folder; kept until added again (version 3) |
| is_favorite | Boolean | marked as a favorite (version 5) |
| rating | Int? | 1 to 5 stars; null when not rated (version 5) |
| series | String? | the series the book declares it belongs to (version 8) |
| series_index | Double? | its place in the series, as declared; may be fractional (version 8) |
| subjects | String? | JSON list of the subjects the book declares, shown as tags (version 8) |

**bookmarks** (`BookmarkEntity`)

| Column | Type | Notes |
|---|---|---|
| id | Long, PK | |
| book_id | Long, FK → books, CASCADE, indexed | |
| locator_json | String | |
| chapter_title | String? | |
| snippet | String? | text around the position |
| progression | Float | total progression 0..1 |
| created_at | Long | |
| note | String? | the reader's optional note (database version 4) |

**highlights** (`HighlightEntity`, database version 6)

| Column | Type | Notes |
|---|---|---|
| id | Long, PK | |
| book_id | Long, FK → books, CASCADE, indexed | |
| locator_json | String | the selection's Readium `Locator`, with the quoted words |
| text | String | the words that were selected |
| color | String | a `HighlightColor` name: YELLOW, GREEN, BLUE, PINK |
| style | String | a `HighlightStyle` name: HIGHLIGHT, UNDERLINE, STRIKETHROUGH, SQUIGGLY (version 7) |
| note | String? | the reader's optional note |
| progression | Float | total progression 0..1, to list them in reading order |
| created_at | Long | |

**watched_folders** (`WatchedFolderEntity`)

| Column | Type | Notes |
|---|---|---|
| id | Long, PK | |
| tree_uri | String, unique index | SAF tree URI |
| display_name | String | |
| last_scanned_at | Long? | |

Enums (stored as names): `BookSort { TITLE, AUTHOR, RECENTLY_READ, DATE_ADDED, RATING }`, `LibraryLayout { GRID, COVERS, LIST, DETAILS }`, `ReaderTheme { AUTO, DAY, SEPIA, NIGHT }`, `ReadingMode { PAGINATED, SCROLL }`, `TextAlignment { START, JUSTIFIED }`, `ThemeMode { SYSTEM, LIGHT, DARK }`, `ReaderFont { PUBLISHER_DEFAULT, SERIF, SANS_SERIF }`, `ContrastLevel { STANDARD, MEDIUM, HIGH }`, `HighlightColor { YELLOW, GREEN, BLUE, PINK }`, `HighlightStyle { HIGHLIGHT, UNDERLINE, STRIKETHROUGH, SQUIGGLY }`, `MissingBooksBehavior { KEEP, REMOVE }`.

### Importing rules

- Authors are the creators the book declares as authors (Readium lists illustrators and translators too).
- The backup file holds no covers. An imported book is stored with its cover marked as pending, and the cover is read when the book is found again, however that happens: a picked file, a watched folder or Locate file. A book that turns out to have no cover stops waiting and is not read again on every scan. Libraries imported by 1.3 or earlier are repaired once.
- "Empty library" (Settings → Library) deletes every book with what was kept about it, including remembered removals, and stops watching every folder; files are never touched. It asks first and offers an export, cannot be undone, and is not offered while anything is being added. Settings and the automatic backup folder are kept, library filters and the chosen group are cleared, and automatic backup skips an empty library.
- Imports and scans run in the app, not in a WorkManager job. One job only waits while any is under way, so that Android leaves the app running; no notification is shown, so how long that lasts in the background is Android's choice. Picked files still to be added are kept on the device until they are done, and are finished when the app is next opened, as are new folders and waiting covers, with the progress showing at once. Files beyond the permission limit cannot be kept. If adding fails, what was held for the files not yet added is released and they are counted as not added; so are files that have been resumed three times without any progress, so that one bad file cannot take the app down at every start. A library import and its result outlive the screen that started it.
- Covers waiting to be read are read a few at once, one run at a time, and show their progress whichever job started it, so it is back after the app was away; books found again are saved in groups, like new ones. Adding files or a folder shows progress from the moment they are chosen: "Looking for books" while a folder is listed, then a count of books, new and found again alike, until their covers are read. The message counts them apart ("Added 3 books, found 12 from your library"), leaving out whichever is zero. A rescan of folders already watched says nothing about books it found again.
- A book that declares no cover uses an image named like one, or the picture on an image-only first page.
- When the way details are read improves, the library is read again once in the background (`metadata_version`: 1 authors by role, 2 series and subjects, 3 subtitle, ISBN, publication date and contributors, 4 covers of imported books). Books whose file is missing are skipped, so they get the new details only when the version next goes up, except that one without a cover is marked to have it read when found.
- A file is a duplicate if it is the same document, or has the same file size, title and author as a book in the library.
- A new file matching a missing book relinks that book, keeping its position and bookmarks.
- Removing sets `is_removed`, so a folder rescan does not bring the book back; adding the file by hand does. Files are never deleted. Once Undo is no longer offered, a book added one by one releases its file permission, and its record is deleted only if no folder is watched.
- Stopping watching a folder keeps its books or removes them. Kept books stay readable (the folder permission is held while any remains) and rejoin the folder if it is added again. Books removed with a folder are kept as records, with place and bookmarks, until the folder or file is added again; a later scan of an already watched folder does not revive them. Records of folder books are never deleted by cleanup. Locating a missing book to a file that has a removed record replaces that record.
- "Missing books: hide" leaves books with missing files out of the library until the files return; nothing is deleted.
- Watched folders (including subfolders) are rescanned when the app comes to the foreground and after one is added. There is no periodic background scan.
- Android caps persisted URI permissions, so stop adding single files before the cap and suggest adding a folder.
- A cover whose file has gone, as after a restore from backup, is read from its book again after the next scan.

### Backup and release

- Settings → Library has a "Continue reading shelf" switch (off by default; `continue_reading_carousel`, in backups). With it on, the Library shows a carousel of the books being read above the shelf; see the `m3-layouts` skill.
- Settings → Backup has "Export library" and "Import library". Export writes one JSON file (format `spinebound-library`, version 1) with every preference (app and reader settings, library filters and grouping, the highlight pen, whether the rail is open, and how automatic backup is set) and every book that is not removed: its file URI, title, author, other metadata, size, dates, progress, place and finished flag, with its bookmarks and notes. Watched folders and covers are not included. Import matches books the way the importer does (document, then size, title and author): a matched book takes the newer place, stays finished if either copy is, and gains the bookmarks it lacks; any other book is added as missing and relinks when its file is added. A book removed here is not brought back. After a file is chosen a dialog offers Import or Cancel, with "Also restore settings" checked; unchecked, no preference changes. Restored settings replace the current ones. Automatic backup is turned on only where this device already has a usable backup folder, since access to one cannot be carried by a file, and its schedule follows. If filters or hidden missing books then hide any imported book, the message says so and offers "Show all", which clears the filters, shows missing books and opens the Library. Left out on purpose: reader brightness, folder access and watched folders, and cover pictures the reader chose. A setting added later must be added to the backup or to this list. Numbers from the file are checked (progress 0–1, font size within its range). The import runs in one transaction and finishes even if Settings is left. A file of another kind, or from a newer version, is refused.
- Automatic backup (Settings → Backup, off by default) writes the same file as `spinebound-auto-<date-time>.json` into a folder the user picks, daily, weekly (default) or monthly, and keeps the newest 3, 5 (default), 10 or 20 of them; other files are left alone. Turning it on without a usable folder opens the folder picker; choosing a folder backs up right away. A scheduled run writes nothing when the library is unchanged since the last backup, unless the folder holds none; "Back up now" always writes. An empty library is never written. The last result is shown under "Back up now", with no notification. The folder is the only one held with write permission, which is how cleanup knows to keep it. Turning backups off keeps the folder and its files.
- Android backup holds the database and preferences only. A restored library shows its books as missing until the folder or files are added again, which brings back places, bookmarks and highlights.
- Debug builds use the application ID suffix `.debug`, so they install beside a release.
- Release builds are shrunk with R8 and signed from `keystore.properties` when it exists. CI builds them unsigned.
- Medium and high contrast darken the secondary container, so progress bars and sliders use a lighter track there.

### Read aloud

- The book is spoken a sentence at a time by the device's text-to-speech engine, through Readium's TTS navigator. It is not offered for fixed-layout books or books without readable text.
- It goes on with the screen off or in another app, as a media playback foreground service with play, pause and stop in the notification and on the lock screen, and play and pause on headset buttons. The service is not exported. With app lock or Block screenshots on, the notification shows "Spinebound" instead of the title and cover.
- Leaving the book, swiping the app away or the notification's stop button stops it.
- The place is saved from the spoken sentence about once a second and on stopping, with how far into the book it is worked out from the book's positions where the sentence does not say. Reaching the end marks the book finished. The chapter title is saved with it, and stopping saves nothing that is already saved, so a page turned by hand while paused is kept.

In the reader:

- It starts from a Read aloud button in the toolbar (in More by default) or an assigned action, at the first sentence on screen, or from "Read from here" on selected text. It is not offered with a screen reader, which also stops it, and starting it stops auto-scroll and the other way round.
- A floating bar has Stop, Previous and Next sentence, Voice settings and play/pause. The sentence being spoken is marked and the page follows it. Turning or dragging the page, or going elsewhere, pauses following; "Back to reading" returns. While it speaks and is followed, the bar shrinks to its play/pause button after three seconds left alone, as auto-scroll's does while it runs; that button pauses and brings it back, a tap on the page brings it back too, and it never shrinks with a screen reader. Following never counts as the reader moving. While it speaks, pages looked at by hand are not saved and do not finish the book; while paused they are.
- Voice settings: speed (0.5–3×) and pitch (0.5–2×) in steps of 0.25, the sleep timer, and the voice. The voice is one row that turns the same sheet into a page of the device's voices for the book's language, one region at a time (the chosen voice's, else the device's), numbered within the region, offline ones first, with internet voices labeled; it has its own play/pause, and Back returns to the settings. Speed 1×, pitch 1× and the device's voice by default. A missing voice offers to install it.
- Sleep timer: Off, 15, 30, 45, 60 minutes or End of chapter. It counts only while reading, shows the time left above the bar, pauses at the end, and is off again for the next session. End of chapter pauses at the next contents entry, or at the end of the file.

### Crash reports

- An uncaught error is written to app-private storage, replacing any earlier report, and then crashes as usual. The report is not backed up and the app sends nothing.
- Messages that look like they name a file or path are removed whole.
- On the next start a full-screen dialog shows the report, with Copy at the top, Save to file at the bottom and a close button. Only those close it, not Back or a tap outside. Copying, a successful save and closing delete the report.
- Release builds keep line numbers and copy the R8 mapping to `release/mapping-<version>.txt`; see `docs/CRASH_REPORTS.md`.

### Reading rules

- The saved `Locator` in the database is the source of truth: saved about once a second while reading and on stop.
- A book is marked finished once its last page has stayed on screen for about a second; dragging the slider past it does not count.
- Reader settings apply to all books. The Auto theme follows the app's light or dark theme; the page theme changes only the page.
- Changing line, letter or paragraph spacing, first-line indent, hyphenation or alignment turns publisher styles off, with a notice, because Readium ignores them while they are on. Font weight and margins do not.
- Page numbers and their steps: line spacing 1.0–2.0 (0.1), letter spacing 0–50% (5), paragraph spacing 0–2.0 (0.2), indent 0–3.0 (0.3), weight 300–700 (100), side margin 0.5–2.0 times Readium's own (0.1), top and bottom margin 16–64 dp (4; not used with a screen reader, where the page is laid out between the bars). Zero paragraph spacing or indent, and weight 400, leave the book's own. Until hyphenation is chosen, justified text is hyphenated.
- The Day/Night button switches to the opposite of what is showing; Auto and Sepia are chosen in the settings sheet.
- The Rotate screen button switches between portrait and landscape and holds it, even with auto-rotate off, until the reader is left, which returns to the device's own rotation. It is hidden on screens 600dp and wider on Android 16 and later, where the system ignores such requests.
- Night pages keep pictures in their own colors, including those on pages marked as title pages, which Readium would invert. Pictures with "gaiji" in their class are small characters and stay inverted. This is done by adding a style to pages as they are read.
- Two pages are shown in landscape windows at least 600dp wide, phones included.
- Tapping the bookmark button opens "Bookmark page" with a Note field that may be left empty (Save / Cancel); Cancel adds nothing. The note shows in the bookmarks list above the snippet.
- A page is bookmarked when a bookmark's spot is on screen, whatever layout it was made in. The button removes every bookmark on the screen, with Undo; nothing marks the page while the controls are hidden.
- Right-to-left and vertical-text books cannot be measured yet: a bookmark shows there only at nearly the same position, so after a layout change the button may not be filled.
- Bookmarks are listed in reading order with chapter, the first words at the top of the screen, percentage and date. Going to one shows the page that contains it and offers "Jump back".
- The toolbar opens the sheet on Chapters; "Bookmarks" in Book details opens the reader on the Bookmarks tab, and is hidden while the file is missing.
- Search ignores case and accents. It runs as you type from two characters, or on the keyboard's search button for one; until something is typed the panel says "Search this book" with a line on what to do, one letter asks for another or the search button, and nothing found or a failure is said in the middle and announced to screen readers; results keep arriving chapter by chapter and stop at 500. The query, results and list place are kept until the reader is left; if Android ends the app in the background, search starts empty.
- Results are headed by the first contents entry of their file, so a file holding several chapters shows them all under the first.
- Opening a result goes to the matched text, marks it for a few seconds and offers "Jump back". Fixed-layout books have no search.
- "Jump back" is offered after a jump for about 10 seconds, longer if Android's accessibility timeout says so.
- In scroll mode a tap that would turn the page shows or hides the controls, sideways swipes change chapter, swipe up and down scroll, and volume keys that would turn pages are left to the system. Fixed-layout books are never scrolled.
- A reflowable book with a single HTML file over 1 MB (uncompressed) opens in scroll mode even when Paginated is chosen, because laying out one huge file in pages takes minutes. A snackbar says so once. The reading mode buttons show the mode in use, and choosing Paginated there applies until the reader is closed; it is not saved per book and the saved setting is never changed by this.
- After rotation the navigator is reopened at the saved position rather than restored, and the shown page is checked against it. Only positions the reader moved to are saved, so rotating cannot creep the position.
- The page is padded for the display cutout only; system bars and controls lie over it, so showing them never reflows the text.

## 4. DataStore preferences

- App: `theme_mode`, `dynamic_color`, `contrast_level`, `library_sort`, `library_layout`, `library_progress_style`, `library_progress_only_reading`, `library_filters` (string set), `keep_screen_on`, `tap_zones`, `swipe_up`, `swipe_down`, `volume_up`, `volume_down`, `status_hold`, `read_aloud_speed`, `read_aloud_pitch`, `read_aloud_voices` (string set, one voice per language), `auto_scroll_speed`, `toolbar_items`, `missing_books_behavior`, and, never exported or imported, `app_lock`, `app_lock_delay`, `block_screenshots`. The `volume_keys_turn_pages` and `tap_zones_enabled` switches written up to 1.2 are read where the actions are absent, in settings and in backups.
- Automatic backup, never exported: `auto_backup_enabled`, `auto_backup_folder`, `auto_backup_frequency`, `auto_backup_kept`, `auto_backup_last_backup_at`, `auto_backup_last_hash`, `auto_backup_last_run_at`, `auto_backup_last_result`.
- Reader defaults: `reader_theme`, `font_size`, `font_family`, `line_height`, `letter_spacing`, `paragraph_spacing`, `paragraph_indent`, `font_weight`, `side_margin`, `vertical_margin`, `hyphenation`, `custom_text_color`, `custom_page_color`, `saved_looks` (JSON), `status_bar`, `status_items`, `brightness`, `brightness_swipe`, `warmth`, `text_alignment`, `reading_mode`, `publisher_styles`. The `line_spacing` and `page_margins` names written up to 1.2 (Compact, Normal, Relaxed) are read as 1.2/1.4/1.8 and 0.5/1.0/2.0 where the numbers are absent, in settings and in backups.

Defaults:

- App: theme System, dynamic color off, contrast Standard, sort Recently read, layout Grid, progress as a bar on every book, keep screen on, volume keys changing the volume, tap zones in thirds, swipes doing nothing, status bar long press left Day or night, middle Display settings, right Auto-scroll, auto-scroll speed 3, missing books Keep (shown as missing), app lock off (locking immediately once on), screenshots allowed.
- Reader: theme Auto, font size 1.0×, font Publisher default, line spacing 1.4, letter and paragraph spacing and indent the book's own, weight 400, side margin 1.0, top and bottom 16 dp, alignment Start, Paginated, publisher styles on.

Key names are `const val`s in the repository companion objects.

## 5. Navigation

Routes (`@Serializable`): `Library`, `Notebook`, `History`, `Settings` (the four drawer destinations), `BookDetails(bookId: Long)`, `Reader(bookId: Long, openBookmarks: Boolean = false, bookmarkId: Long? = null)`, `License`, `WatchedFolders`.
On expanded+ windows (840dp and wider, whatever the height), Library + BookDetails and Settings + category render in `ListDetailPaneScaffold`; the screens reached from Settings open in its right pane. There each category has an icon and a line saying how it is set, rows are at most 640dp wide, and Reading starts with a sample page in the chosen page theme, font and layout.

With a physical keyboard the reader turns pages with the arrows (mirrored for right-to-left books), Page Up, Page Down and Space, and Ctrl+F searches; Escape is Back throughout the app. The pane that does not stretch (the details, or the list of books or categories) is 360dp, 412dp from 1200dp.
- The library has the whole width until a book is picked; details then open beside it, with a close button. A window made narrower shows them as the Book details screen. There is no shared-element transition into the pane.
- Settings has a "Security and privacy" category between Backup and About. App lock asks for the device's own unlock (fingerprint or face, or the phone's PIN, pattern or password; Spinebound keeps none of its own) before turning on or off; with no screen lock it says so and offers the system's security settings. Lock after is Immediately, 1, 5 or 15 minutes away, and applies from the moment the app is left (turning the screen is not leaving); a new process always starts locked. While the lock is on, "Lock now" at the bottom of the drawer (after the places in the rail) locks at once whatever the delay; the lock screen then waits for Unlock, and opens the prompt by itself only after the app is left and reopened. A file or folder picker the app opened may take 2 minutes whatever is chosen. The lock screen (app name and Unlock, opening the prompt by itself, Back leaving the app) covers everything, the app drawing none of its screens until unlocked in a new window. If the device's screen lock is removed, the lock turns off with a notice. With the lock on, recent apps shows no page (Android 13 and up). Block screenshots also blocks screen recording and hides the app in recent apps. The lock keeps people out of the app; it does not encrypt the books or exported backups, and a line under the settings says so. Neither setting is exported or imported.
- Settings lists its six categories beside the chosen one's settings. Watched folders and License stay full screens.
- Tapping a book in the library opens the reader; a missing book opens its details. Book details opens from Details in the selection's app bar (one book selected) or the reader's toolbar, and beside the library on wide windows.
- Library, Notebook, History and Settings are reached from a modal navigation drawer on windows narrower than 600dp or shorter than 480dp, and from a navigation rail on larger ones; both show only on those screens. The rail is slim, with an icon and a small label each, and its menu button expands it: over the content below 1200dp, beside it from 1200dp, where it stays as it was left. Its items are centered in its height on windows at least 720dp tall and sit at the top of lower ones, and under its menu button is a button that adds books (Files or Folder, from a dropdown; labeled once the rail is expanded). Books picked there are shown arriving in the Library, which has no Add button of its own beside a rail. The Library's title is "Library".
- Selecting text in the reader (long press) shows the system's selection menu with Highlight, Note and Copy. Highlight marks the words with the style and color last picked (filled yellow first, remembered across books) with an Undo notice; Note marks them and opens the highlight's sheet. Tapping a marked passage opens that sheet: the words drawn with their pen, the style (highlight, underline, strikethrough or squiggly) and four colors, a note that starts as one line and takes new ones, and a bar with Delete (with Undo), Copy, Share and Done. Share sends the words in quotes, the book's title and author, and the note. The same words in the same place are not marked twice. A highlight records the element it was selected in, so a passage that repeats is drawn where it was chosen. One with a note has a small note icon in the page margin, which also opens the sheet. Highlights are drawn as Readium decorations, and are kept with a quote of their text so they still find their place after the layout changes. The Chapters and Bookmarks sheet has a Highlights tab with its own search, and export and import carry them. The action bar stays above the keyboard; opened by Note the sheet starts in the note field. The Bookmarks page has filter chips under its app bar: Bookmarks and Highlights choose the kinds shown (none means both) and Notes keeps only what has a note; they combine with the search, and an empty result offers to clear them.
- The Notebook (formerly Bookmarks) has three tabs, Bookmarks, Highlights and Notes (the notes written on either, bookmarks and highlights alike), one chosen at a time and kept across rotation. The tab lists the books that have something of its kind, each with how many; choosing a book lists those marks (beside the list where there is room for two panes, otherwise instead of it). Tapping a bookmark or a highlight opens the book at that spot, and either can be removed with Undo. A book's More menu exports its notes as Markdown, shared as text or saved to a file: the highlights, with their notes, and the bookmarks that have a note, as the tab leaves them, in reading order under their chapters. A Sort menu orders the books (recently marked, title, author, most marked) or a book's bookmarks (reading order, newest, oldest), and the search, opened from the app bar as the library's is, has chips for where to look (Bookmarks: a bookmark's chapter and snippet; Highlights: the words highlighted; Notes: the notes written on either; none chosen looks everywhere, titles and authors included) and lists what it finds grouped by book, whatever the tab. History lists books that were opened, newest first, grouped by Today, Yesterday, This week and month; a Sort sheet (a modal bottom sheet like the Library's: "Sort by" chips for Last read, Title, Author and Progress, and under them two connected toggle buttons for the way round, worded for the field, the field's usual way first) orders it, and every sort but the last read is one list with no periods; the sort and its way round are saved with the settings and are in backups. It is searched the same way, by title or author, with no chips; it is otherwise read-only. With two panes the tabs head the list, and the open book is laid out as a page: a header with the cover, title, Continue reading and Export, then the passages in serif, drawn with their pen, with the notes in a margin beside them where there is room.
- Settings has a small top app bar. About lists License, Source code, Privacy policy (opens `PRIVACY.md` on GitHub), Support the developer (opens the developer's Ko-fi page), Author (opens the author's GitHub page) and Version, in that order; seven taps on Version show a greeting.
- The library has no Continue reading row and no controls row. With the Grid or Covers only layout the sheet has a Progress section: None, Bar (the default), Percentage (a badge on the cover) or Both, and an "Only books being read" switch that leaves progress off books not started, finished or missing. List and Detailed list keep their own. A funnel button ("Library Filter") in the top app bar, after Search, opens a sheet with Filter by (status chips: Not started, Reading, Finished, and Missing while missing books are shown), Sort by (chips) and, last, Layout (grid, covers only, list, detailed list). The covers-only grid has 3 columns on a phone. Filters and sort are saved; the filters narrow the shelf only, not the search. Filters that leave no books show "No books match these filters" with "Clear filters".
- Group by is in the sheet's Filter by section, set apart from the status chips by a divider above and below and a small "Group by" label: single-select chips for the field (Author, Publisher, Series, Tags; tapping the chosen one takes the grouping away) and, once a field is set, a full-width value dropdown labeled with the field. The value starts at "All Authors" / "All Publishers" / "All Series" / "All Tags", which gives every value its own heading with how many books are under it; the dropdown cannot be typed into and lists the values, wrapping long ones to two lines. Choosing one value keeps only the books that have it, with no headings, so the filter icon shows as active and "Clear filters" clears the value (the field stays). In the lists the heading stays at the top while its books go by; in the grids headings span the row. Groups go A to Z; books without a value (Unknown author, No publisher, No series, No tags) are last. A book with several authors, publishers or tags is listed under each; Select all counts it once. In a series the books follow their numbers, those without one last. The field and value are saved (`library_group_field`, `library_group_value`), carried by export and import like the filters, and apply to the shelf only, not the search.
- Authors and publishers are stored as one text, so grouping splits it at commas ("Doe, John" would be two). Tags are the book's own subjects; series and subjects are read from the file (`belongs-to-collection` of type series, `dc:subject`), shown on Book details, and carried by export and import.
- The library's top bar takes a tint once content is scrolled under it. The Add button hides while scrolling down and returns on the way up; it stays while a screen reader is on.
- Library messages (books added, removed with Undo) show at the bottom, under the Add button, which moves up while one shows.
- The Add menu's items are "Files" and "Folder".
- Library search opens empty, with a hint, and lists nothing until something is typed. It looks in the title and the author. Status filters live in the Library Filter sheet. Each book has one status, with missing and then finished taking precedence.
- Selecting books (long press) turns the app bar into the number selected, with close, then Details (one book selected), Favorite (adds the heart to all, or takes it away once all have it) and Remove as icons, and a menu with Reading status (a dropdown with Auto, Not started, Reading, Finished; Auto works each book's status out from its progress: 98% or more is Finished, any progress is Reading, none is Not started, with its place left alone), Rating (1 to 5 stars for all, or clear) and Select all. Not started clears the place, progress and last-read date of the books, keeps their bookmarks, and offers Undo; Reading marks them as opened with the place kept; Finished marks them finished. The selection stays after these actions.
- Favorites show a heart on covers and rows; the detailed list shows the rating. The Library Filter sheet has a Favorites chip (it narrows the shelf together with the status chips) and Sort by Rating (best first, unrated last). Book details has the star rating (tap the current star to clear) and a filled heart toggle in the app bar. The favorite heart is tertiary.
- Export and import carry favorites and ratings: a favorite in either copy stays a favorite, and a rating given here is not replaced by the file's.
- The reader's Chapters and Bookmarks sheet has a search field on each tab that narrows its list; chapters match by title, bookmarks by chapter, note and snippet. A button beside it lists that tab last to first, with sub-chapters staying under their parent; each tab has its own choice, remembered for every book and carried by export and import.
- The page theme can also be Custom: the reader's own text and page colors, over Readium's night theme if the page color is dark and its day theme if not. Below 4.5:1 contrast the editor warns but allows it.
- A look is a name with colors, font, size, weight, spacing, margins, hyphenation, alignment and publisher styles. Four are built in and cannot be changed. Saved ones can be updated, renamed and deleted, with names unique among all looks. They are kept by "Reset to defaults"; an import adds them, replacing any of the same name.
- The status bar (off by default) is a strip of its own under the page, so it never covers text. Without it the page shows nothing: no percentage. Chapter at the left, page in chapter and percent in the middle, clock and battery at the right; each can be left out. Page in chapter is shown only where pages can be counted (not scrolling, vertical, right-to-left or fixed layout). It is not shown with a screen reader. Display settings has a checkbox for each item under a preview of the bar.
- Brightness follows the system unless set, applies to the reader's window only and ends on leaving. It is not backed up. The left-edge swipe is off by default and with a screen reader; taps there still turn pages.
- Actions: previous page, next page, show controls, bookmark, contents, search, display settings, day or night, auto-scroll, read aloud, nothing. Each of nine tap zones takes one; the middle always shows the controls. Presets: Thirds, One hand, Forward, Off. Previous and next swap for taps in right-to-left books.
- Swipe up and down take an action on paginated reflowable books, except while text is selected: a quick, mostly vertical stroke, not starting at the very top or bottom.
- Each volume key takes an action or goes on changing the volume. Holding it repeats page turns only.
- A long press on the left, middle or right of the status bar takes an action.
- Auto-scroll is for scrolled, reflowable books without vertical text, and is not offered with a screen reader. It starts from a button in the reader toolbar (pinned or in More) or an assigned action; with paginated pages the action says scroll mode is needed and offers to switch. Speed is 1 to 10, each step 5 dp a second. Reader controls sets it with a slider of ten stops and Slower and Faster buttons, under a sample of about four lines in the reader's colors and font that moves at that pace; the sample stands still when animations are removed or a screen reader is on. A touch on the page pauses it and does nothing else, as do leaving the app and any other action; showing the controls or opening a sheet, dialog or search ends it, as does the end of the book. The screen stays on while it runs. The page rests for a moment every five seconds, which is when the place is saved. At the end of a file it waits, then goes on to the next.
- Warmth lays translucent amber over the reader and takes no touches. Sheets and dialogs that open in their own window are not tinted.
- The Display settings sheet opens at half the screen and can be dragged up to show every setting. It has three tabs: Theme, Text and Layout.
- On Book details the cover opens full screen (pinch, drag, double tap). Covers are stored at up to 400×600; the viewer reads a copy of up to 1600×2400 from the book file for it, in memory only, and keeps the stored one if the file is missing or has no cover.
- The chapter title is the contents entry whose heading is the latest on screen or before it, asked of the page, since one file can hold several chapters; an entry gone to by name stays the chapter while its heading shows.
- The reader's top bar has only Back and the chapter title. The bottom toolbar, docked in the bottom panel with standard colors, holds one to five pinned buttons, in the reader's order, and a More button with the rest: Chapters, Bookmark, Search, Display settings, Day or night, Book details, Rotate screen, Auto-scroll. The first five are pinned by default. A button the book or device cannot use is left out without losing its place. The Toolbar screen, reached from More and from Settings, pins, unpins and reorders them; export and import carry the choice.
- The reader's toolbar offers Book details. Details opened from there has no Bookmarks, and its reading button, like Back, returns to the page. Removing the book from there closes the reader too and returns to where the book was opened from.

### Accessibility
- While a screen reader explores by touch, the reader keeps its controls and system bars shown, lays the page out between them, adds Previous/Next page buttons (Previous/Next chapter when scrolling), ignores tap zones and swipes, and saves the places the screen reader scrolls to.
- Every control has a name and a 48dp target, titles are headings, text reaches 4.5:1, and layouts work at 200% font size.

## 6. Milestones

Each milestone ends with a building app and passing unit tests.

1. **Foundation**: dependencies, Hilt, Room v1 schema, DataStore, theme (dynamic + static fallback), navigation skeleton, empty Library screen, ktlint, LICENSE/README/CHANGELOG.
   *Done when:* app launches to the Library empty state in light and dark, edge-to-edge, on Android 10 and 14+.
2. **Import & library**: file picker and folder picking with persistable permissions, metadata + cover extraction via Readium, grid/list, sort, search, remove with undo, missing-file detection, WorkManager folder rescan, Book details screen (single pane; the reading and Bookmarks buttons come with milestones 3 and 5).
   *Done when:* importing a folder of 20 EPUBs shows progress, covers and metadata; duplicates are skipped; a deleted file shows as missing.
3. **Basic reader**: open EPUB, paginated reading, tap zones, controls toggle, progress slider, chapters sheet, save/restore `Locator` (incl. rotation and process death), Book details "Start/Continue reading" button.
   *Done when:* reopening a book returns to the exact position; rotation keeps the position.
4. **Reader customization**: display settings sheet backed by DataStore + `EpubPreferences`, Auto/Day/Sepia/Night, scroll mode, two-page spread on wide screens.
   *Done when:* every setting applies live and persists across launches.
5. **Bookmarks**: toggle bookmark in reader, Bookmarks tab, swipe to delete with undo, open-on-bookmarks from Book details.
6. **In-book search**: search UI per breakpoint, streamed results grouped by chapter, jump + highlight + "Jump back".
7. **Settings, adaptive polish & release**: Settings and Watched folders screens, list-detail on large screens, accessibility pass (TalkBack, 48dp targets, contrast), CI (GitHub Actions: ktlint + unit tests + assembleRelease), signed v1.0.0.

## 7. Risks

- Fragment inside Compose: verify lifecycle, rotation and process death in milestone 3.
- Malformed EPUBs: show "Couldn't open this book", never crash; keep a set of messy test files.
- Revoked/moved URIs: detect on open and on rescan; mark as missing.
- Large libraries: paging or lazy loading for covers; folder scans off the main thread with progress.
