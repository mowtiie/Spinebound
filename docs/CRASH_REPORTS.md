# Crash reports

When Spinebound crashes it saves a plain-text report in its private storage. The next time it opens, it offers
to show, copy or export the report, or to dismiss it. Nothing is sent anywhere.

A report holds the time, app version, device model, Android version, thread and stack trace. Error messages that
look like they name a file or path are removed whole.

It records uncaught Java and Kotlin errors only: not native crashes, "app isn't responding" freezes or a crash of
the web view that draws book pages. If the app crashes on every start before the dialog appears, the report
cannot be reached through the app.

## Decoding a report from a release

Release builds are shrunk by R8, which renames classes and methods. The mapping file of the same build turns
the names back.

Each `./gradlew :app:assembleRelease` copies it to `release/mapping-<version>.txt`. That folder is not in git,
and building the same version again overwrites the file, so after publishing a release keep a copy somewhere
safe, for example attached to the GitHub release. A mapping file only decodes reports from its own build.

1. Save the report to a file, for example `crash.txt`.
2. Find its `Version:` line and take the mapping file of that version.
3. Run `retrace`, from the Android SDK's command-line tools (`cmdline-tools/latest/bin`):

   ```sh
   retrace release/mapping-1.0.txt crash.txt            # retrace.bat on Windows
   ```

Android Studio can do the same with **Code > Analyze Stack Trace**.
