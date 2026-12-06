@file:OptIn(markerClass = [UnstableApi::class])

package np.com.sunilpr.nil.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import java.util.Locale
import kotlin.math.roundToInt

/** Every playable audio track, in the order the Tracks panel lists them. */
internal fun audioTracks(tracks: Tracks): List<Pair<Tracks.Group, Int>> =
  tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }.flatMap { group ->
    (0 until group.length).filter { group.isTrackSupported(it) }.map { group to it }
  }

internal fun audioChoice(format: Format, index: Int) = AudioChoice(
  language = format.language?.takeIf { it.isNotBlank() && it != C.LANGUAGE_UNDETERMINED },
  label = format.label?.takeIf { it.isNotBlank() },
  channels = format.channelCount,
  mime = format.sampleMimeType,
  id = format.id,
  index = index,
)

internal fun buildMedia3Sections(
  player: ExoPlayer,
  tracks: Tracks,
  params: TrackSelectionParameters,
  onUserSwitch: () -> Unit = {},
  onAudioPicked: (AudioChoice?) -> Unit = {},
): List<TrackSection> {
  fun hasOverride(type: Int) = params.overrides.values.any { it.type == type }

  fun section(title: String, type: Int, neutralLabel: String, disableForNeutral: Boolean, minTracks: Int, noun: String = title.lowercase(Locale.ROOT)): TrackSection? {
    val groups = tracks.groups.filter { it.type == type }
    val entries = groups.flatMap { group ->
      (0 until group.length).filter { group.isTrackSupported(it) }.map { group to it }
    }
    if (entries.size < minTracks) {

      val none = if (type == C.TRACK_TYPE_TEXT) "No subtitles in this stream" else "No $noun track in this stream"
      return TrackSection(title, listOf(TrackOption(none, false, info = true)))
    }
    val used = HashMap<String, Int>()
    val options = mutableListOf<TrackOption>()
    val disabled = type in params.disabledTrackTypes
    val neutralSelected =
      if (disableForNeutral) groups.none { it.isSelected } || disabled
      else !hasOverride(type) && !disabled

    val playing: Format? = when (type) {
      C.TRACK_TYPE_VIDEO -> player.videoFormat
      C.TRACK_TYPE_AUDIO -> player.audioFormat
      else -> null
    }
    // Adaptive streams mark every variant of the group as selected, so the variant that is actually
    // playing is found from the renderer's format: by id, else by size/layout and the closest bitrate.
    val selectedIdx = entries.indices.filter { entries[it].first.isTrackSelected(entries[it].second) }
    fun format(i: Int) = entries[i].first.getTrackFormat(entries[i].second)
    fun sameKind(f: Format, p: Format) = when (type) {
      C.TRACK_TYPE_VIDEO -> f.width == p.width && f.height == p.height
      C.TRACK_TYPE_AUDIO -> f.channelCount == p.channelCount && f.sampleMimeType == p.sampleMimeType && f.language == p.language
      else -> false
    }
    val playingIndex: Int? =
      if (playing == null) selectedIdx.singleOrNull()
      else selectedIdx.firstOrNull { format(it).id != null && format(it).id == playing.id }
        ?: selectedIdx.filter { sameKind(format(it), playing) }.minByOrNull { kotlin.math.abs(format(it).bitrate - playing.bitrate) }
        ?: selectedIdx.singleOrNull()
    val current = playingIndex?.let { IndexedValue(it, entries[it]) }
    val neutralText = if (!disableForNeutral && neutralSelected && current != null) {
      "$neutralLabel · ${label(type, current.value.first.getTrackFormat(current.value.second), current.index + 1)}"
    } else neutralLabel
    options += TrackOption(neutralText, neutralSelected) {
      onUserSwitch()
      if (type == C.TRACK_TYPE_AUDIO) onAudioPicked(null)
      val builder = player.trackSelectionParameters.buildUpon().clearOverridesOfType(type)
      player.trackSelectionParameters = builder.setTrackTypeDisabled(type, disableForNeutral).build()
    }
    entries.forEachIndexed { number, (group, index) ->

      val base = label(type, group.getTrackFormat(index), number + 1)
      val count = (used[base] ?: 0) + 1
      used[base] = count
      val text = if (count > 1) "$base ($count)" else base
      val active = playingIndex == number && !disabled

      options += TrackOption(text, active && (disableForNeutral || hasOverride(type)), active) {
        onUserSwitch()
        if (type == C.TRACK_TYPE_AUDIO) onAudioPicked(audioChoice(group.getTrackFormat(index), number))
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
          .setTrackTypeDisabled(type, false)
          .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index))
          .build()
      }
    }
    return TrackSection(title, options)
  }

  return listOfNotNull(
    section("Video", C.TRACK_TYPE_VIDEO, "Auto", disableForNeutral = false, minTracks = 1),
    section("Audio", C.TRACK_TYPE_AUDIO, "Auto", disableForNeutral = false, minTracks = 1),
    section("Subtitles", C.TRACK_TYPE_TEXT, "Off", disableForNeutral = true, minTracks = 1),
  )
}

private fun label(type: Int, format: Format, number: Int): String = when (type) {
  C.TRACK_TYPE_VIDEO -> buildList {
    add(if (format.height > 0) "${format.height}p" else "Video $number")
    if (format.frameRate > 0) add("${format.frameRate.roundToInt()} fps")
    if (format.bitrate >= 1_000_000) add(String.format(Locale.US, "%.1f Mbps", format.bitrate / 1_000_000f))
    else if (format.bitrate > 0) add("${(format.bitrate / 1000f).roundToInt().coerceAtLeast(1)} kbps")
  }.joinToString(" · ")
  C.TRACK_TYPE_AUDIO -> buildList {
    add(languageName(format.label, format.language, "Audio $number"))
    channelText(format.channelCount)?.let(::add)
    codecName(format.sampleMimeType)?.let(::add)
  }.joinToString(" · ")
  else -> languageName(format.label, format.language, "Subtitles $number")
}

internal fun languageName(label: String?, language: String?, fallback: String): String {
  label?.takeIf { it.isNotBlank() }?.let { return it }
  val code = language?.takeIf { it.isNotBlank() && it != C.LANGUAGE_UNDETERMINED && it != "und" }
  val display = code?.let { Locale.forLanguageTag(it).displayLanguage }?.takeIf { it.isNotBlank() && it != code }
  return display?.replaceFirstChar { it.titlecase() } ?: fallback
}

internal fun channelText(count: Int) = when {
  count <= 0 -> null
  count == 1 -> "Mono"
  count == 2 -> "Stereo"
  count == 6 -> "5.1"
  count == 8 -> "7.1"
  else -> "$count ch"
}

private fun codecName(mime: String?) = when (mime) {
  MimeTypes.AUDIO_AC3 -> "AC-3"
  MimeTypes.AUDIO_E_AC3, MimeTypes.AUDIO_E_AC3_JOC -> "E-AC-3"
  MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_HD, MimeTypes.AUDIO_DTS_EXPRESS -> "DTS"
  MimeTypes.AUDIO_TRUEHD -> "TrueHD"
  MimeTypes.AUDIO_AAC -> "AAC"
  MimeTypes.AUDIO_MPEG, MimeTypes.AUDIO_MPEG_L2 -> "MP3"
  MimeTypes.AUDIO_OPUS -> "Opus"
  else -> null
}
