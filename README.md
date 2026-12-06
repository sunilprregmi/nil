# Nil Player

A free, open source Android player for the M3U playlists you add yourself. It includes no channels, playlists or keys. No accounts, ads or analytics.

- Providers with logos, channel groups, search and favourites
- HLS, DASH, SmoothStreaming, RTSP, RTMP and files; Widevine, PlayReady and ClearKey
- Media3 player with FFmpeg audio decoding, track selection, remembered audio track per channel, picture-in-picture, gestures, sleep timer
- Material 3 Expressive, Material You colours, light, dark and Amoled
- Backup file and QR transfer between phones

Android 12 or newer.

## Build
```
./gradlew assembleRelease
```
Signing details go in `keystore.properties` (see `docs/RELEASE.md`).

## Documents
- [Privacy policy](docs/PRIVACY.md)
- [Release steps](docs/RELEASE.md) and [F-Droid and IzzyOnDroid checklist](docs/FDROID.md)
- [FFmpeg decoder and licence notes](docs/FFMPEG.md)
- Libraries and licences: in the app under Settings, About, Open source libraries (`app/src/main/kotlin/np/com/sunilpr/nil/ui/settings/Credits.kt`)

## Licence
GNU General Public License, version 3 or later. See [LICENSE](LICENSE).

Only add content you have the right to watch.
