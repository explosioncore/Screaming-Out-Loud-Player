# Screaming Out Loud - Player

## Visual theme

The player uses baby blue (`#B7E4F7`) for buttons and the stream URL field, with deep navy (`#061322`) text on those controls and light text on dark surfaces. The launcher icon uses the supplied Screaming Out Loud artwork. Android 8.0 and newer use an adaptive icon with a dark navy background; older launchers use the exact square PNG.

An early Android audio player prototype with a dark electric-blue interface.

## Included in this build

- Choose a local music folder with Android's folder picker.
- Play audio files found directly inside that folder.
- Previous, play/pause, and next controls.
- Enter an HTTP or HTTPS Shoutcast/Icecast stream URL.
- Five-band system equalizer when the device provides an Android audio effect.
- Media session service for background playback and Android lock-screen media controls.

## Current limitations

- Folder scanning is limited to files directly inside the selected folder; it does not scan subfolders or build a saved library.
- Radio stations using playlists, redirects, or unusual formats may need additional handling.
- Equalizer availability and band count depend on the Android device.
- This remains a prototype with simple styling; station favorites and podcast support are not included.

## Build a debug APK

The GitHub Actions workflow at `.github/workflows/android-build.yml` builds a debug APK on pushes to `main` or when manually started. It installs the Android 35 build platform and Gradle on the cloud runner. The artifact is named `Screaming-Out-Loud-Player-debug`.

The APK is unsigned for store release and is intended for direct testing on an Android device.
