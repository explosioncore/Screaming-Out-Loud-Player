# Screaming Out Loud - Player

Electric-lime and gothic-purple Android music player inspired by the supplied preview. The interface uses a dark olive background, lime headings, violet glossy buttons, and the band artwork cropped from the reference image. The launcher icon retains the separately approved Screaming Out Loud logo.

## Included

- Choose a music folder. MP3/audio tracks in nested folders are included in the queue.
- Previous, play/pause, next, shuffle, repeat, and seek controls.
- Play an HTTP or HTTPS radio/podcast audio URL.
- Five-band device equalizer when Android exposes an audio effect.
- Background media session and lock-screen playback controls.

## Build

The debug APK is built by the Android GitHub Actions workflow at `.github/workflows/android-build.yml`. To build locally, install JDK 17 and Android SDK platform 35, then run `gradlew.bat assembleDebug` on Windows or `./gradlew assembleDebug` on Linux/macOS. The APK output is `app/build/outputs/apk/debug/app-debug.apk`.

The debug APK uses the standard Android debug certificate for direct installation and testing. It is not a Play Store release build.
