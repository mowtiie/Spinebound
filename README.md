<div align="center">

<img src="metadata/en-US/images/icon.png" alt="Spinebound icon" width="160" height="160">

# Spinebound

**A quiet place to read your EPUB books.**

Spinebound is a free, open-source EPUB reader for Android with a Material 3 Expressive interface. It works offline, and your books and your reading stay on your device. The only things that go online are the optional cover lookups in the book editor, and only when you ask: "From Open Library" and "From Apple Books" send the book's ISBN, or its title and author, to that service, and "From link" fetches the address you type. Read aloud uses your device's speech engine, which may go online for voices marked "Needs internet".

![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)

</div>

## Features

* **Your files stay put:** add single books or whole folders. Books are read where they are, never copied, and watched folders are checked for new ones.
* **Library your way:** grid, covers-only or detailed list, with sorting either way, filtering, grouping by author, publisher, series or tags, and search. An optional shelf above it carries on the books you are reading.
* **Your details, your covers:** correct a book's title, authors, series, ISBN and more, and change its cover from your device, Open Library, Apple Books or a link. Edits are kept apart from the file, so a rescan never undoes them.
* **Comfortable reading:** paginated or scrolling, a table of contents, your place saved in every book, two pages side by side in wide landscape, and auto-scroll for scrolled pages.
* **Read aloud:** listen with your device's text-to-speech, also with the screen off. The sentence is marked and the page follows, with speed, pitch, voice and a sleep timer.
* **Controls your way:** choose what the tap zones, swipes, volume keys and a long press on the status bar do, and which buttons are on the reader's toolbar and in what order.
* **Page themes and typography:** Auto, Day, Sepia and Night pages or your own colors, with control over font, size, weight, line, letter and paragraph spacing, indent, margins, hyphenation and alignment. Save a combination as a look and switch with one tap.
* **Easy on the eyes:** brightness for the reader alone, a warmth filter, and an optional status bar with the chapter, page, percent, clock and battery.
* **Highlights and notes:** highlight, underline or strike through passages in four colors, add notes, share a passage, and export a book's highlights as Markdown.
* **Notebook:** bookmarks, highlights and the notes on them in one place, in tabs, with a search of their own.
* **In-book search:** results by chapter, with the match marked on the page.
* **Favorites and ratings:** mark favorites, give 1 to 5 stars and track what you've finished.
* **History:** see what you read, day by day, with search and sorting.
* **Backup:** export your library, places, bookmarks, settings and saved looks to a file and import them again, by hand or with automatic backups to a folder you choose.
* **Made for tablets too:** a navigation rail, a list and its details side by side, a Notebook that reads like an annotated page, and keyboard and mouse support.
* **Accessibility:** screen reader support while reading.
* **Themes and privacy:** light and dark, three contrast levels and optional dynamic color. Lock the app with your fingerprint, face or screen lock, and block screenshots. Crash reports are never sent automatically.

## Screenshots

### Phone

<p align="center">
  <a href="metadata/en-US/images/phoneScreenshots/screenshot-1.jpg"><img width="200" alt="Your library" src="metadata/en-US/images/phoneScreenshots/screenshot-1.jpg"></a>
  <a href="metadata/en-US/images/phoneScreenshots/screenshot-2.jpg"><img width="200" alt="Reading a book" src="metadata/en-US/images/phoneScreenshots/screenshot-2.jpg"></a>
  <a href="metadata/en-US/images/phoneScreenshots/screenshot-3.jpg"><img width="200" alt="Highlighting a passage" src="metadata/en-US/images/phoneScreenshots/screenshot-3.jpg"></a>
  <a href="metadata/en-US/images/phoneScreenshots/screenshot-4.jpg"><img width="200" alt="The Notebook" src="metadata/en-US/images/phoneScreenshots/screenshot-4.jpg"></a>
</p>

<p align="center">
  <a href="metadata/en-US/images/phoneScreenshots/screenshot-5.jpg"><img width="200" alt="Book details" src="metadata/en-US/images/phoneScreenshots/screenshot-5.jpg"></a>
  <a href="metadata/en-US/images/phoneScreenshots/screenshot-6.jpg"><img width="200" alt="Editing a book's details and changing its cover" src="metadata/en-US/images/phoneScreenshots/screenshot-6.jpg"></a>
  <a href="metadata/en-US/images/phoneScreenshots/screenshot-7.jpg"><img width="200" alt="Dark theme" src="metadata/en-US/images/phoneScreenshots/screenshot-7.jpg"></a>
  <a href="metadata/en-US/images/phoneScreenshots/screenshot-8.jpg"><img width="200" alt="The continue reading shelf" src="metadata/en-US/images/phoneScreenshots/screenshot-8.jpg"></a>
</p>

### Tablet

<p align="center">
  <a href="metadata/en-US/images/tenInchScreenshots/screenshot-1.jpg"><img width="400" alt="A tablet library with book details beside it" src="metadata/en-US/images/tenInchScreenshots/screenshot-1.jpg"></a>
  <a href="metadata/en-US/images/tenInchScreenshots/screenshot-2.jpg"><img width="400" alt="Two pages side by side on a tablet" src="metadata/en-US/images/tenInchScreenshots/screenshot-2.jpg"></a>
</p>

<p align="center">
  <a href="metadata/en-US/images/tenInchScreenshots/screenshot-3.jpg"><img width="400" alt="The Notebook on a tablet, with notes in the margin" src="metadata/en-US/images/tenInchScreenshots/screenshot-3.jpg"></a>
  <a href="metadata/en-US/images/tenInchScreenshots/screenshot-4.jpg"><img width="400" alt="Display settings at the side of the page" src="metadata/en-US/images/tenInchScreenshots/screenshot-4.jpg"></a>
</p>

## Getting started

You need Android 10 or later. Spinebound reads EPUB files; there's no account to create and no server to set up.

1. Tap the add button in the library, or in the navigation rail on a tablet.
2. Choose **Files** to add single books, or **Folder** to add everything in a folder and keep watching it.
3. Tap a book to start reading.

To build the app yourself, see [docs/BUILDING.md](docs/BUILDING.md).

## Download

Download the latest `.apk` from the [Releases](https://github.com/mowtiie/Spinebound/releases) page. Each release also has a `.asc` signature file, so you can check that the APK is the one the developer published.

## License

This project is licensed under the GNU General Public License v3.0. See the [LICENSE](LICENSE) file for details.

Icons are [Material Symbols](https://github.com/google/material-design-icons) by Google, licensed under the Apache License 2.0. The other libraries and fonts it includes are listed in [THIRD_PARTY_NOTICES.txt](app/src/main/assets/THIRD_PARTY_NOTICES.txt).
