package np.com.sunilpr.nil.ui.settings

/**
 * Every third-party component that ships inside the app, with its licence and where its source lives.
 * Keep the versions in step with gradle/libs.versions.toml. CreditsTest fails when a version here is missing or stale.
 */
data class Credit(
  val name: String,
  val version: String?,
  val license: String,
  val sourceUrl: String,
  val purpose: String,
)

object Credits {
  private const val ANDROIDX = "https://github.com/androidx/androidx"

  val all: List<Credit> = listOf(
    Credit("Media3 (ExoPlayer, HLS, DASH, SmoothStreaming, RTSP, UI)", "1.9.0", "Apache-2.0", "https://github.com/androidx/media", "Plays video and audio and reads streaming formats"),
    Credit("Media3 RTMP data source", "1.9.0", "Apache-2.0", "https://github.com/androidx/media", "Opens rtmp:// streams"),
    Credit("rtmp-client by Ant Media (comes with the RTMP data source)", null, "Apache-2.0, wraps librtmp (LGPL-2.1+)", "https://github.com/ant-media/Librtmp-Client-for-Android", "Native RTMP connection"),
    Credit("Jellyfin Media3 FFmpeg decoder", "1.9.0+1", "GPL-3.0", "https://github.com/jellyfin/jellyfin-androidx-media", "Software decoding of AC-3, E-AC-3, DTS and TrueHD audio"),
    Credit("FFmpeg (built into the Jellyfin decoder)", null, "LGPL-2.1+ and GPL-2.0+, depending on the build", "https://ffmpeg.org/download.html", "Audio codecs used by the decoder above"),
    Credit("Jetpack Compose (BOM)", "2026.03.01", "Apache-2.0", ANDROIDX, "User interface toolkit"),
    Credit("Material 3 for Compose", "1.5.0", "Apache-2.0", ANDROIDX, "Material 3 Expressive components"),
    Credit("AndroidX Navigation 3", "1.0.1", "Apache-2.0", ANDROIDX, "Moving between screens"),
    Credit("AndroidX Lifecycle", "2.10.0", "Apache-2.0", ANDROIDX, "Screen state and view models"),
    Credit("AndroidX Activity", "1.13.0", "Apache-2.0", ANDROIDX, "Activity and permission results in Compose"),
    Credit("AndroidX Core KTX", "1.18.0", "Apache-2.0", ANDROIDX, "Android helpers"),
    Credit("AndroidX Room", "2.8.4", "Apache-2.0", ANDROIDX, "Stores providers and channels on the phone"),
    Credit("AndroidX Paging", "3.3.6", "Apache-2.0", ANDROIDX, "Loads long channel lists page by page"),
    Credit("AndroidX DataStore", "1.2.0", "Apache-2.0", ANDROIDX, "Stores your settings"),
    Credit("AndroidX WorkManager", "2.10.1", "Apache-2.0", ANDROIDX, "Automatic playlist updates"),
    Credit("AndroidX CameraX", "1.5.1", "Apache-2.0", ANDROIDX, "Camera for scanning QR codes"),
    Credit("Coil", "3.3.0", "Apache-2.0", "https://github.com/coil-kt/coil", "Loads logos and channel images"),
    Credit("OkHttp", "5.3.0", "Apache-2.0", "https://github.com/square/okhttp", "Downloads playlists and licence keys"),
    Credit("Okio (comes with OkHttp)", null, "Apache-2.0", "https://github.com/square/okio", "Input and output for OkHttp"),
    Credit("ZXing core", "3.5.3", "Apache-2.0", "https://github.com/zxing/zxing", "Makes and reads QR codes"),
    Credit("Kotlin and kotlinx.coroutines", "2.3.20 / 1.10.2", "Apache-2.0", "https://github.com/JetBrains/kotlin", "Programming language and background work"),
    Credit("kotlinx.serialization", null, "Apache-2.0", "https://github.com/Kotlin/kotlinx.serialization", "Saves the screen history"),
  )
}
