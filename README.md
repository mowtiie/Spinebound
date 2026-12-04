# Spinebound

An open-source EPUB reader for Android with a Material 3 Expressive interface.

Spinebound is preparing its first release. You can build a library of your EPUB files, read them, adjust the display, keep bookmarks and search inside a book.

## Features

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

Debug builds are installed as "Spinebound Dev", beside any released copy.

## Release builds

`./gradlew :app:assembleRelease` shrinks the app with R8. To sign it, create a key once:

```sh
keytool -genkeypair -v -keystore spinebound-release.jks -alias spinebound -keyalg RSA -keysize 4096 -validity 10000
```

and describe it in `keystore.properties` at the root of the project:

```properties
storeFile=spinebound-release.jks
storePassword=your-password
keyAlias=spinebound
keyPassword=your-password
```

The two passwords are the same: the kind of keystore `keytool` creates has only one.

Each release build also saves its R8 mapping file in `release/`, which you need to read
[crash reports](docs/CRASH_REPORTS.md) from that build.

Both files are ignored by git. Keep a copy of them somewhere safe: an installed app can only be updated by a
build signed with the same key. Use forward slashes if `storeFile` is a full path. Without
`keystore.properties` the release APK is built unsigned.

## License

Spinebound is free software, released under the [GNU General Public License v3.0](LICENSE).

Icons are [Material Symbols](https://github.com/google/material-design-icons) by Google, licensed under the Apache License 2.0.

The other libraries and fonts it includes are listed in
[THIRD_PARTY_NOTICES.txt](app/src/main/assets/THIRD_PARTY_NOTICES.txt).
