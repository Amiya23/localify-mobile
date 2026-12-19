# Localify

Offline music player for Android. Your audio stays on the device: the app has no
`INTERNET` permission, no account, no sync, no analytics.

## What works

- **Library** — folder import through the Storage Access Framework, device-wide
  MediaStore scan, sort by recent/title/artist, search.
- **Playback** — background playback in a foreground service, media notification with
  lock-screen controls, Bluetooth/headset control, queue with reorder/remove,
  shuffle/repeat, sleep timer, resume-where-you-left-off after a restart.
- **Playlists** — create, rename, delete, add songs, move up/down, per-folder
  auto-playlists that survive rescans.
- **Favorites** and **recently played**.

## What is not implemented

The product documents in this repository (`PRD.md`, `DESIGN.md`) describe a wider product
than the code. Notably absent: Spotify playlist import and its match/review flow, a
settings screen, grouped search results, an artists/albums browse screen, drag-to-reorder,
and UI motion. Treat the docs as product direction, not as a description of the build.

## Build

Requirements: JDK 17, Android SDK with platform 35 and build-tools, Gradle wrapper included.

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
./gradlew :app:testDebugUnitTest        # 128 pure-logic tests
./gradlew :app:lintDebug                # must stay at 0 errors
./gradlew :app:connectedAndroidTest     # instrumented Room test, needs a device
```

## Data

Room database version 9, exported schemas in `app/schemas`. Audio is referenced by URI and
is never copied. Artwork is extracted to app storage. `android:allowBackup` is enabled, so
the library index (paths, titles, play counts, favorites, playlists) is included in the
system cloud backup; delete songs from the device before doing the same with your backup
provider if that matters to you.
