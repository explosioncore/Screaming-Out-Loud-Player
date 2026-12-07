# Screaming Out Loud - Player

A native Android music player with an electric-blue dark interface.

## Included
- Choose a music folder with Android's system folder picker.
- Recursively scan selected folders for MP3 files.
- Read available MP3 title and artist metadata.
- Play, pause, previous, next and seek controls.
- Shuffle and repeat modes.
- Animated electric-blue equalizer.
- Add a direct HTTP or HTTPS audio stream URL for compatible Shoutcast, Icecast or podcast streams.

## Build an APK from a tablet
1. Open the **Actions** tab in this repository.
2. Select **Build Android APK**.
3. Tap **Run workflow** and confirm.
4. When the run completes, open it and download the `screaming-out-loud-debug-apk` artifact.
5. Extract the artifact ZIP and install `app-debug.apk` on your Android device. Android may ask you to allow installs from your browser or file manager.

The generated APK is a debug build for testing, not a signed Play Store release. Some internet stations use playlists, redirects or audio formats that may not work as a direct stream URL. Background playback and lock-screen controls are future enhancements.


Automated debug APK builds run through GitHub Actions.
