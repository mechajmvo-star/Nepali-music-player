# Nepali Music Player

An offline-first Android music player written in Kotlin with Jetpack Compose and Media3.
It plays only audio files that are already on the phone. It needs no internet connection,
no API keys, and includes no demo songs.

## Status: please read first

The source was written in an environment without the Android SDK and without network access
to Gradle or Maven, so **it has not been compiled or run**. Every feature is implemented in
code, but the first `./gradlew assembleDebug` may report a few compile errors. Paste the
first error block back and it can be fixed quickly. Expect small issues around icon names
in `material-icons-extended`, Compose/Media3 API signatures, and Navigation transition
lambdas.

Nothing has been tested on a device. Treat the feature list below as "implemented, not yet
verified."

## Features and where they live

| Area | What it does | Main files |
|---|---|---|
| Phone music scanner | Reads every indexed audio file through MediaStore. Filters MP3, WAV, FLAC, AAC, M4A, OGG, OPUS. Fills missing title/artist/album with readable labels. Re-scans when MediaStore changes, so new downloads appear automatically. | `data/MediaScanner.kt`, `data/LibraryRepository.kt` |
| Background playback | Media3 `MediaSessionService` owns ExoPlayer. Audio focus, pause-on-unplug, wake lock, notification and lock-screen controls, Bluetooth and headset buttons, and resume after the app is closed. | `playback/PlaybackService.kt`, `playback/PlayerConnection.kt`, `playback/PlaybackStore.kt` |
| Player controls | Play/pause, next/previous (first press restarts the song), seek, shuffle, repeat off/all/one, queue (play next, add, remove, move up/down, jump), playback speed 0.75x–2x. | `playback/PlayerConnection.kt`, `ui/screens/NowPlayingScreen.kt` |
| Audio effects | Equalizer, bass boost, and a live FFT visualizer, all attached to the player's audio session. Each shows "not supported" when the device lacks it. The visualizer captures only while Now Playing is open and music is playing. | `playback/AudioEffects.kt` |
| Sleep timer | 5, 10, 15, 30, 45, 60 minutes, or when the current song ends. | `playback/SleepTimer.kt` |
| Library | Songs, Albums, Artists, Folders, Playlists. Sort by name, artist, album or date added. | `ui/screens/LibraryScreen.kt`, `ui/MusicViewModel.kt` |
| Shortcuts | Favorites, Recently played, Most played, Recently added (from your own play history). | `ui/screens/HomeScreen.kt`, `data/UserDataRepository.kt` |
| Playlists | Create, rename, delete, add songs from any song's menu, remove songs. | `ui/screens/DetailScreen.kt`, `data/MusicDatabase.kt` |
| Search | Matches title, artist, album and file name. | `ui/screens/SearchScreen.kt` |
| Lyrics | Attach a `.lrc` (timed, highlights the current line) or `.txt` file to a song through the file picker. | `util/Lyrics.kt`, `ui/screens/NowPlayingScreen.kt` |
| Share and delete | Shares the real audio file through the system share sheet. Deletes through MediaStore, after the system confirmation. | `MainActivity.kt` |
| Design | Glass panels, gradient backgrounds, palette colours taken from the cover, 3D cover flip on each new song, swipe to skip, spinning vinyl, animated mini player, light/dark/system theme, five accent colours. | `ui/theme/Theme.kt`, `ui/components/*` |

## Project structure

```
nepali-music-player/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── gradle/wrapper/gradle-wrapper.properties
└── app/
    ├── build.gradle.kts
    └── src/main/
        ├── AndroidManifest.xml
        ├── res/ (values, drawable, mipmap-anydpi-v26)
        └── java/com/nepali/musicplayer/
            ├── MusicApp.kt          Application + hand-wired AppContainer
            ├── MainActivity.kt      permissions, delete/share/lyrics launchers
            ├── data/                MediaStore scanner, library state, Room DB, prefs
            ├── playback/            PlaybackService, PlayerConnection, store, effects, sleep timer
            ├── media/               artwork loader and palette colours
            ├── util/                time formatting, LRC parser
            └── ui/                  AppRoot (navigation), view model, theme
                ├── components/      artwork, song rows, mini player, dialogs, visualizer
                └── screens/         Home, Library, Detail, Search, Now Playing, Settings, Permission
```

## Dependencies (app/build.gradle.kts)

