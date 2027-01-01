# Nil Player links and intents

Open streams and playlists in Nil Player (`np.com.sunilpr.nil`) from a web page or another Android app.

Nil Player includes no content. Send only streams and keys you are allowed to use.

## `nil://` links

| Link | Result |
|---|---|
| `nil://play?url=…` | Plays the stream |
| `nil://add?url=…` | Opens **Add provider**, prefilled |
| `nil://https://site/list.m3u` | Opens **Add provider** with that URL |
| `nil://rtsp://…` (also `rtmp`, `rtmps`, `udp`) | Plays |
| `nil://site.com/path` | Tries `http`, then `https`, and plays |

The short forms stop at the first comma or space. Use `play?url=` or `add?url=` for anything else.

**URL-encode every value.**

## `play` parameters

| Name | Required | Value |
|---|---|---|
| `url` | Yes | `http`, `https`, `rtsp`, `rtmp`, `rtmps` or `udp` |
| `name` | No | Title. Defaults to the file name in the URL |
| `category` | No | Subtitle. Defaults to `Single Playback` |
| `userAgent`, `referer`, `origin`, `cookie` | No | Sent with the stream |
| `drm` | No | `widevine` (`com.widevine.alpha`), `clearkey` (`org.w3.clearkey`) or `playready` (`playready30`, `com.microsoft.playready`, `com.microsoft.playready.recommendation`). FairPlay and Adobe are not supported |
| `license` | With `drm` | Licence server URL. ClearKey also accepts `kid:key` (hex) or JSON keys |
| `licenseHeaders` | No | `Name=value&Name2=value2`, sent with the licence request |

Header values must be printable ASCII, or they are ignored. For `licenseHeaders`, encode each name and value, then encode the whole string. PlayReady works only on devices that support it.

## `add` parameters

| Name | Required | Value |
|---|---|---|
| `url` | Yes | Playlist URL (`http` or `https`) |
| `name` | No | Provider name |
| `logo` | No | Image URL (`http` or `https`) |

## Web examples

Plain link:

```html
<a href="nil://play?url=https%3A%2F%2Fexample.com%2Flive.m3u8&name=Demo">Watch in Nil Player</a>
<a href="nil://add?url=https%3A%2F%2Fexample.com%2Flist.m3u&name=My%20list">Add playlist</a>
```

JavaScript (encodes for you):

```js
function nilLink(action, params) {
  const query = Object.entries(params)
    .map(([k, v]) => `${k}=${encodeURIComponent(v)}`)
    .join('&');
  return `nil://${action}?${query}`;
}

// Headers and cookie
location.href = nilLink('play', {
  url: 'https://example.com/live.m3u8',
  userAgent: 'MyApp/1.0',
  referer: 'https://example.com/',
  cookie: 'session=abc',
});

// Widevine
location.href = nilLink('play', {
  url: 'https://example.com/movie.mpd',
  drm: 'widevine',
  license: 'https://license.example.com/widevine',
  licenseHeaders: `Authorization=${encodeURIComponent('Bearer TOKEN')}`,
});

// PlayReady
location.href = nilLink('play', {
  url: 'https://example.com/movie.mpd',
  drm: 'playready',
  license: 'https://license.example.com/playready',
});

// ClearKey
location.href = nilLink('play', {
  url: 'https://example.com/live.mpd',
  drm: 'clearkey',
  license: '00112233445566778899aabbccddeeff:ffeeddccbbaa99887766554433221100',
});
```

Chrome on Android, which opens the store or release page when the app is missing:

```html
<a href="intent://play?url=https%3A%2F%2Fexample.com%2Flive.m3u8#Intent;scheme=nil;package=np.com.sunilpr.nil;S.browser_fallback_url=https%3A%2F%2Fgithub.com%2Fsunilprregmi%2Fnil%2Freleases%2Flatest;end">Watch</a>
```

## Android (Kotlin)

Actions: `np.com.sunilpr.nil.action.PLAY` and `np.com.sunilpr.nil.action.ADD`. Extras use the same names as the link parameters and are **not** URL-encoded.

```kotlin
val intent = Intent("np.com.sunilpr.nil.action.PLAY")
  .setPackage("np.com.sunilpr.nil")
  .putExtra("url", "https://example.com/live.mpd")
  .putExtra("name", "Demo")
  .putExtra("userAgent", "MyApp/1.0")
  .putExtra("drm", "clearkey")
  .putExtra("license", "00112233445566778899aabbccddeeff:ffeeddccbbaa99887766554433221100")

try {
  startActivity(intent)
} catch (e: ActivityNotFoundException) {
  // Nil Player is not installed
}
```

Add a playlist:

```kotlin
startActivity(
  Intent("np.com.sunilpr.nil.action.ADD")
    .setPackage("np.com.sunilpr.nil")
    .putExtra("url", "https://example.com/list.m3u")
    .putExtra("name", "My list")
)
```

Share an M3U file (use your own `FileProvider`):

```kotlin
startActivity(
  Intent(Intent.ACTION_VIEW)
    .setDataAndType(uri, "audio/x-mpegurl")
    .setPackage("np.com.sunilpr.nil")
    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
)
```

`ACTION_SEND` also works with an M3U file, or with text that contains a playlist link.

## adb

```sh
adb shell am start -a android.intent.action.VIEW \
  -d "'nil://play?url=https%3A%2F%2Fexample.com%2Flive.m3u8&name=Demo'"

adb shell am start -a np.com.sunilpr.nil.action.PLAY -p np.com.sunilpr.nil \
  --es url "https://example.com/live.m3u8" --es cookie "session=abc"
```

## Security

Links and intents can be read by other software on the way. Use short-lived tokens, and don't put long-term passwords or keys in them.
