# Nil Player

A free, open source Android player for the M3U playlists you add yourself. It includes no channels, playlists or keys. No accounts, ads or analytics.

<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="23%" alt="Screenshot 1">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="23%" alt="Screenshot 2">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="23%" alt="Screenshot 3">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="23%" alt="Screenshot 4">
</p>
<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5.png" width="23%" alt="Screenshot 5">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6.png" width="23%" alt="Screenshot 6">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/7.png" width="23%" alt="Screenshot 7">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/8.png" width="23%" alt="Screenshot 8">
</p>

The screenshots use public test streams, not real broadcasters' channels or logos.

## Features
- Providers with logos, channel groups, search and favourites
- HLS, DASH, SmoothStreaming, RTSP, RTMP and files; Widevine, PlayReady and ClearKey
- Media3 player with FFmpeg audio decoding, track selection, remembered audio track per channel, picture-in-picture, gestures, sleep timer
- Material 3 Expressive, Material You colours, light, dark and Amoled
- Backup file and QR transfer between phones

Android 12 or newer.

## Install
- **GitHub:** download the APK from the [latest release](https://github.com/sunilprregmi/nil/releases/latest). Use the universal APK if you are not sure which one fits your phone.
- **F-Droid:** submitted, not yet available. See the [merge request](https://gitlab.com/fdroid/fdroiddata/-/merge_requests/60747).

F-Droid signs its builds with its own key, so an F-Droid install and a GitHub install cannot update each other. Pick one source and stay with it.

## Build
You need JDK 17 or newer (the project is tested with JDK 21) and the Android SDK.
```
./gradlew assembleRelease
```
This produces one APK per CPU type plus a universal APK in `app/build/outputs/apk/release/`. Without a `keystore.properties` file the APKs are unsigned. Signing details are in `docs/RELEASE.md`.

Run the unit tests with:
```
./gradlew test
```

## Documents
- [Privacy policy](docs/PRIVACY.md)
- [Release steps](docs/RELEASE.md) and [F-Droid and IzzyOnDroid checklist](docs/FDROID.md)
- [FFmpeg decoder and licence notes](docs/FFMPEG.md)
- [Changelog](CHANGELOG.md)
- Libraries and licences: in the app under Settings, About, Open source libraries (`app/src/main/kotlin/np/com/sunilpr/nil/ui/settings/Credits.kt`)

## Contributing
Issues and pull requests are welcome at https://github.com/sunilprregmi/nil/issues. Parts of this project were written with an AI assistant and reviewed and tested by the author.

## Licence
GNU General Public License, version 3 or later. See [LICENSE](LICENSE).

Only add content you have the right to watch.
