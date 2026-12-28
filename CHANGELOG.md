# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- Progress options in Library Filter for the Grid and Covers only layouts: a bar, a percentage, both or neither, and only on books being read if you like.
- Search in book says what to do before anything is typed, and when nothing is found.
- App lock: Spinebound can ask for your fingerprint, face or screen lock, at once or after a few minutes away.
- "Empty library" in Settings removes all books, what was kept about them and the watched folders. Book files are not deleted.
- With app lock on, "Lock now" in the navigation drawer or rail locks the app at once.
- Block screenshots, which also blocks screen recording and hides the app in recent apps.
- Read aloud with your device's text-to-speech, also with the screen off: from the reader's toolbar, an assigned tap or key, or "Read from here" on selected text. The sentence is marked and the page follows, with speed, pitch, voice and a sleep timer.

### Changed

- Security and privacy settings no longer show the note about encryption under Block screenshots.
- The License screen's top bar lifts as the text scrolls under it.
- Short confirmations, such as "Details saved" or "Library emptied", show as brief pop-up messages instead of bars at the bottom of the screen.
- The auto-scroll bar stays solid instead of fading while the page scrolls.
- Auto-scroll speed in Reader controls is a slider with a sample that moves at that pace.

- Exports and automatic backups carry every preference, including library filters and grouping, the highlight pen and how automatic backup is set.
- Importing asks first whether to restore settings too, and offers "Show all" if restored filters hide imported books.

- The message after adding books says how many were found again in your library, apart from the ones added.

### Fixed

- Covers stayed blank after importing a library and then adding its files or folders. Libraries already affected are repaired.
- Adding a folder after importing a library showed no progress and no message.
- Adding files or folders after importing a library is much faster, and its progress returns if you leave the app and come back.
- "Show all" after an import now opens the Library.
- The app closed as soon as it opened on screens 360dp wide or narrower.
- Imports keep going when you leave the app, and are finished, with their progress, if Android closed it meanwhile.

## [1.3] - 2026-12-23

### Added

- A privacy policy, linked from Settings under About.
- Keyboard and mouse: arrows, Page Up, Page Down and Space turn pages, Ctrl+F searches the book, Escape goes back, and a right-click selects a book like a long press.
- Choose which buttons are on the reader's bottom toolbar and in what order; the rest are under More. Set it up from More or under Settings → Reading.
- Reverse the order of chapters, bookmarks or highlights with a button beside their search field.
- Auto-scroll for scrolled pages, at ten speeds. Touch the page to pause; the place is saved as it goes.
- Reader controls: choose what each of nine tap zones does, or pick a ready-made layout.
- Give swipe up, swipe down, each volume key and a long press on the status bar an action, such as bookmarking, contents or day and night.
- A status bar under the page, off by default: chapter, page in the chapter, percent, clock and battery, each optional.
- Brightness for the reader alone, with an optional swipe up or down the left edge, and a warmth filter.
- Choose your own text and page colors, with sliders or a hex value, and a warning when they are hard to read.
- Looks: save your colors, font, size, spacing and margins under a name, and switch with one tap. Four come with the app. Saved looks and your colors are included in backups.
- Finer control of the page: line, letter and paragraph spacing, first-line indent, font weight, hyphenation, and separate side and top and bottom margins. Scroll to a value or type it.
- Reset each group of settings by itself.

### Changed

- The reader's toolbar is docked in the bottom panel instead of floating above it.
- Tablets and other wide windows have a navigation rail in place of the drawer, which leaves more room for books and their details, and two panes start at narrower widths. The rail also holds the button that adds books, on all four of its screens.
- On wide windows the Notebook shows the open book like an annotated page: passages set in serif with their pen, notes in the margin, and buttons to carry on reading and export.
- On wide windows Settings says under each category how it is set, and Reading starts with a sample page in your page theme, font and layout.
- On wide windows, Display settings, the highlight panel and the library filter open at the side, History's sort is a menu, and the reader's slider and toolbar share one row.
- Wide windows make better use of their width: larger covers, two columns in the lists and in History, the open book marked in the library, Settings' own screens beside its categories, and narrower text in the license.
- The tap zone and volume key switches in Settings are now on the Reader controls screen; what you had set is kept.
- Bookmark and Search moved from the top of the reader to the bottom toolbar.
- Display settings are in three tabs: Theme, Text and Layout.
- The small percentage in the corner of the page is gone. Turn on the status bar to keep progress in view.
- The Compact, Normal and Relaxed choices for line spacing and margins are now numbers. What you had picked is kept, including from older backups.

### Fixed

- The reader shows the right chapter title in books that keep several chapters in one file.
- Searching a book no longer finds the styling the app adds to keep pictures from being inverted at night.

## [1.2] - 2026-12-20

### Added

- Edit a book's details: title, subtitle, authors, publisher, series and its position, language, publication date, ISBN, translator, editor, illustrator, description and tags. Your changes are kept apart from the file, so a rescan never undoes them, and any field, or all of them, can be restored.
- Books now show more of what they declare: subtitle, ISBN, publication date, translator, editor and illustrator.
- Change a book's cover from your device, Open Library, Apple Books or a link, restore the book's own, and save a cover image from the full-screen viewer. Looking a cover up sends only the ISBN, or the title and author, to the provider you pick. This adds the Internet permission, which is used for nothing else.
- Sort the library either way: ascending or descending for every sort, with the usual direction first.
- Sort the history by last read, title, author or progress, either way, in a sheet like the library's. The choice is remembered and backed up.
- A "Continue reading shelf" setting, off by default: books you have started in a carousel above your library.
- Pull the library down to look for new books in your watched folders.
- Progress while adding books shows in the Library app bar, so the books no longer move.
- Backups now include your edits, sort choices and the new setting.

