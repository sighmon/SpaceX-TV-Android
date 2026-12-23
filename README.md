# Space TV Android

Android TV port of the SwiftUI/tvOS/iOS [SpaceX TV](https://github.com/sighmon/SpaceX-TV) app.

<img src="android-tv.png" width="100%" />

<img src="android-phone-1.png" width="30%" /> <img src="android-phone-2.png" width="30%" /> <img src="android-phone-3.png" width="30%" />

The app is implemented in Kotlin with Jetpack Compose for TV dependencies and a TV-first focusable UI. It discovers SpaceX broadcasts from either the shared hosted X API cache or a user-supplied bearer token, appends Starship media from SpaceX's public CMS playlists, shows the next launch countdown, supports photo galleries and multi-media collections, and plays resolved HLS/MP4 streams.

## Apple Sync Status

Apple SpaceX TV: https://github.com/sighmon/SpaceX-TV

Synced applicable Android client changes through Apple commit:

```text
517041947d6350d83c32b496c004da4009a2274a
```

Commit summary: `5170419 Check and update expired broadcast URLs when updating the cache`

Latest sync includes:

- Returning from collection videos and photo galleries to the originating collection.
- Full-screen photo navigation with animated transitions, adjacent-image preloading, play/pause, replay, and fit/fill controls. Failed image loads keep the current photo visible.
- Shared image requests and a byte-bounded bitmap cache so preloading does not replace the displayed image.
- X Relay broadcast lookup, current and legacy response formats, and prioritized web-module discovery.
- Compatibility with the shared hosted cache's replay URL repair. That repair runs in the Apple repository's server-side cache updater; this Android repository does not deploy or duplicate those scripts.

Android parity included through this commit:

- Shared hosted X API cache discovery, with optional personal X API Bearer Token discovery.
- SpaceX CMS Starship films, Starship talks, and Starship flight test shelves.
- Upcoming Starship flight-test holding cards when CMS launch tiles exist before a webcast exists.
- X post video, photo gallery, and mixed media collection cards.
- Pinned, live, and upcoming card state.
- Card filters for All, Broadcasts, Films, Flight Tests, and Talks.
- Load More for X API token mode only.
- Daily app cache, cache metadata display, and Delete Caches action.
- MP4/HLS playback preference for SpaceX CMS media plus fallback stream URL storage.
- iOS-style next launch countdown with ticking day/hour/minute/second units and near-launch background refresh.
- Home footer with app icon, cache metadata, `ONLY THE PARANOID SURVIVE` 10-tap logo toggle, and `T+` watch timer.
- Settings footer with app icon, `Made on Earth by humans`, `T+` watch timer, and Android version name/code.
- Player debug overlay and total viewing time tracking.
- YouTube launch links open through Android's external `ACTION_VIEW` handler.
- Installable on Android TV, Android tablets, and Android phones running Android 6.0 (API 23) or newer.

Platform differences:

- Apple-only iOS external display/AirPlay/Now Playing controls are not applicable to Android TV.
- Android galleries retain the thumbnail browser and use on-screen controls; Apple-specific pinch/zoom and swipe-to-dismiss gestures are not ported.
- Android uses Media3 ExoPlayer for HLS and MP4. Live streams join near the live edge, while replays start at the beginning. After rewinding, open the controls and select **Go Live** to catch up.
- Android reads live status from matching hosted X card checks and rechecks expired entries during discovery. A failed lookup preserves the last playable stream. Only confirmed pre-live broadcasts and CMS holding cards show **UPCOMING**.
- Phone/tablet layouts are intended for easier testing and use the same feature set with compact spacing; the primary product target remains Android TV.

## Build

```sh
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

Use JDK 17 or newer to build. If your system Java is too old, set `org.gradle.java.home` locally in `~/.gradle/gradle.properties` or via your shell/IDE environment rather than committing a machine-specific path.

Core library desugaring provides the app's `java.time` APIs on Android 6 and 7.

## Settings

Open Settings from the app header. By default the app uses the shared hosted X API cache. To use live X API discovery, enter an X API Bearer Token and turn on **Use your Bearer Token**. The token is stored in app `SharedPreferences`; it is not hard-coded in the project, and Android backup is disabled so it is not included in device/cloud backups.

## Output

Debug APK:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Sideload

For Android TV over ADB:

```sh
adb connect <tv-ip-address>:5555
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

For a phone or tablet connected by USB:

```sh
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
