@file:OptIn(markerClass = [UnstableApi::class])

package np.com.sunilpr.nil.player

import android.content.Context
import android.media.audiofx.LoudnessEnhancer
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import java.util.Locale
import kotlin.math.log10
import kotlin.math.roundToInt
import np.com.sunilpr.nil.data.AspectMode
import np.com.sunilpr.nil.data.Channel

class Media3Engine(
  private val context: Context,
  tunneling: Boolean = false,
  preferPhoneAudio: Boolean = false,
  initialScaling: AspectMode = AspectMode.RATIO_16_9,
  decoder: np.com.sunilpr.nil.data.DecoderMode = np.com.sunilpr.nil.data.DecoderMode.HW,
  buffer: np.com.sunilpr.nil.data.BufferSize = np.com.sunilpr.nil.data.BufferSize.DEFAULT,
  skipSilence: Boolean = false,
  frameRateCheck: Boolean = false,
  private val rememberAudio: Boolean = true,
  private val proxy: np.com.sunilpr.nil.data.ProxyConfig? = null,
  dv7AsHdr10: Boolean = false,
) : PlaybackEngine() {
  private val player: ExoPlayer = StreamFactory.createPlayer(context, preferPhoneAudio, decoder, buffer, dv7AsHdr10)
  private var channel: Channel? = null

  private val guesses = listOf(MimeTypes.APPLICATION_M3U8, MimeTypes.APPLICATION_MPD)
  private var guess = -1
  private val decoderMode = decoder
  private var decoderName = ""
  private var enhancer: LoudnessEnhancer? = null
  private var gain = 1f
  private var view: PlayerView? = null

  private var switchedAt = 0L

  private var pendingAudio: AudioChoice? = null

  private var reconnects = 0

  private var controlsChanged: (() -> Unit)? = null

  private val retryHandler = android.os.Handler(android.os.Looper.getMainLooper())

  private val countdown = object : Runnable {
    override fun run() {
      val left = retryIn ?: return
      if (left <= 1) {
        retryIn = null
        retry()
      } else {
        retryIn = left - 1
        retryHandler.postDelayed(this, 1_000L)
      }
    }
  }

  private fun scheduleAutoRetry(e: PlaybackException) {
    cancelAutoRetry()
    if (autoRetrySeconds <= 0 || e.errorCode !in 2000..2999) return
    retryIn = autoRetrySeconds
    retryHandler.postDelayed(countdown, 1_000L)
  }

  private fun cancelAutoRetry() {
    retryHandler.removeCallbacks(countdown)
    retryIn = null
  }

  private val listener = object : Player.Listener {
    override fun onPlaybackStateChanged(state: Int) {
      buffering = state == Player.STATE_BUFFERING
      controlsChanged?.invoke()
      if (state == Player.STATE_READY) { error = null; reconnects = 0; cancelAutoRetry() }
    }

    override fun onAudioSessionIdChanged(audioSessionId: Int) = attachEnhancer(audioSessionId)
    override fun onIsPlayingChanged(isPlaying: Boolean) {
      playing = isPlaying
      controlsChanged?.invoke()
    }
    override fun onTracksChanged(tracks: Tracks) {
      restoreAudio(tracks)
      refreshSections()
    }
    override fun onTrackSelectionParametersChanged(parameters: TrackSelectionParameters) = refreshSections()

    override fun onVideoSizeChanged(size: VideoSize) {
      if (size.width > 0 && size.height > 0) aspect = size.width * size.pixelWidthHeightRatio / size.height
    }

    override fun onPlayerError(e: PlaybackException) {
      val current = channel
      val recentSwitch = android.os.SystemClock.elapsedRealtime() - switchedAt < 15_000
      when {
        recentSwitch && (e.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ||
          e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
          e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
          e.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED) -> {
          switchedAt = 0L
          player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .build()
          player.seekToDefaultPosition()
          player.prepare()
          notice = "That track is not available. Back to Auto."
        }

        e.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW -> {
          player.seekToDefaultPosition()
          player.prepare()
        }

        (e.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
          e.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ||
          e.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED) &&
          current != null && StreamFactory.isFormatUnknown(current) && guess + 1 < guesses.size -> {
          guess++
          start()
        }

        (e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
          e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
          e.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED) && reconnects < 3 -> {
          reconnects++
          buffering = true
          retryHandler.removeCallbacksAndMessages(null)
          retryHandler.postDelayed({ if (channel === current) start() }, 2_000L * reconnects)
        }
        else -> {
          error = describe(e)
          scheduleAutoRetry(e)
        }
      }
    }
  }

  init {
    player.addAnalyticsListener(object : AnalyticsListener {
      override fun onVideoDecoderInitialized(
        eventTime: AnalyticsListener.EventTime,
        decoderName: String,
        initializedTimestampMs: Long,
        initializationDurationMs: Long,
      ) {
        this@Media3Engine.decoderName = decoderName
      }

      override fun onVideoInputFormatChanged(
        eventTime: AnalyticsListener.EventTime,
        format: androidx.media3.common.Format,
        decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?,
      ) = refreshSections()

      override fun onAudioInputFormatChanged(
        eventTime: AnalyticsListener.EventTime,
        format: androidx.media3.common.Format,
        decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?,
      ) = refreshSections()
    })
    scaling = initialScaling
    player.setSkipSilenceEnabled(skipSilence)
    player.setVideoChangeFrameRateStrategy(
      if (frameRateCheck) C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS else C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF,
    )
    player.addListener(listener)
    attachEnhancer(player.audioSessionId)

    if (tunneling && DeviceCapabilities.supportsTunneling) {
      (player.trackSelector as? DefaultTrackSelector)?.let {
        it.setParameters(it.buildUponParameters().setTunnelingEnabled(true))
      }
    }
  }

  private fun refreshSections() {
    sections = buildMedia3Sections(
      player,
      player.currentTracks,
      player.trackSelectionParameters,
      onUserSwitch = { switchedAt = android.os.SystemClock.elapsedRealtime() },
      onAudioPicked = { choice ->
        pendingAudio = null
        val current = channel
        if (rememberAudio && current != null) AudioMemory.put(context, current, choice)
      },
    )
  }

  private fun restoreAudio(tracks: Tracks) {
    val saved = pendingAudio ?: return
    val available = audioTracks(tracks)
    if (available.isEmpty()) return
    pendingAudio = null
    val found = matchAudio(saved, available.mapIndexed { number, (group, index) -> audioChoice(group.getTrackFormat(index), number) }) ?: return
    val (group, index) = available[found]
    switchedAt = android.os.SystemClock.elapsedRealtime()
    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
      .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
      .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index))
      .build()
  }

  private fun attachEnhancer(sessionId: Int) {
    try {
      enhancer?.release()
      enhancer = null
      if (sessionId != C.AUDIO_SESSION_ID_UNSET) enhancer = LoudnessEnhancer(sessionId)
      applyBoost()
    } catch (_: Exception) {
      enhancer = null
    }
  }

  private fun applyBoost() {
    try {
      val e = enhancer ?: return
      if (gain <= 1f) {
        e.enabled = false
      } else {
        e.setTargetGain((2000 * log10(gain.toDouble())).roundToInt())
        e.enabled = true
      }
    } catch (_: Exception) {}
  }

  override fun snapshot(bitmap: android.graphics.Bitmap, done: (Boolean) -> Unit) = copyFrame(view?.videoSurfaceView, bitmap, done)

  override fun setBoost(gain: Float) {
    this.gain = gain
    applyBoost()
  }

  override fun seekTo(positionMs: Long) {
    if (!canSeek) return
    position = positionMs.coerceIn(0L, duration)
    player.seekTo(position)
  }

  override fun changeSpeed(value: Float) {
    speed = value
    player.setPlaybackSpeed(value)
  }

  override fun changeScaling(mode: AspectMode) { scaling = mode }

  override fun updateProgress() {
    duration = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L
    position = player.currentPosition.coerceAtLeast(0L)
    canSeek = duration > 0 && player.isCurrentMediaItemSeekable
    seekable = canSeek && !player.isCurrentMediaItemLive
    buffered = player.bufferedPosition.coerceAtLeast(0L)
    if (statsEnabled) stats = buildStats()
  }

  private fun buildStats(): List<Pair<String, String>> = buildList {
    add("Engine" to "Media3 · ${decoderMode.label}")
    if (decoderName.isNotEmpty()) add("Decoder" to decoderName)
    player.videoFormat?.let { v ->
      add("Video" to buildString {
        if (v.width > 0) append("${v.width}×${v.height}")
        if (v.frameRate > 0) append(" @ ${v.frameRate.roundToInt()} fps")
      }.trim())
      add("Video codec" to (v.codecs ?: v.sampleMimeType ?: "?"))
      if (v.bitrate > 0) add("Video bitrate" to String.format(Locale.US, "%.2f Mbps", v.bitrate / 1_000_000f))
    }
    player.audioFormat?.let { a ->
      add("Audio" to listOfNotNull(
        a.sampleMimeType?.removePrefix("audio/"),
        channelText(a.channelCount),
        a.sampleRate.takeIf { it > 0 }?.let { "$it Hz" },
      ).joinToString(" · "))
    }
    add("Buffer" to String.format(Locale.US, "%.1f s", player.totalBufferedDuration / 1000f))
    player.videoDecoderCounters?.let { add("Dropped frames" to it.droppedBufferCount.toString()) }
    val bps = DefaultBandwidthMeter.getSingletonInstance(context).bitrateEstimate
    if (bps > 0) add("Bandwidth" to String.format(Locale.US, "%.1f Mbps", bps / 1_000_000f))
  }

  fun mediaControls(steps: Boolean, onStep: (forward: Boolean) -> Unit): BackgroundControls = object : BackgroundControls {
    override val title: String get() = channel?.name.orEmpty()
    override val isPlaying: Boolean get() = playing
    override val isBuffering: Boolean get() = buffering
    override val canStep: Boolean = steps
    override fun play() = this@Media3Engine.play()
    override fun pause() = this@Media3Engine.pause()
    override fun next() = onStep(true)
    override fun previous() = onStep(false)
    override fun setChangeListener(listener: (() -> Unit)?) { controlsChanged = listener }
  }

  override fun load(channel: Channel) {
    this.channel = channel
    controlsChanged?.invoke()
    changeSpeed(1f)
    seekable = false
    canSeek = false
    position = 0L
    duration = 0L
    buffered = 0L
    sections = emptyList()
    guess = -1
    reconnects = 0
    retryHandler.removeCallbacksAndMessages(null)
    retryIn = null

    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
      .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
      .build()
    start()
  }

  override fun retry() {
    guess = -1
    reconnects = 0
    start()
  }

  private var multicastLock: android.net.wifi.WifiManager.MulticastLock? = null

  private fun updateMulticast(url: String) {
    if (!url.startsWith("udp://", ignoreCase = true)) {
      releaseMulticast()
      return
    }
    if (multicastLock != null) return
    try {
      val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager
      multicastLock = wifi?.createMulticastLock("nil-udp")?.apply {
        setReferenceCounted(false)
        acquire()
      }
    } catch (_: Exception) {
      multicastLock = null
    }
  }

  private fun releaseMulticast() {
    try { multicastLock?.takeIf { it.isHeld }?.release() } catch (_: Exception) {}
    multicastLock = null
  }

  private fun start() {
    val current = channel ?: return
    updateMulticast(current.streamUrl)
    pendingAudio = if (rememberAudio) AudioMemory.get(context, current) else null
    cancelAutoRetry()
    error = null
    buffering = true
    when (val prepared = StreamFactory.create(context, current, guesses.getOrNull(guess), proxy)) {
      is Prepared.Unsupported -> {
        player.stop()
        player.clearMediaItems()
        error = prepared.message
        buffering = false
      }
      is Prepared.Ready -> {
        player.setMediaSource(prepared.source)
        player.prepare()
        player.playWhenReady = true
      }
    }
  }

  override fun setVideoEnabled(enabled: Boolean) {
    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
      .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, !enabled)
      .build()
  }

  override fun play() = player.play()
  override fun pause() = player.pause()

  override fun release() {
    controlsChanged = null
    retryHandler.removeCallbacksAndMessages(null)
    retryIn = null
    releaseMulticast()
    player.removeListener(listener)
    try { enhancer?.release() } catch (_: Exception) {}
    enhancer = null
    player.release()
  }

  @Composable
  override fun Video(modifier: Modifier) {
    AndroidView(
      factory = { ctx ->
        PlayerView(ctx).apply {
          useController = false
          setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
          this.player = this@Media3Engine.player
          view = this
        }
      },
      update = { it.resizeMode = resizeMode(scaling) },
      onRelease = { it.player = null; if (view === it) view = null },
      modifier = modifier,
    )
  }

  private fun resizeMode(mode: AspectMode) = when {
    mode == AspectMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    mode == AspectMode.STRETCH || mode.ratio != null -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
  }

  private fun describe(e: PlaybackException): String = when {
    e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
      e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
      "Cannot reach the stream. Check your connection."
    e.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
      (e.cause as? HttpDataSource.InvalidResponseCodeException)?.let { "The server refused the stream (HTTP ${it.responseCode})." }
        ?: "The server refused the stream."
    e.errorCode in 6000..6999 -> "Could not unlock this protected channel. The keys or licence may be wrong or expired."
    e.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
      e.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
      e.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ||
      e.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ->
      "This device cannot decode the stream."
    e.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
      e.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
      e.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ||
      e.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ->
      "The stream format is not supported."
    else -> "Playback failed."
  }
}
