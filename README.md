# ANK Player

> **Mandatory project workflow:** before making any repository change, read the complete [MASTER_PLAN.md](MASTER_PLAN.md). Update its checkboxes and change log with every completed task. See [AGENTS.md](AGENTS.md) for the required workflow.

ANK Player is an Android-first local video player built with Kotlin, Jetpack Compose and AndroidX Media3.

## Project identity

- App name: ANK Player
- Android application ID: `com.ank.player`
- Development version: 0.4.2
- Minimum Android version: Android 6.0 (API 23)

## Implemented foundation

- Open local video files through Android's Storage Access Framework.
- Full-screen playback powered by AndroidX Media3 / ExoPlayer.
- MediaSessionService playback with system media notification and lock-screen controls.
- Playback position is saved while playing and immediately when paused; completed videos clear their saved position.
- Resume prompt when reopening a video with saved progress.
- Double-tap seeking and vertical brightness / media-volume gestures.
- Video display modes: fit, zoom to fill and stretch to fill.
- Built-in audio-track and embedded-subtitle selection.
- External subtitles: SRT, WebVTT, SSA and TTML.
- Device video library built from MediaStore, grouped by the original relative folder path.
- Folder-first library, two-column folder grid, search, sorting and manual rescan.
- Library search matches both folder names and video names.
- Folder selection, current tab, search and sorting survive screen recreation.
- Bounded in-memory thumbnail cache with direct frame extraction fallback.
- Android 14+ selected-video permission support.
- Receives video files from Android open/share intents, including when the app is already running.
- First-launch welcome dialog appears once and can be dismissed.

## Storage access

The library requests the platform's video media permission at runtime. On Android 13 and later this uses `READ_MEDIA_VIDEO`; Android 14 and later also handles selected-video access. On Android 12 and earlier it uses `READ_EXTERNAL_STORAGE`.

The MediaStore-based library lists shared media indexed by Android. It does not bypass Android's private app-storage restrictions, such as inaccessible app-specific directories under `Android/data`. Files saved into public shared folders and indexed by Android can appear under their real relative folder path.

## Build and tests

The project uses Gradle 8.13, Android Gradle Plugin 8.13.2, JDK 17 and compile SDK 36.

Run JVM regression tests and build the debug APK:

```bash
gradle testDebugUnitTest assembleDebug
```

APK output:

```
app/build/outputs/apk/debug/app-debug.apk
```

GitHub Actions runs the same build workflow and publishes the debug APK as an artifact.

## Compatibility strategy

The first playback engine is Media3. Actual file compatibility depends on the Android device's hardware/software decoders and enabled Media3 modules. Additional decoder engines will only be added after compatibility, license, APK-size and performance testing.

## Signing and updates

The application ID must remain `com.ank.player`. A private release keystore must be created and backed up before the first signed release. Never commit the keystore or its passwords to this repository. Every future release must use the same signing key to update an installed copy without uninstalling it.

## Development status

Version 0.4.2 refines the custom Compose player with vector-drawable controls, working seek/play/pause actions, a direct playback-speed picker, and brightness/volume slider synchronization with vertical gestures. Placeholder favorite/lock controls and non-functional previous/next actions were removed until their underlying features exist. The 0.4.1 CI failure caused by a missing generated-resource import was corrected in 0.4.2. Device testing is still required for portrait/landscape sizing, tap/double-tap interaction and slider behavior.
