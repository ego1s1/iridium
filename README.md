<div align="center">

# Iridium

### An EPUB reader that reads your files in place

EPUB reading for Android phones and tablets, built with Kotlin and Jetpack Compose. It needs no account. Your books and reading data stay on your device.

[![License: Apache-2.0](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)

</div>

The app is at version 0.1.7 and is still alpha software. The core reader, library, and search work.

## Screenshots

<p align="center">
  <img src="showcase/aso/out/feature-graphic/01.png" width="720" alt="Your EPUBs, organized in place">
</p>

<p align="center">
  <img src="showcase/aso/out/play-phone/01.png" width="235" alt="Iridium library with book covers">
  <img src="showcase/aso/out/play-phone/02.png" width="235" alt="Reader page in sepia with large serif text">
  <img src="showcase/aso/out/play-phone/03.png" width="235" alt="Reading theme picker listing light, sepia, grey, dark and pitch black">
  <img src="showcase/aso/out/play-phone/04.png" width="235" alt="Reader top bar with contents, theme and settings buttons">
  <img src="showcase/aso/out/play-phone/05.png" width="235" alt="Full-text search results showing the sentence around each match">
  <img src="showcase/aso/out/play-phone/06.png" width="235" alt="Library sort, filter and display options">
</p>

## Download

Grab the latest APK from [GitHub Releases](https://github.com/ego1s1/iridium/releases). It requires Android 7.0 or newer. Alpha tags are prereleases.

[<img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="80">](obtainium://app/%7B%22id%22%3A%20%22com.iridium.reader%22%2C%20%22url%22%3A%20%22https%3A%2F%2Fgithub.com%2Fego1s1%2Firidium%22%2C%20%22author%22%3A%20%22ego1s1%22%2C%20%22name%22%3A%20%22Iridium%22%7D)

## Why Iridium

* **Interface.** The app uses Jetpack Compose and Material 3 Expressive. It takes colors from your wallpaper and offers an AMOLED black option. Navigation uses a floating pill. Layouts adapt to phones and tablets.
* **Reader controls.** The reader uses paged flow, tap zones, volume-key paging, and a progress slider. Themes are light, sepia, grey, dark, and pitch black, set per book. You can adjust text size and alignment. The chrome hides automatically after five seconds.
* **Highlights and notes.** You select text and highlight it in one of six colors. You can attach a note and open it later. You can delete highlights you no longer need.
* **Full-text search.** Iridium indexes chapter text on your device. Search finds matches in titles and in chapter text. Each result shows the sentence around the match. Tap a result to open that chapter.
* **Library.** Point Iridium at a folder. Iridium adds covers and indexing for search, sort, and filter. It also adds a continue-reading shelf. It reads your files in place and never copies them.
* **Offline by default.** Progress, highlights, bookmarks, and preferences are stored on your device. Iridium works offline.

## Storage model

Iridium links folders you choose through Android Storage Access Framework and reads EPUB files in place. It never copies a book. It stores only the following on your device:

* Iridium indexes metadata, covers, and the table of contents in bounded passes, on demand. A large book uses the same memory as a small one.
* It stores cover thumbnails and reading state on your device. Reading state includes progress, highlights, notes, and bookmarks.
* Removing a book unlinks it. The original file stays where it was.

## Build it yourself

Building requires JDK 17 and the Android SDK. The native EPUB core also requires NDK 27.2 and CMake 3.22:

```bash
./gradlew :app:assemblePlayDebug     # debug APK, Play channel
./gradlew :app:assembleFossDebug     # debug APK, F-Droid channel
./gradlew test                       # unit tests (both channels)
./gradlew detekt                     # static analysis
./gradlew :app:lintPlayDebug         # Android lint, or :app:lintFossDebug
```

Both channels use the `store` product flavor. The `foss` channel includes no
Google Play Services, `com.google.api.*`, or `google-http-client` artifacts.
Drive sync and its settings rows are excluded from `foss` builds. Everything
else is identical.

CI builds, signs, and publishes releases from tags:

```bash
./scripts/new-release.sh 0.1.0   # verify, tag and push; CI publishes the release
```

The native core is optional. JVM unit tests build a host version of the same
C++ code. The tests skip when no C++ toolchain is present. The app includes a
pure-Kotlin EPUB engine as a fallback.

## Project layout

```
app/                 app shell: navigation, theming, main tabs
core/                model, database (Room), datastore, designsystem, data
epub-core/           EPUB parsing API and models, a seekable source abstraction
epub-engine/         high-performance JVM EPUB engine, central-directory ZIP and SAX
epub-native/         native C++ EPUB core (NDK) with a JVM fallback
feature/             onboarding, library, history, detail, reader, settings
```

## Contributing

Pull requests are welcome. Open an issue first for major changes.

## Disclaimer

Iridium hosts no content. It only reads EPUB files you already own.

## Credits

The app uses Kotlin, Jetpack Compose, and the [Readium Kotlin toolkit](https://github.com/readium/kotlin-toolkit) for rendering. It also uses Coil, Room, and AndroidX.

## License

Apache 2.0. See [LICENSE](LICENSE).
