# Performance

How the app is measured, and what the numbers were. The measurements are Macrobenchmark runs of a release-like
build (`benchmarkRelease`: minified, debug-signed, profileable) from the test-only `:baselineprofile` module.

## Setup

- Device: Samsung Galaxy A56 (SM-A566B), Android 17, plugged in, screen on, no other app in the foreground.
- Library: 100 small EPUBs (a folder of generated test books, six short chapters each, no cover art), grid layout.
- Each result is the median of 8 iterations. Cold start is `timeToInitialDisplayMs`; the others are frame times over
  the whole journey: a fling down and up the library, and Library → Bookmarks → History → Settings → Library through
  the drawer. `Frame CPU` is `frameDurationCpuMs`, `Overrun` is `frameOverrunMs` (negative is early; above 0 is a
  missed frame deadline).
- "No profile" compiles the app without the baseline profile; "With profile" installs the committed profile.

## Results

| Journey | Metric | No profile | With profile |
|---|---|---|---|
| Cold start | Time to first screen (median) | 220 ms | 214 ms |
| Library fling | Frame CPU P50 / P90 / P99 | 4.4 / 5.9 / 11.9 ms | 4.4 / 5.9 / 11.4 ms |
| Library fling | Overrun P99 | 7.3 ms | 6.1 ms |
| Drawer navigation | Frame CPU P50 / P90 / P99 | 3.9 / 5.2 / 14.6 ms | 3.9 / 5.7 / 16.4 ms |
| Drawer navigation | Overrun P99 | 20.6 ms | 15.9 ms |

What it says: with 100 books the app already starts in about a fifth of a second and scrolls with a median frame of
4.4 ms, well inside a 16.7 ms (60 Hz) budget. The baseline profile helps a little at the 99th percentile and not at
all in the median; differences of a millisecond or two are within the run-to-run spread, so they are not claimed as
gains. The one place with visible tail jank is the drawer journey (P99 overrun around 16 to 21 ms, a single missed
frame in about a hundred), which is the drawer animating while a screen is composed for the first time.

The measurements were taken after the first round of fixes below, so there is no "before" for those.

### Drawer transitions

The drawer's screens used the navigation library's default 700 ms crossfade, with the drawer closing at the same
time. Two changes were measured on the drawer journey (Library → Bookmarks → History → Settings → Library):

| Variant | Frames | Frame CPU P99 | Overrun P99 (no profile / with profile) |
|---|---|---|---|
| Default 700 ms crossfade, drawer and page together | 316 | 14.6 ms | 20.6 / 15.9 ms |
| Fade through, drawer and page together | 214 | 18.6 ms | 35.8 / 23.6 ms |
| Fade through, page after the drawer has closed (kept) | 269 | 17.3 ms | 15.3 / 16.1 ms |

Percentiles are over fewer frames when the transitions are short, so one expensive frame (the first composition of
a screen) weighs more; the numbers are not a like-for-like speed measure. The result is the point: starting the page
change while the drawer is still sliding away stacked the screen's first composition on the drawer's animation (the
worst variant), and waiting for the drawer to close puts it back at the old level while removing the 700 ms of two
screens being drawn at once.

## Opening a book

Time from asking for a book until its first page is on screen, in milliseconds, median of 5 runs on the phone above.
The books are written by `baselineprofile/make_open_books.py`: **small** (6 short chapters), **novel** (40 chapters),
**big** (300 chapters and 12 pictures, 10 MB) and **long chapter** (one 900 KB file). **Cold** is the first book of a
fresh process; **reopen** is the book that was just left.

| Book | Cold before | Cold after | Reopen before | Reopen after |
|---|---|---|---|---|
| Small | 610 | 454 | 327 | 242 |
| Novel | 651 | 468 | 394 | 231 |
| Big | 1646 | 761 | 1333 | 279 |
| Long chapter | 1048 | 949 | 847 | 723 |

"Before" is the app with the old baseline profile. Of the "after" figures, the long chapter row and the reopening of
the small and big books were measured before the profile was regenerated, so they are a little high if anything.
Differences under about 40 ms are within the spread between runs.

Where the time went on the big book, cold, before: checking for a very long chapter 658, first page 472, counting
positions 215, opening the EPUB 162, rewriting pages 138 (inside other stages), contents 80.

