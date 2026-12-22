# Spinebound 1.3: reader personalization

## Context
Spinebound's reader offers few choices (four themes, size, three fonts, spacing/margin presets). The user shared Moon+ Reader's option screens and picked what to bring over, so 1.3 makes the reader much more personal without copying Moon+'s clutter.

**In:** colors and saved looks, fine typography, mini status bar, brightness and warmth, custom tap zones, gestures and volume keys, auto-scroll.
**Out:** bundled/imported fonts, time-left estimate, orientation/status-bar options, reading ruler, break reminder, footnote pop-ups, page animations, background images, shake/tilt/hardware key mapping, TTS, sync.

## Design choices (from the prototype, `docs/prototype-1.3.html`)
- Theme tab: page colors and saved looks in two rows; the color editor is inside the sheet. Built-in looks cannot be renamed, changed or deleted.
- Status bar: fixed places (chapter left, page and percent middle, clock and battery right), a chip per item.
- Tap zones: a grid on the Reader controls screen with the presets (Thirds, One hand, Forward, Off) below it.
- Auto-scroll: a floating toolbar (close, slower, speed, faster) with a separate play/pause button.
- Spacing, indent, weight, margins and speed are M3 scroll fields; size, brightness and warmth are sliders.

## Where settings live
- **Display sheet** (`ui/reader/DisplaySettingsSheet.kt`, split into one file per tab): tabs **Theme** (themes, custom colors, saved looks, brightness, warmth), **Text** (size, font, weight, spacing, alignment, hyphenation, publisher styles), **Layout** (margins, paged/scroll, status bar). The page stays visible while adjusting.
- **New screen "Reader controls"** (`/new-screen`, linked from Settings and the sheet's Layout tab): tap zones, swipes, volume keys, status bar long-press, edge swipe for brightness, auto-scroll speed. The existing tap zone and volume key switches move here.

## Branch and order
Work on `release/1.3`. Each milestone starts by updating `docs/SPEC.md`, ends with tests, ktlint, a spec review, a `CHANGELOG.md` Unreleased entry and its own commit.

### 1. Sheet tabs and fine typography
- `ReaderSettings`: replace the `SpacingPreset` line spacing and margins with numbers; add top/bottom margin, paragraph spacing, first-line indent, letter spacing, hyphenation, font weight. Scroll fields and a reset per group. Done.
- `ReaderPreferencesRepository`: read the old enum keys when the new ones are absent (line 1.2/1.4/1.8, margins 0.5/1/2), so nobody's look changes on update. Add new keys to `ALL_KEYS`.
- `ReaderAppearance` + `ReaderHostFragment.preferences()`: map to `EpubPreferences`. Paragraph spacing, indent, letter spacing and hyphenation need publisher styles off: reuse `changeIgnoredByPublisherStyles` and its notice. Font weight does not.
- Left/right margin is one value in Readium. Top/bottom is our own padding (`PAGE_MARGIN` in `ReaderScreen.kt`); changing it resizes the page, so it must go through `restyle`/`settle` to keep the place.

### 2. Colors and saved looks
- `ReaderTheme.CUSTOM` with text and background color, sent as `textColor`/`backgroundColor`. Base Readium theme is Dark or Light by background luminance, so night picture handling (`PictureColors.kt`) keeps working.
- Replace the fixed `DAY_PAGE`/`SEPIA_PAGE`/`NIGHT_PAGE` uses (margins, faint progress, note tint) with colors carried by `ReaderAppearance`.
- Color editor in the sheet: preset swatches, hue/saturation/brightness sliders and a hex field. Warn, but allow, below 4.5:1 contrast.
- Saved looks: a name plus colors, font, size, weight, spacing and margins. Apply, rename, delete. Stored as JSON in DataStore, so no Room migration. A few built-in looks. "Reset" keeps saved looks. Done.

### 3. Status bar, brightness, warmth
- Status bar: off by default, at the bottom, in its own reserved strip so it never covers text. Toggles for chapter title, page in chapter (`PageMetrics`), percent, clock (system 12/24h) and battery (`ACTION_BATTERY_CHANGED`, no permission). Replaces the faint percent when on.
- Brightness: "System" or a slider, applied to the reader's window and restored on leaving. Optional left-edge vertical swipe, handled in `DragWatchingLayout`.
- Warmth: a translucent amber layer over the reader that does not take touches. Done.

### 4. Tap zones, gestures, keys
- One `ReaderAction` enum: previous/next page, show controls, bookmark, contents, search, display settings, day/night, auto-scroll, nothing.
- Tap zones: 3×3 grid editor with a few presets. The centre is fixed to "show controls" so it can't be lost. Default equals today's thirds; previous/next still mirror for right-to-left. Extend `tapAction` (`TapAction.kt`) and `onPageTapped` with `y`.
- Swipe up and swipe down (paged mode only; left/right stay page turns), detected in `DragWatchingLayout`, never while text is selected.
- Volume up/down each take an action (`VolumeKeyHost`); in scroll mode page actions leave the keys as volume.
- Status bar long-press: left, middle, right.
- Settings live in `AppSettings`/`AppPreferencesRepository` beside `tapZonesEnabled` and `volumeKeysTurnPages`. Done; auto-scroll as an action comes with milestone 5.

### 5. Auto-scroll
- **Spike first:** confirm a `requestAnimationFrame` scroll through `evaluateJavascript` is smooth and updates Readium's `currentLocator`, including moving on at a chapter end. If it doesn't, stop and tell the user. Spike run 2026-12-22 on the emulator: the scroll is smooth and `goForward` moves on at a file's end, but `currentLocator` only updates when the scroll pauses for more than about 100ms (200ms every 3s worked). Decided: rest the scroll for 0.15s every 5s, so Readium keeps tracking the place. Done. Check how the rest feels on a phone.
- Scroll mode only. Started from a toolbar button or an assigned action (which in paged mode explains it needs scroll mode). Speed adjustable while running. Stops on touch, controls, leaving the app; keeps the screen on; hidden with a screen reader. Marks the place as the reader's so it is saved.

### 6. Feedback: toolbar
Pinned buttons (1 to 5) with a More menu and a Toolbar screen; Bookmark and Search moved from the top bar; speed field centered; "Reset to defaults" set apart. Done.

## Backup
Add the new settings and saved looks as nullable fields in `data/backup/LibraryBackup.kt` and `BackupRepository.kt` (`toBackup`/`applyTo`). Format stays version 1 (`ignoreUnknownKeys` is on). Old files still import their presets; ranges and colors from a file are checked. Brightness is not backed up (it depends on the device).

## Verification
- Unit tests: preset-to-number migration, `readerAppearance` mapping, contrast check, tap zone grid including right-to-left, action dispatch in `ReaderViewModel`, backup round trip and old-file import.
- `./gradlew ktlintCheck :app:testDebugUnitTest :app:assembleDebug` per milestone.
- On `emulator-5554` only (never `connectedAndroidTest` with the phone attached): a reflowable, a fixed-layout and a right-to-left book; position kept after margin and typography changes and rotation; TalkBack on; 200% font; wide window.

### 7. Feedback: status bar
No percentage on the page when the status bar is off; checkbox rows with a preview instead of chips. Done.

### 8. Feedback: order in the contents sheet
A button beside each tab's search field lists it last to first. Done.

### 9. Feedback: tablet and wide screens
Navigation rail and fixed panes; then side sheets, screen layouts, keyboard and mouse. Done: rail, panes, side sheets, screen layouts, keyboard and mouse.
