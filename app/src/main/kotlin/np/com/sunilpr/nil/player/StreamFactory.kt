@file:OptIn(markerClass = [UnstableApi::class])

package np.com.sunilpr.nil.player

import android.content.Context
import android.media.MediaDrm
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.drm.DefaultDrmSessionManager
import androidx.media3.exoplayer.drm.DrmSessionManager
import androidx.media3.exoplayer.drm.FrameworkMediaDrm
import androidx.media3.exoplayer.drm.LocalMediaDrmCallback
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.drm.DefaultDrmSessionManagerProvider
import java.util.UUID
import np.com.sunilpr.nil.data.Channel
import np.com.sunilpr.nil.data.Proxies
import np.com.sunilpr.nil.data.ProxyConfig

sealed interface Prepared {
  data class Ready(val source: MediaSource) : Prepared

  data class Unsupported(val message: String) : Prepared
}

object StreamFactory {
  fun createPlayer(context: Context, preferPhoneAudio: Boolean = false, decoder: np.com.sunilpr.nil.data.DecoderMode = np.com.sunilpr.nil.data.DecoderMode.HW, buffer: np.com.sunilpr.nil.data.BufferSize = np.com.sunilpr.nil.data.BufferSize.DEFAULT, dv7AsHdr10: Boolean = false): ExoPlayer {
    val renderers = Mpeg2RenderersFactory(context)
      .setExtensionRendererMode(
        if (preferPhoneAudio) DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
        else DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER,
      )
      .setEnableDecoderFallback(decoder != np.com.sunilpr.nil.data.DecoderMode.HW_PLUS)
      .setMediaCodecSelector(videoDecoderSelector(decoder, dv7AsHdr10))
    val builder = ExoPlayer.Builder(context, renderers)
    if (buffer.seconds > 0) {
      val ms = buffer.seconds * 1000
      builder.setLoadControl(
        androidx.media3.exoplayer.DefaultLoadControl.Builder()

          .setBufferDurationsMs(ms, ms, minOf(2_500, ms / 2), minOf(5_000, ms))
          .setPrioritizeTimeOverSizeThresholds(true)
          .build(),
      )
    }
    return builder
      .setHandleAudioBecomingNoisy(true)
      .setAudioAttributes(
        androidx.media3.common.AudioAttributes.Builder()
          .setUsage(C.USAGE_MEDIA)
          .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
          .build(),
        true,
      )
      .build()
  }

  private fun videoDecoderSelector(decoder: np.com.sunilpr.nil.data.DecoderMode, dv7AsHdr10: Boolean) =
    androidx.media3.exoplayer.mediacodec.MediaCodecSelector { mime, secure, tunneling ->

      val lookup = if (dv7AsHdr10 && mime == MimeTypes.VIDEO_DOLBY_VISION) MimeTypes.VIDEO_H265 else mime
      val all = androidx.media3.exoplayer.mediacodec.MediaCodecSelector.DEFAULT.getDecoderInfos(lookup, secure, tunneling)
      if (!MimeTypes.isVideo(mime)) all
      // MPEG-2 (satellite TS): some hardware decoders show a blank picture, so software goes first.
      else if (mime == MimeTypes.VIDEO_MPEG2) all.sortedByDescending { it.softwareOnly }
      else when (decoder) {
        np.com.sunilpr.nil.data.DecoderMode.SW -> all.sortedByDescending { it.softwareOnly }
        np.com.sunilpr.nil.data.DecoderMode.HW -> all.sortedByDescending { it.hardwareAccelerated }
        np.com.sunilpr.nil.data.DecoderMode.HW_PLUS -> all.filter { it.hardwareAccelerated && !it.softwareOnly }.ifEmpty { all }
      }
    }

  fun guessMimeType(url: String): String? {
    val lower = url.lowercase()
    if (lower.startsWith("rtsp://") || lower.startsWith("rtmp") || lower.startsWith("udp://")) return null
    return when {
      ".m3u8" in lower -> MimeTypes.APPLICATION_M3U8
      ".mpd" in lower || "format=mpd" in lower || "type=mpd" in lower || "/dash/" in lower -> MimeTypes.APPLICATION_MPD
      ".ism" in lower -> MimeTypes.APPLICATION_SS
      else -> null
    }
  }

