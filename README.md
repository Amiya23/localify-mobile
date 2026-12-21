# Localify

Offline music player for Android. Your audio stays on the device: the app has no
`INTERNET` permission, no account, no sync, no analytics.

## What works

- **Library** — folder import through the Storage Access Framework, device-wide
  MediaStore scan, sort by recent/title/artist, search with results grouped into
  songs, artists, albums and playlists, plus recent searches. Browse by artist and by
  album.
- **Playback** — background playback in a foreground service, media notification with
  lock-screen controls, Bluetooth/headset control, queue with drag-to-reorder/remove,
  shuffle/repeat, sleep timer, resume-where-you-left-off after a restart.
- **Playlists** — create, rename, delete, add songs one at a time or in bulk, move up/down,
  export, per-folder auto-playlists that survive rescans.
- **Favorites** and **recently played**.

## What is not implemented

The product documents in this repository (`PRD.md`, `DESIGN.md`) describe a wider product
than the code. Notably absent: Spotify playlist import and its match/review flow, a
settings screen, drag-to-reorder inside playlists (the queue has it), and UI motion.
Treat the docs as product direction, not as a description of the build.

## Build

Requirements: Android SDK with platform 35 and build-tools; Gradle wrapper included. The
Gradle daemon runs on JDK 21 (`gradle/gradle-daemon-jvm.properties`; Gradle can download it
through the foojay toolchain resolver if it is missing). The app itself compiles to Java 17.

On Windows use `gradlew.bat` instead of `./gradlew`.

```
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

Release builds are minified and resource-shrunk. Signing is read from `local.properties`:

```
localify.keystore.path=/absolute/path/to/release.jks
localify.keystore.storePassword=...
localify.keystore.keyAlias=...
localify.keystore.keyPassword=...
```

`local.properties` is git-ignored. Without those four keys `assembleRelease` still runs
but emits an unsigned APK and logs a warning — it is not shippable.

## Test

```
./gradlew :app:testDebugUnitTest        # 203 pure-logic tests
./gradlew :app:lintDebug                # must stay at 0 errors
./gradlew :app:connectedAndroidTest     # 14 instrumented tests (Room DAO), needs a device
```

## Data

Room database version 10, exported schemas (versions 7–10) in `app/schemas`. Audio is referenced by URI and
is never copied. Artwork is extracted to app storage. `android:allowBackup` is enabled, so
the library index (paths, titles, play counts, favorites, playlists) is included in the
system cloud backup; delete songs from the device before doing the same with your backup
provider if that matters to you.