- Android Gradle Plugin 8.7.3, Gradle 8.9, Kotlin 2.0.21 (with the Compose compiler plugin), KSP 2.0.21-1.0.28
- Jetpack Compose BOM 2024.09.00 (Material 3, Material icons extended)
- Media3 1.4.1 (ExoPlayer, session)
- Room 2.6.1 (favorites, playlists, play statistics, lyrics links)
- Navigation Compose 2.8.2, Lifecycle 2.8.6, Activity Compose 1.9.2
- AndroidX Palette 1.0.0 (cover colours), Guava 33.3.1-android (ListenableFuture helpers used by Media3)
- kotlinx-coroutines-android 1.8.1

No network-based SDKs or API keys are used.

## Permissions

| Permission | Why |
|---|---|
| `READ_MEDIA_AUDIO` (Android 13+) | Find audio files on the phone |
| `READ_EXTERNAL_STORAGE` (Android 10–12) | Same, on older versions |
| `POST_NOTIFICATIONS` (Android 13+) | Playback notification and lock-screen controls |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Keep playing in the background |
| `WAKE_LOCK` | Keep playback running with the screen off |
| `MODIFY_AUDIO_SETTINGS` | Equalizer, bass boost and visualizer |

## Build instructions

### Option A: Android Studio (recommended)

1. Install **Android Studio Koala (2024.1) or newer**. It bundles JDK 17 and the Android SDK.
2. Open Android Studio, choose **Open**, and select the `nepali-music-player` folder.
3. Wait for Gradle sync. If Studio reports a missing Gradle wrapper jar, open the
   **Terminal** tab in the project folder and run `gradle wrapper --gradle-version 8.9`
   (install Gradle first if needed), then sync again.
4. Install any SDK platform Studio asks for (Android 15 / API 35).
5. Menu **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
6. When the build finishes, click **locate**. The file is
   `app/build/outputs/apk/debug/app-debug.apk`.

### Option B: command line

```bash
cd nepali-music-player
./gradlew assembleDebug          # or: gradle assembleDebug, after the wrapper is created
# APK: app/build/outputs/apk/debug/app-debug.apk
```

### Install on your Android phone

1. Copy `app-debug.apk` to the phone (USB, Google Drive, Nearby Share, etc.).
2. Open it in the Files app. Allow **Install unknown apps** for that app when asked.
3. Open **Nepali Music Player**, tap **Allow access**, and grant music and notification permissions.
4. The library fills in within a few seconds. Download a new song and it appears without restarting.

For a release build for the Play Store, create your own keystore and replace the
`signingConfig` in `app/build.gradle.kts`. The current release build reuses the debug key
so that it installs on a test phone.

## Compatibility

- **minSdk 29 (Android 10)** through **targetSdk 35 (Android 15)**.
- Android 16 behaviour is not targeted yet. To target 36, raise `targetSdk` once you have
  AGP 8.9 or newer.
- Equalizer, bass boost and visualizer depend on the phone's audio hardware and drivers.
  Many phones support the equalizer but not bass boost. The Settings screen reports which
  effects are available on your device.

## Known limitations

These are real gaps in this version, not hidden ones:

- Not compiled or tested on a device yet (see Status above).
- **Album track order** is by title. Track numbers are not read from the file.
- **Lyrics** come from files you attach. Embedded lyrics tags are not read, because MediaStore does not expose them.
- **Folders** is a flat list of folders that contain music, not a nested tree.
- **Playlists** can be created, renamed, deleted, and have songs added or removed, but songs cannot be reordered inside a playlist. The queue can be reordered.
- **Deleting on Android 10** asks for confirmation one file at a time, so tap delete again after each confirmation.
- **Glass effect** uses translucent gradients and borders, not real background blur. It looks the same on every Android version.
- **Sleep timer** runs while the app process is alive. Playback keeps the process alive, so it works during normal playback.
- **Resume after reopening** restores the last queue, paused at the saved position.
- **Not implemented:** Android Auto UI, Chromecast, online lyrics, cloud sync, unit or UI tests.
- Notification artwork uses MediaStore album art. Songs without album art show the placeholder.

## Tuning

- Scanning formats: `MediaScanner.SUPPORTED_EXTENSIONS`
- Seek step for Media3 seek back/forward commands: `PlaybackService` (`setSeekBackIncrementMs` / `setSeekForwardIncrementMs`, currently 10 s)
- Visualizer bar count: `AudioEffects.BAR_COUNT`
- Accent colours: `Accent` enum in `data/AppPrefs.kt`
