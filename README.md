<img src="fastlane/metadata/android/en-US/images/featureGraphic.png" alt="Nil Player: your playlists, your privacy" width="100%">

# Your channels. Beautifully played.

### The premium IPTV player experience, without the price, the ads or the tracking.

Bring your own playlists and streams. Nil Player turns them into one fast, elegant library that stays entirely yours.

[![Latest release](https://img.shields.io/github/v/release/sunilprregmi/nil?style=for-the-badge&label=release&color=2e7d6b)](https://github.com/sunilprregmi/nil/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/sunilprregmi/nil/total?style=for-the-badge&color=2e7d6b)](https://github.com/sunilprregmi/nil/releases)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-2e7d6b?style=for-the-badge)](LICENSE)
![Android 10+](https://img.shields.io/badge/Android-10%2B-2e7d6b?style=for-the-badge&logo=android&logoColor=white)

<a href="https://github.com/sunilprregmi/nil/releases/latest"><img src="https://raw.githubusercontent.com/machiav3lli/oandbackupx/034b226cea5c1b30eb4f6a6f313e4dadcbb0ece4/badge_github.png" alt="Get it on GitHub" height="83" align="middle"></a> <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22np.com.sunilpr.nil%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fsunilprregmi%2Fnil%22%2C%22author%22%3A%22sunilprregmi%22%2C%22name%22%3A%22Nil%20Player%22%2C%22preferredApkIndex%22%3A0%2C%22additionalSettings%22%3A%22%7B%5C%22includePrereleases%5C%22%3Afalse%2C%5C%22fallbackToOlderReleases%5C%22%3Atrue%2C%5C%22verifyLatestTag%5C%22%3Afalse%2C%22sortMethodChoice%5C%22%3A%22date%5C%22%2C%22trackOnly%5C%22%3Afalse%2C%22versionDetection%5C%22%3Atrue%2C%5C%22apkFilterRegEx%5C%22%3A%22%5Eapp-release.%2A%5C%22%2C%22invertAPKFilter%5C%22%3Afalse%2C%22autoApkFilterByArch%5C%22%3Atrue%7D%22%2C%22overrideSource%22%3Anull%7D"><img src="https://github.com/user-attachments/assets/713d71c5-3dec-4ec4-a3f2-8d28d025a9c6" alt="Get it with Obtainium" height="83" align="middle"></a> <a href="https://rookieenough.github.io/Orion-Data/app/?id=nil"><img src="https://raw.githubusercontent.com/RookieEnough/Orion-Store/main/assets/orion-badge.png" alt="Get it on Orion Store" height="56" align="middle"></a>

**[Features](#features)** &nbsp;•&nbsp; **[Screenshots](#screenshots)** &nbsp;•&nbsp; **[Privacy](#private-by-design)** &nbsp;•&nbsp; **[Intent guide](intent.md)** &nbsp;•&nbsp; **[License](LICENSE)**

## Features

Everything you need to organise, discover and watch, in one app.

<table>
<tr><td width="50%" valign="top"><h3>One library for every playlist</h3>Add every provider you use. Browse by group in a grid or list and let playlists update themselves.</td><td width="50%" valign="top"><h3>Find it instantly</h3>Fuzzy search runs across all playlists at once, with a quick filter for each provider.</td></tr>
<tr><td width="50%" valign="top"><h3>Playback that feels effortless</h3>Swipe gestures, screen lock, picture in picture, sleep timer, playback speed and channel switching without leaving.</td><td width="50%" valign="top"><h3>Immersive picture and sound</h3>Pick video, audio and subtitle tracks, change aspect ratio and light up the edges with ambient mode.</td></tr>
<tr><td width="50%" valign="top"><h3>Paste. Play. Done.</h3>Custom Cookie, Referer, Origin and User agent headers, Widevine, PlayReady and ClearKey DRM, HTTP or SOCKS5 proxy.</td><td width="50%" valign="top"><h3>Built for power users</h3>Device or software decoders, tunnelled playback, Dolby Vision profile 7 as HDR10, frame rate check and stats for nerds.</td></tr>
<tr><td width="50%" valign="top"><h3>Switch devices with ease</h3>Move playlists between devices by QR code, Wi-Fi or NFC. Ones you already have are skipped.</td><td width="50%" valign="top"><h3>Unmistakably yours</h3>Material You colours on Android 12 and up, plus six app icons: Material You, Main, White, Black, Calendar and Gallery.</td></tr>
</table>

## Screenshots

Designed with Material 3 to feel at home on your phone.

<table>
<tr><td width="33%"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.jpg" alt="Video player"></td><td width="33%"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.jpg" alt="Playlists"></td><td width="33%"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.jpg" alt="Direct links"></td></tr>
<tr><td width="33%"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.jpg" alt="Search"></td><td width="33%"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5.jpg" alt="Channel switching"></td><td width="33%"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6.jpg" alt="Privacy"></td></tr>
</table>

## Private by design

Privacy is not a setting here. It is how the app is built.

<table>
<tr><td width="50%" valign="top"><h3>No ads, no trackers</h3>Nothing pops up and nothing is collected.</td><td width="50%" valign="top"><h3>No account, no paywall</h3>Every feature is free from the first launch.</td></tr>
<tr><td width="50%" valign="top"><h3>Your data stays with you</h3>Playlists and history live on your device, and streams connect directly.</td><td width="50%" valign="top"><h3>Family friendly controls</h3>Adult channels are hidden by default, with an optional parental lock.</td></tr>
</table>

## For developers

Add a "Watch in Nil Player" button to your website, or hand streams over from your own Android app. There is no SDK to add and no API key to request.

| What you want | Web link | Android intent action |
|---|---|---|
| Play a stream | `nil://play?url=…` | `np.com.sunilpr.nil.action.PLAY` |
| Add a playlist | `nil://add?url=…` | `np.com.sunilpr.nil.action.ADD` |

You can pass a title, request headers, cookies and Widevine, PlayReady or ClearKey DRM details along with the stream.

**From a web page** (URL-encode every value):

```html
<a href="nil://play?url=https%3A%2F%2Fexample.com%2Flive.m3u8&name=Demo">Watch in Nil Player</a>
```

**From an Android app** (extras are not URL-encoded):

```kotlin
val intent = Intent("np.com.sunilpr.nil.action.PLAY")
  .setPackage("np.com.sunilpr.nil")
  .putExtra("url", "https://example.com/live.m3u8")
  .putExtra("name", "Demo")

try {
  startActivity(intent)
} catch (e: ActivityNotFoundException) {
}
```

The **[intent guide](intent.md)** lists every parameter, with DRM, JavaScript, Chrome fallback and adb examples.

## Build from source

You need JDK 17, Android SDK 37, NDK 30.0.16248370 and CMake 3.31.6.

```bash
git clone https://github.com/sunilprregmi/nil.git
cd nil
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`. Pushing a `v*` tag makes CI sign a release build and publish `app-release.apk` with `SHA256SUMS.txt`.

## License

Free and open source under the [GNU General Public License v3.0](LICENSE).

> [!NOTE]
> Nil Player needs Android 10 or newer. It does not include, host or provide any channels or content.