What was changed:

- **Pages were set up twice.** Readium 3.4.0 runs the callback that sets a publication up twice per opening, so
  every page got the night-mode picture fix added twice.
- **The long-chapter check read every chapter.** A page that is altered as it is read only knows its size after all of
  it has been read, so asking for sizes rewrote every file in the book. Sizes are now asked of the files as stored,
  which is read from the archive's index (658 to about 8 ms on the big book).
- **Positions are counted while the contents are read.**
- **The book just left stays open for a minute**, with what was worked out about it, unless another book is opened or
  memory runs short. Reopening skips the EPUB and everything read from it.
- **The web engine is loaded while the library is idle**, instead of as part of the first book (first page about 400
  to 310 ms on a cold open).
- **The baseline profile covers opening and reading a book**, about a tenth off small and normal books.

Looked at and left alone:

- **Opening at a saved place** is no slower to the first page. The check that the right page is shown goes on for 1.3
  to 1.8 seconds afterwards; the page is visible and usable meanwhile.
- **Opening the EPUB** (100 to 165 ms) is inside Readium.
- **A very long chapter** spends its time being laid out by the web engine.

## Importing

Time to add 32 light novels (about 560 MB, covers of about 1.2 MB each) on the phone above, release-like build.

| | All books | First books on screen |
|---|---|---|
| One book at a time, written in groups of 25 | 11.6 to 13.2 s | 9 to 11 s |
| Four read at once, the first 4 written early | 2.1 s | 0.2 to 0.3 s |

Where a book's time went, one at a time (about 0.4 s): cover 175 ms, opening the EPUB 160 ms, author roles 40 ms,
the database next to nothing.

- **Books are read four at a time** and still added one by one in order, so duplicates are found as before. Picked
  files now go through the same batches as folder scans.
- **Sampled cover decoding was tried and left out**: most of the cover's time is reading the picture, not decoding it.

## What was changed (library and navigation)

- Sorting, filtering, searching and grouping for Library, Bookmarks and History run off the main thread
  (`flowOn(Default)`), so a large library cannot stall a frame.
- The domain models are marked stable for the Compose compiler (`app/compose_stability.conf`): they hold Readium's
  `Locator`, which Compose could not tell was immutable, so every library update recomposed every visible book.
- A baseline profile (`app/src/release/generated/baselineProfiles/`) covering startup, scrolling the library and
  moving through the drawer.

## Looked at and left alone

- **Covers.** Stored at up to 400×600 as JPEG (quality 85) and decoded by Coil at the size they are shown, with its
  default memory cache. Nothing to fix without a measured problem; WebP would only be worth it if it saved a quarter
  of the size at no visible loss.
- **Rescan on return to the app.** A folder scan runs in WorkManager, off the main thread, each time the app comes
  back to the foreground. Throttling it would delay new files showing up, so it stays until it shows in a trace.
- The **drawer** itself: no measurement points to a cost worth a change yet.

## Running it

Everything runs on a physical device or an emulator you pick, never by accident on the one that holds your library:

1. Build and install the app that is measured: `./gradlew :app:assembleBenchmarkRelease`, then install
   `app/build/outputs/apk/benchmarkRelease/app-benchmarkRelease.apk` (it uses the release application id, so it does not
   touch a debug install, but it replaces a release one). Add a folder of books through the app once.
2. Install `:baselineprofile:assembleBenchmarkRelease` and run the `Benchmarks` class with
   `adb -s <device> shell am instrument -w -e class com.mowtiie.spinebound.baselineprofile.Benchmarks -e targetAppId com.mowtiie.spinebound com.mowtiie.spinebound.baselineprofile/androidx.test.runner.AndroidJUnitRunner`.
   A whole class takes longer than ten minutes, so run it test by test.
3. For the open-book benchmarks (`OpenBookBenchmarks`, run the same way), first write the test books with
   `python baselineprofile/make_open_books.py <folder>`, copy them to a folder on the device and add that folder in
   the app. The stages come from the sections traced in `core/Tracing.kt`.
4. To regenerate the profile (with those books in the library, so that reading is covered): `ANDROID_SERIAL=<device> ./gradlew :app:generateReleaseBaselineProfile`. Gradle
   uninstalls the app from that device afterwards, so the library has to be added again.
