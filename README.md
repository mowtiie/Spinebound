# Spinebound

An open-source EPUB reader for Android with a Material 3 Expressive interface.

Spinebound is in early development: you can build a library of your EPUB files, read them, adjust the display, keep bookmarks and search inside a book.
The settings and watched folders screens aren't implemented yet.

## Planned for v1.0

- **Library:** add single files or watched folders, grid or list, sorting and search. Books are read where they are, never copied.
- **Reader:** paginated or scrolling reading, table of contents, and your position saved per book.
- **Customization:** Auto, Day, Sepia and Night page themes, font, size, spacing, margins and alignment.
- **Bookmarks:** save, browse and jump back to places in a book.
- **In-book search**

EPUB is the only format in v1.0. The full plan is in [docs/SPEC.md](docs/SPEC.md).

## Building

You need JDK 17 or newer and the Android SDK with platform 37.1. The app runs on Android 10 (API 29) and later.

```sh
./gradlew :app:assembleDebug        # debug APK in app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest    # unit tests
./gradlew ktlintCheck               # lint; ktlintFormat fixes most findings
```

## License

Spinebound is free software, released under the [GNU General Public License v3.0](LICENSE).

Icons are [Material Symbols](https://github.com/google/material-design-icons) by Google, licensed under the Apache License 2.0.