### Changed

- Bookmarks is now the Notebook, with tabs for Bookmarks, Highlights and Notes, and a search that can look in any of them.
- The history's search looks and works like the library's, and the history can be sorted.
- Library search looks in titles and authors only, without field chips.
- Remove is in the menu for selected books, and Book details has Favorite, Edit and Remove in that order.
- After a crash, the report opens on a full screen with Copy and Save to file, instead of a small dialog.
- A springier feel: buttons change shape as you press them, empty screens have a shaped badge, History, Notebook and Settings have a large title that folds away as you scroll, and the progress line wavers while you are reading a book.

### Fixed

- The app no longer closes when you choose Select all in the Library with one book selected.

## [1.1] - 2026-12-18

### Added

- Automatic backups: your library is saved to a folder you choose, daily, weekly or monthly, keeping the newest 3, 5, 10 or 20.
- Group the library by author, publisher, series or tags, or show only one author, publisher, series or tag, from the Library Filter sheet. Series and tags are read from your books, which are checked again once in the background.
- A button while reading that rotates the screen, even with auto-rotate off.
- A "Support the developer" link in Settings.

### Changed

- The actions for selected books are in the top bar, which now shows how many are selected, with Book details there while one book is selected.
- The About section is in a new order.
- The back to top button has its own color, and "Clear filters" is a proper button.

## [1.0] - 2026-12-12

First release of Spinebound.

### Added

- App foundation with an empty library screen.
- Spinebound's own blue theme in light and dark, with wallpaper colors as an option on Android 12 and later.
- A launcher icon, with a themed version for Android 13 and later.
- Android backup of your library, places, bookmarks and settings.
- Licenses of the included libraries and fonts, on the License screen.
- Illustrations and maps keep their own colors on night pages.
- After a crash, a report you can view, copy or export. Nothing is sent automatically.
- Library search starts empty and lists books only once you type, and lets you choose where to look: title, author, publisher, language or description.
- A button while reading that opens the book's details.
- A loading indicator while a book's first page is being laid out.
- Books with a very long chapter open in scrolling mode, with a note, instead of taking minutes to appear. Paginated can still be chosen while reading.
- A "Library Filter" sheet from the top bar, with status filters, the sort and the layout, all remembered.
- Favorites and 1 to 5 star ratings: set them on a book's page or for several books at once; favorites show a heart, and the library can filter by favorites and sort by rating.
- Select books to set their reading status (Auto, Not started, Reading, Finished; Auto follows how far each is read), rate them, favorite them or select them all.
- A navigation drawer: Library, Bookmarks, History and Settings. Bookmarks lists your books with their bookmark counts, then each book's bookmarks, with sorting and search, and opens the book at that page; History lists what you read, by day.
- Highlight text while reading in four colors, add a note, and find everything again in the reader's Highlights tab and on the Bookmarks page.
- A search field in the reader's Chapters and Bookmarks sheet.
- Filter the Bookmarks page by bookmarks, highlights and notes.
- Share a highlighted passage with its book and your note.
- Strikethrough and squiggly lines, and a highlight sheet that shows the passage as it looks on the page, with its actions always above the keyboard.
- Underline passages as well as highlighting them; the next one uses the style and color you picked last.
- A note icon in the margin beside highlights that have a note.
- Export a book's highlights and notes as Markdown, to share or save.
- Highlights of repeated sentences are drawn where you selected them.
- Books open faster: big books in half the time, and the book you just left in a fraction of it.
- Remove a book from its details while reading it.
- Smoother page changes from the drawer: the drawer closes, then the old screen fades out and the new one fades in.
- Search the history by title or author.
- A baseline profile and benchmarks, and the library, bookmarks and history lists are worked out off the main thread.
- Tapping a book opens it to read; its details are one tap away from the selection toolbar.
- Tooltips that name icon buttons on long press.
- Two more ways to see your library: a covers-only grid (three columns on a phone) and a detailed list.
- Tap a book's cover on its details page to view it full screen, with pinch and double-tap zoom.
- An optional note when bookmarking a page, shown in the bookmarks list.
- Export your library (settings, books, places, bookmarks) to a file, and import it again, on this or another device.
- Adding a large folder is faster, and no longer slows down as the library grows.
- Add EPUB files or whole folders. Books are read where they are, and watched folders are checked for changes
  when you open the app.
- Grid and list views, sorting, and search by title or author.
- Book details, marking books as finished, and removing books with Undo.
- Authors exclude illustrators and translators, and covers a book fails to declare are still shown.
- Display settings while reading: Auto, Day, Sepia and Night pages, font and size, spacing, margins,
  alignment, scrolling, and two pages in wide landscape. A toolbar button switches between day and night.
- Rounded, outlined Material Symbols icons throughout, filled only where something is selected.
- Bookmarks: mark a page while reading, list them beside the contents, swipe to delete with Undo, and open
  them from Book details.
- Search inside a book: results by chapter as they are found, with the match marked in the list and on the page.
- Settings: theme, contrast, page theme, font and layout, reading controls, a rescan button, how missing books
  are shown, and the license.
- Watched folders: see and add folders, and stop watching one while keeping or removing its books.
- Reading EPUB books page by page, with tap zones, a position slider, the table of contents and a way to jump
  back. Your place is saved.
- Books whose files have disappeared are marked as missing and can be located again.
- On large screens, book details open beside the library, and settings show categories beside their options.
- Screen reader support while reading: the controls stay on screen, with buttons to turn pages. Better
  headings and labels throughout, a more legible reading percentage, and layouts that hold up at large font sizes.