  fun isFormatUnknown(channel: Channel) =
    channel.drmType == null && guessMimeType(channel.streamUrl) == null &&
      !channel.streamUrl.lowercase().let { it.startsWith("rtsp://") || it.startsWith("rtmp") || it.startsWith("udp://") }

  fun create(context: Context, channel: Channel, assumeMime: String? = null, proxy: ProxyConfig? = null): Prepared {
    val userAgent = channel.headers.entries.firstOrNull { it.key.equals("user-agent", ignoreCase = true) }?.value
    val http = DefaultHttpDataSource.Factory()
      .setAllowCrossProtocolRedirects(true)
      .setConnectTimeoutMs(15_000)
      .setReadTimeoutMs(15_000)
      .setDefaultRequestProperties(channel.headers.filterKeys { !it.equals("user-agent", ignoreCase = true) })
    userAgent?.let(http::setUserAgent)

    val item = MediaItem.Builder().setUri(channel.streamUrl)
    (assumeMime ?: guessMimeType(channel.streamUrl))?.let(item::setMimeType)

    var drmManager: DrmSessionManager? = null
    val license = channel.drmLicense?.trim().orEmpty()
    when (channel.drmType?.lowercase()) {
      null, "" -> Unit
      "widevine" -> {
        if (!schemeSupported(C.WIDEVINE_UUID)) return Prepared.Unsupported("This device cannot play Widevine protected channels.")
        if (license.isEmpty()) return Prepared.Unsupported("This protected channel has no licence URL.")
        item.setDrmConfiguration(licenseConfig(C.WIDEVINE_UUID, license, channel))
      }
      "playready" -> {
        if (!schemeSupported(C.PLAYREADY_UUID)) {
          return Prepared.Unsupported("This device cannot play PlayReady protected channels. Most Android phones only support Widevine.")
        }
        if (license.isEmpty()) return Prepared.Unsupported("This protected channel has no licence URL.")
        item.setDrmConfiguration(licenseConfig(C.PLAYREADY_UUID, license, channel))
      }
      "clearkey" -> {
        if (license.isEmpty()) return Prepared.Unsupported("This protected channel has no keys.")
        if (ClearKey.isUrl(license)) {
          item.setDrmConfiguration(licenseConfig(C.CLEARKEY_UUID, license, channel))
        } else {
          val json = ClearKey.licenseJson(license) ?: return Prepared.Unsupported("The keys for this channel are not valid.")
          item.setDrmConfiguration(MediaItem.DrmConfiguration.Builder(C.CLEARKEY_UUID).build())
          drmManager = DefaultDrmSessionManager.Builder()
            .setUuidAndExoMediaDrmProvider(C.CLEARKEY_UUID, FrameworkMediaDrm.DEFAULT_PROVIDER)
            .build(LocalMediaDrmCallback(json))
        }
      }
      else -> return Prepared.Unsupported("This channel uses an unknown protection type.")
    }

    val proxied: OkHttpDataSource.Factory? = proxy?.let { config ->
      val client = Proxies.apply(
        okhttp3.OkHttpClient.Builder()
          .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
          .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS),
        config,
      ).build()
      OkHttpDataSource.Factory(client)
        .setDefaultRequestProperties(channel.headers.filterKeys { !it.equals("user-agent", ignoreCase = true) })
        .also { f -> userAgent?.let { f.setUserAgent(it) } }
    }
    val base: androidx.media3.datasource.DataSource.Factory = proxied ?: http
    val factory = DefaultMediaSourceFactory(context).setDataSourceFactory(DefaultDataSource.Factory(context, base))
    val manager = drmManager
    if (manager != null) {
      factory.setDrmSessionManagerProvider { manager }
    } else if (proxied != null) {
      factory.setDrmSessionManagerProvider(DefaultDrmSessionManagerProvider().apply { setDrmHttpDataSourceFactory(proxied) })
    }
    return Prepared.Ready(factory.createMediaSource(item.build()))
  }

  private fun licenseConfig(uuid: UUID, license: String, channel: Channel) =

    MediaItem.DrmConfiguration.Builder(uuid)
      .setLicenseUri(license)
      .setLicenseRequestHeaders(channel.drmHeaders)
      .setMultiSession(true)
      .build()

  private fun schemeSupported(uuid: UUID) =
    try { MediaDrm.isCryptoSchemeSupported(uuid) } catch (_: Exception) { false }
}
