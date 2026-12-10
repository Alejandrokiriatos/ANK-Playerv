# ANK Player

ANK Player is an Android-first video player built with Kotlin, Jetpack Compose and AndroidX Media3.

## Project identity
- App name: ANK Player
- Android application ID: com.ank.player
- Development version: 0.1.1
- Minimum Android version: Android 6.0 (API 23)

## Implemented foundation
- Native Android application with a custom ANK interface.
- Open local video files through Android's Storage Access Framework.
- Playback powered by AndroidX Media3 / ExoPlayer.
- Persistent local list of the 12 most recently opened videos.
- Select embedded audio tracks and subtitle tracks.
- Load external subtitle files in SRT, WebVTT, SSA and TTML formats.
- Adjust playback speed from 0.5x to 2.0x.
- No broad storage permission is required for files selected by the user.
- GitHub Actions builds a debug APK and publishes it as a workflow artifact.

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
The initial video playback, recent-history, audio-track and external-subtitle flows are implemented. They still require on-device functional testing. Gesture controls, advanced library management, additional engines and the in-app updater remain planned.
