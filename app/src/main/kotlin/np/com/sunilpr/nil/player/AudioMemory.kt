package np.com.sunilpr.nil.player

import android.content.Context
import np.com.sunilpr.nil.data.Channel
import org.json.JSONObject

/** What identifies an audio track from one play of a channel to the next. */
data class AudioChoice(
  val language: String?,
  val label: String?,
  val channels: Int,
  val mime: String?,
  val id: String?,
  val index: Int,
)

/**
 * The position in [tracks] that best matches [saved], or null to leave the player's own choice.
 * A track with a language or name only matches by one of those, so a changed stream never switches to another language.
 */
fun matchAudio(saved: AudioChoice, tracks: List<AudioChoice>): Int? {
  val pool = if (saved.language != null || saved.label != null) {
    tracks.indices.filter {
      (saved.label != null && tracks[it].label == saved.label) || (saved.language != null && tracks[it].language == saved.language)
    }
  } else {
    tracks.indices.filter { saved.id != null && tracks[it].id == saved.id }
      .ifEmpty { listOfNotNull(saved.index.takeIf { it in tracks.indices }) }
  }
  return pool.maxByOrNull {
    val t = tracks[it]
    (if (t.label == saved.label) 16 else 0) +
      (if (t.language == saved.language) 8 else 0) +
      (if (t.channels == saved.channels) 4 else 0) +
      (if (t.mime == saved.mime) 2 else 0) +
      (if (t.id == saved.id) 1 else 0)
  }
}

/** The last audio track picked, kept per provider and channel. Channel ids are not used: a playlist refresh replaces them. */
object AudioMemory {
  private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("audio_tracks", Context.MODE_PRIVATE)

  private fun key(channel: Channel) = "${channel.providerId}\n${channel.group}\n${channel.name}"

  fun get(context: Context, channel: Channel): AudioChoice? {
    val text = prefs(context).getString(key(channel), null) ?: return null
    return try {
      val json = JSONObject(text)
      fun string(name: String) = if (json.has(name)) json.getString(name) else null
      AudioChoice(string("language"), string("label"), json.getInt("channels"), string("mime"), string("id"), json.getInt("index"))
    } catch (_: Exception) {
      null
    }
  }

  /** A null [choice] forgets the channel (the user picked Auto). */
  fun put(context: Context, channel: Channel, choice: AudioChoice?) {
    val edit = prefs(context).edit()
    if (choice == null) {
      edit.remove(key(channel))
    } else {
      val json = JSONObject()
        .putOpt("language", choice.language)
        .putOpt("label", choice.label)
        .put("channels", choice.channels)
        .putOpt("mime", choice.mime)
        .putOpt("id", choice.id)
        .put("index", choice.index)
      edit.putString(key(channel), json.toString())
    }
    edit.apply()
  }

  fun clear(context: Context) {
    prefs(context).edit().clear().apply()
  }
}
