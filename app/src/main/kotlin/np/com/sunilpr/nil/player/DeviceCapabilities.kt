package np.com.sunilpr.nil.player

import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaCodecInfo.CodecCapabilities
import android.media.MediaCodecList
import android.view.Display

object DeviceCapabilities {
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

  val hasDolbyVisionDecoder: Boolean by lazy {
    videoDecoders().any { info -> info.supportedTypes.any { it.equals("video/dolby-vision", ignoreCase = true) } }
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

  @Suppress("DEPRECATION")
  fun hdrFormats(context: Context): List<String> = try {
    val display = (context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager).getDisplay(Display.DEFAULT_DISPLAY)
    display?.hdrCapabilities?.supportedHdrTypes?.toList().orEmpty().mapNotNull {
      when (it) {
        Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> "Dolby Vision"
        Display.HdrCapabilities.HDR_TYPE_HDR10 -> "HDR10"
        Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> "HDR10+"
        Display.HdrCapabilities.HDR_TYPE_HLG -> "HLG"
        else -> null
      }
    }
  } catch (_: Exception) {
    emptyList()
  }
}
