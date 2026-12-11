# ANK Player

ANK Player is an Android-first video player built with Kotlin, Jetpack Compose and AndroidX Media3.

## Project identity
- App name: ANK Player
- Android application ID: com.ank.player
- Development version: 0.3.0
- Minimum Android version: Android 6.0 (API 23)

## Implemented foundation
- Native Android application with a custom ANK interface and launcher icon.
- Open local video files through Android's Storage Access Framework.
- Immersive full-screen playback with controls inside the video surface.
- Double-tap seeking (10 seconds back/forward).\n- Vertical swipe gestures: left side controls screen brightness, right side controls media volume, with an on-screen level indicator.
- Playback powered by AndroidX Media3 / ExoPlayer.
- Built-in Media3 controls for playback speed and supported audio track selection.
- External subtitle files: SRT, WebVTT, SSA and TTML.\n- Per-video playback position is saved locally and can be resumed or restarted on the next opening.
- Persistent local list of the 12 most recently opened videos.
- Device video library built from MediaStore, grouped by original relative folder path.\n- Video thumbnails try MediaStore first and fall back to direct frame extraction when the device thumbnail provider returns nothing.
- Library opens on the folder view by default, with a compact two-column folder grid, folder-first navigation, search, rescanning, video thumbnails and sorting by name, recency or number of files.\n- Video lists can be sorted by newest, name, file size and duration.
- Android 14+ partial video permission supports reselecting the authorized set from inside the library.
- First-launch welcome dialog appears once and can be dismissed.\n- Compact audio/subtitle and display options appear only while playback controls are visible; no permanent floating control overlays the video.
- Brightness gestures use the device's current system brightness as their starting point and restore the previous window setting when leaving the player.
- Folder search also matches video names inside folders, and returning from a folder restores the folder grid.
- Video thumbnails are cached in memory with a bounded LRU cache to avoid repeatedly extracting the same frames.\n- Video display modes: fit without cropping, zoom to fill or stretch to fill.\n- GitHub Actions builds a debug APK and publishes it as a workflow artifact.

## Storage access
The library requests the platform's video media permission at runtime. On Android 13 and later this uses READ_MEDIA_VIDEO; Android 14 and later also handles selected-video access. On Android 12 and earlier it uses READ_EXTERNAL_STORAGE.

The MediaStore-based library lists shared media indexed by Android. It does not bypass Android's private app-storage restrictions, such as inaccessible app-specific directories under Android/data. Files that an app saves into public shared folders and that Android indexes can appear under their real relative folder path.

## Build
Open this repository in Android Studio and let Gradle sync.
The project uses Gradle 8.13, Android Gradle Plugin 8.13.2 and JDK 17.

To build a debug APK from a machine with Android SDK installed:

    gradle assembleDebug

APK output:

    app/build/outputs/apk/debug/app-debug.apk

## Compatibility strategy
The first engine is Media3. Actual file compatibility depends on the Android device's hardware/software decoders and enabled Media3 modules. Additional decoder engines will only be added after compatibility, license, APK-size and performance testing.

## Signing and updates
The application ID must remain com.ank.player. A private release keystore must be created and backed up before the first signed release. Never commit the keystore or its passwords to this repository. Every future release must use the same signing key to update an installed copy without uninstalling it.

## Development status
The 0.3.0 build stabilizes folder navigation, global folder search, brightness restoration, bounded thumbnail caching and per-volume scan error handling. It also adds video sharing from other Android apps. The 0.2.9 build refreshes the player controls and library folder layout. The audio/subtitle menu and back action disappear with the native playback controls. The 0.2.8 build moves playback into a Media3 MediaSessionService, enabling playback outside the app screen plus system media notification and lock-screen controls. It also saves playback position from the service while playback continues in the background. The 0.2.7 build adds vertical swipe controls for screen brightness and media volume, with a temporary level indicator. The 0.2.6 build adds per-video playback progress saving and a resume/restart prompt. The 0.2.5 thumbnail update also adds direct frame extraction as a fallback when MediaStore returns no thumbnail. Each build still requires CI verification and functional testing on a physical Android phone, especially with public Telegram/WhatsApp folders, selected-video permission, rotation and fullscreen controls.
