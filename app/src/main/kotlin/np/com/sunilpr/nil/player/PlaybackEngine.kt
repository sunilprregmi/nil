package np.com.sunilpr.nil.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import np.com.sunilpr.nil.data.AspectMode
import np.com.sunilpr.nil.data.Channel

data class TrackOption(val label: String, val selected: Boolean, val playing: Boolean = false, val info: Boolean = false, val select: () -> Unit = {})
data class TrackSection(val title: String, val options: List<TrackOption>)

abstract class PlaybackEngine {
  var playing by mutableStateOf(false); protected set
  var buffering by mutableStateOf(true); protected set

  var error by mutableStateOf<String?>(null); protected set
  var retryIn by mutableStateOf<Int?>(null); protected set
  var autoRetrySeconds = 5
  var aspect by mutableFloatStateOf(16f / 9f); protected set
  var sections by mutableStateOf<List<TrackSection>>(emptyList()); protected set

  var stats by mutableStateOf<List<Pair<String, String>>>(emptyList()); protected set
  var statsEnabled = false

  var position by mutableLongStateOf(0L); protected set
  var duration by mutableLongStateOf(0L); protected set
  var seekable by mutableStateOf(false); protected set
  var canSeek by mutableStateOf(false); protected set
  var buffered by mutableLongStateOf(0L); protected set
  var speed by mutableFloatStateOf(1f); protected set
  var scaling by mutableStateOf(AspectMode.RATIO_16_9); protected set

  var notice by mutableStateOf<String?>(null); protected set
  fun consumeNotice() { notice = null }

  open fun setBoost(gain: Float) {}

  open fun snapshot(bitmap: android.graphics.Bitmap, done: (Boolean) -> Unit) = done(false)

  abstract fun seekTo(positionMs: Long)
  abstract fun changeSpeed(value: Float)
  abstract fun changeScaling(mode: AspectMode)

  open fun updateProgress() {}

  open fun setVideoEnabled(enabled: Boolean) {}

  abstract fun load(channel: Channel)
  abstract fun retry()
  abstract fun play()
  abstract fun pause()
  abstract fun release()

  @Composable abstract fun Video(modifier: Modifier)
}
