# Screaming Out Loud - Player

Early Android prototype for the electric-blue gothic music player.

## Current prototype scope
- Android app shell with electric-blue / dark styling
- Select a local music folder using Android's folder picker
- Basic playback controls using AndroidX Media3
- Direct HTTP/HTTPS audio stream URL entry (initial Shoutcast/Icecast prototype)

## Important prototype limitations
This is an early development build, not the promised feature-complete release.
- Folder scanning currently checks files directly inside the selected folder; nested folders and richer library browsing are not implemented.
- Some radio stations use playlists, redirects, unusual codecs, or metadata formats that need additional handling.
- Background playback service, notification/lock-screen controls, favorites, station persistence, podcast support, visual equalizer, and polished graphics are not yet implemented.
- Test only with streams you are authorized to access.

## Build APK
GitHub Actions builds a debug APK on pushes to `main` or when manually started.
The artifact is named `Screaming-Out-Loud-Player-debug`.
