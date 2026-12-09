package np.com.sunilpr.nil.player

import android.media.MediaCodecInfo.CodecCapabilities
import android.media.MediaCodecList

object DeviceCapabilities {
  val isOneUi: Boolean by lazy { android.os.Build.MANUFACTURER.equals("samsung", ignoreCase = true) }

  private fun videoDecoders() = try {
    MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { !it.isEncoder }
  } catch (_: Exception) {
    emptyList()
  }

  val supportsTunneling: Boolean by lazy {
    videoDecoders().any { info ->
      info.supportedTypes.any { type ->
        type.startsWith("video/") &&
          runCatching { info.getCapabilitiesForType(type).isFeatureSupported(CodecCapabilities.FEATURE_TunneledPlayback) }
            .getOrDefault(false)
      }
    }
  }

  val dolbyAudioFormats: List<String> by lazy {
    val types = videoDecoders().flatMap { it.supportedTypes.toList() }.map { it.lowercase() }.toSet()
    listOfNotNull(
      "Dolby Digital".takeIf { "audio/ac3" in types },
      "Dolby Digital Plus".takeIf { "audio/eac3" in types },
      "Dolby Atmos".takeIf { "audio/eac3-joc" in types },
      "Dolby AC-4".takeIf { "audio/ac4" in types },
      "TrueHD".takeIf { "audio/true-hd" in types },
    )
  }
}
