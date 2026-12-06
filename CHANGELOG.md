# Changelog

## 2.3.2 (227)
Parental lock and auto retry.

- Parental lock: set a PIN, then lock groups (they ask for the PIN to open) or hide them (they are not shown at all). Locked and hidden groups stay out of All, Favourites, Recently Played, search and the player's channel list until you unlock. The lock button is at the top of every playlist, and the PIN can be changed or removed in Settings.
- Auto retry: when a channel stops because of a network problem, the player counts down and tries again by itself. Choose Off, 5, 10, 15 or 20 seconds, or your own time, in Settings. The default is 5 seconds.
- Tidier code and line endings.

## 2.3.1 (226)
ClearKey JSON and a panel fix.

- ClearKey keys in JSON form ({"keys":[{"kty":"oct","k":"…","kid":"…"}],"type":"temporary"}) now work in playlists, even when the JSON is spread over several lines, and in the Stream screen, which also checks the keys before playing.
- Fixed the channel, track and More panels opening behind the player error message.

## 2.3.0 (225)
Links, file import and fixes.

- Open nil:// links: nil://add?url=...&name=...&logo=... fills in the add-provider form, and nil://play?url=...&name=...&category=... plays a stream. An intent with url, name and category extras does the same.
- Open or share .m3u and .m3u8 files to Nil Player, for example from Telegram, to import them.
- Ambient mode can now be turned on and off from the player's More panel.
- Adding a playlist link that is already added is now caught.
- Fixed Auto quality showing the lowest quality instead of the one that is playing.
- Channels without a stream URL are now listed and marked, and the player says so instead of failing.
- Better reading of playlists with broken entries, repeated number suffixes and user agent attributes.

## 2.2.4 (224)
Build changes for F-Droid. No changes to the app.

- Removed the Gradle toolchain resolver plugin and the JVM toolchain setting, so the app builds with the JDK that F-Droid provides.

## 2.2.3 (223)
Initial release.

- Add your own M3U playlists from a link or a file, with provider logos, channel groups, search, favourites and optional recently played.
- Plays HLS, DASH, SmoothStreaming, RTSP, RTMP and files, with Widevine, PlayReady and ClearKey.
- Media3 player with FFmpeg audio decoding; video, audio and subtitle track selection; remembered audio track per channel.
- Picture-in-picture, background audio, gestures, one-button rotation and sleep timer.
- Material You colours with light, dark and Amoled themes.
- Backup by file or QR code, also offered during first-run setup; links already added are skipped.
- No accounts, ads or analytics.
