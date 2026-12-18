# ANK Player

> **Mandatory project workflow:** before making any repository change, read the complete [MASTER_PLAN.md](MASTER_PLAN.md). Update its checkboxes and change log with every completed task. See [AGENTS.md](AGENTS.md) for the required workflow.

ANK Player is an Android-first local video player and personal video hub built with Kotlin, Jetpack Compose and AndroidX Media3.

## Project identity

- App name: ANK Player
- Android application ID: `com.ank.player`
- Current development version: 0.5.0 (versionCode 22)
- Minimum Android version: Android 6.0 (API 23)
- Current work branch: `feature/youtube-personal-offline`

## Implemented

- Local video playback powered by AndroidX Media3 / ExoPlayer.
- Full-screen playback, custom auto-hiding controls, speed selection, seeking and brightness/volume gestures.
- Audio-track and embedded-subtitle selection; external SRT, WebVTT, SSA/ASS and TTML subtitles.
- MediaSessionService playback, system media notification, lock-screen controls and saved playback position.
- Local MediaStore library grouped by folders, search, sorting and video thumbnails.
- White-predominant interface with blue accents, bottom navigation and Home, YouTube, Downloads and Library sections.
- YouTube mobile website opened inside the app's WebView. Search and online playback use the official YouTube site and its own playback controls.
- Persistent direct-media download queue powered by WorkManager.
- Network constraints, retry/backoff, partial-file retention and byte-range resume when the source server supports it.
- Foreground download notification for longer transfers.
- Preflight inspection for file type, published size and byte-range support when the server exposes that information.
- Completed downloads are saved to `Movies/ANK Player` through MediaStore on Android 10+.
- Incoming video files can still be opened through Android VIEW and SEND intents.

## Important download scope

The built-in queue accepts **direct HTTP/HTTPS video-file URLs** (for example, a direct MP4 file link). It saves the exact file variant supplied by that link and does not transcode it. If the server does not support HTTP Range, an interrupted transfer may need to restart.

The YouTube tab uses the official YouTube website. It does not extract MP4 streams from YouTube pages or bypass YouTube's offline-download controls. Video quality in the YouTube player is selected using YouTube's own player settings; offline downloads remain subject to the service's official features. Direct-link downloading does not currently offer a 144p–1080p YouTube quality selector.

## Storage

The local library uses MediaStore and Android's runtime video permissions. On Android 13+ this includes `READ_MEDIA_VIDEO`; Android 14+ also supports selected-video access. Older versions use `READ_EXTERNAL_STORAGE`.

## Build and tests

The project uses Gradle 8.13, Android Gradle Plugin 8.13.2, JDK 17 and compile SDK 36.

Run JVM regression tests and build the debug APK:

```bash
gradle --no-daemon testDebugUnitTest assembleDebug
```

APK output:

```
app/build/outputs/apk/debug/app-debug.apk
```

GitHub Actions runs the same tests/build and publishes the debug APK as an artifact.

## Signing and updates

The application ID must remain `com.ank.player`. A private release keystore must be created and backed up before the first signed release. Never commit the keystore or its passwords to this repository. Every future release must use the same signing key to update an installed copy without uninstalling it.

The current 0.5.0 artifact is a debug build. Physical testing on the reference Android phone, release signing and update-over-existing-install verification are still pending.