package np.com.sunilpr.nil.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.IBinder
import np.com.sunilpr.nil.MainActivity
import np.com.sunilpr.nil.R

interface BackgroundControls {
  val title: String
  val isPlaying: Boolean
  val isBuffering: Boolean
  val canStep: Boolean
  fun play()
  fun pause()
  fun next()
  fun previous()
  fun setChangeListener(listener: (() -> Unit)?)
}

class PlaybackService : Service() {
  private var session: MediaSession? = null
  private var controls: BackgroundControls? = null

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    instance = this
    getSystemService(NotificationManager::class.java)
      .createNotificationChannel(NotificationChannel(CHANNEL, "Background playback", NotificationManager.IMPORTANCE_LOW))
    session = MediaSession(this, "NilPlayer").apply {
      setCallback(object : MediaSession.Callback() {
        override fun onPlay() { controls?.play() }
        override fun onPause() { controls?.pause() }
        override fun onStop() { controls?.pause() }
        override fun onSkipToNext() { controls?.next() }
        override fun onSkipToPrevious() { controls?.previous() }
      })
      isActive = true
    }
    bind(pending)
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_PLAY -> controls?.play()
      ACTION_PAUSE -> controls?.pause()
      ACTION_NEXT -> controls?.next()
      ACTION_PREVIOUS -> controls?.previous()
    }
    try {
      startForeground(NOTIFICATION_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
    } catch (_: IllegalStateException) {
      stopSelf()
    } catch (_: SecurityException) {
      stopSelf()
    }
    return START_NOT_STICKY
  }

  override fun onDestroy() {
    if (instance === this) instance = null
    controls?.setChangeListener(null)
    controls = null
    session?.run {
      isActive = false
      release()
    }
    session = null
    super.onDestroy()
  }

  private fun bind(next: BackgroundControls?) {
    if (controls === next) return
    controls?.setChangeListener(null)
    controls = next
    next?.setChangeListener { refresh() }
    refresh()
  }

  private fun refresh() {
    val current = session ?: return
    val c = controls
    var actions = PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_STOP
    if (c?.canStep == true) actions = actions or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS
    val state = when {
      c == null -> PlaybackState.STATE_NONE
      c.isPlaying -> PlaybackState.STATE_PLAYING
      c.isBuffering -> PlaybackState.STATE_BUFFERING
      else -> PlaybackState.STATE_PAUSED
    }
    current.setPlaybackState(
      PlaybackState.Builder()
        .setActions(actions)
        .setState(state, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
        .build(),
    )
    current.setMetadata(
      MediaMetadata.Builder()
        .putString(MediaMetadata.METADATA_KEY_TITLE, c?.title.orEmpty().ifBlank { getString(R.string.app_name) })
        .putString(MediaMetadata.METADATA_KEY_ARTIST, getString(R.string.app_name))
        .build(),
    )
    getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification())
  }

  private fun action(icon: Int, label: String, action: String, code: Int): Notification.Action {
    val intent = PendingIntent.getService(
      this, code,
      Intent(this, PlaybackService::class.java).setAction(action),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    return Notification.Action.Builder(Icon.createWithResource(this, icon), label, intent).build()
  }

  private fun buildNotification(): Notification {
    val c = controls
    val open = PendingIntent.getActivity(
      this, 0,
      Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
      PendingIntent.FLAG_IMMUTABLE,
    )
    val builder = Notification.Builder(this, CHANNEL)
      .setSmallIcon(R.drawable.ic_play)
      .setContentTitle(c?.title.orEmpty().ifBlank { getString(R.string.app_name) })
      .setContentText(if (c?.isPlaying == true) "Playing in the background" else "Paused")
      .setContentIntent(open)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setVisibility(Notification.VISIBILITY_PUBLIC)
    if (android.os.Build.VERSION.SDK_INT >= 31) builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)

    val compact = mutableListOf<Int>()
    var index = 0
    if (c?.canStep == true) {
      builder.addAction(action(R.drawable.ic_previous, "Previous channel", ACTION_PREVIOUS, 1))
      compact += index++
    }
    if (c?.isPlaying == true) {
      builder.addAction(action(R.drawable.ic_pause, "Pause", ACTION_PAUSE, 2))
    } else {
      builder.addAction(action(R.drawable.ic_play, "Play", ACTION_PLAY, 3))
    }
    compact += index++
    if (c?.canStep == true) {
      builder.addAction(action(R.drawable.ic_next, "Next channel", ACTION_NEXT, 4))
      compact += index++
    }

    val style = Notification.MediaStyle().setShowActionsInCompactView(*compact.toIntArray())
    session?.let { style.setMediaSession(it.sessionToken) }
    return builder.setStyle(style).build()
  }

  companion object {
    private const val CHANNEL = "background_playback"
    private const val NOTIFICATION_ID = 1
    private const val ACTION_PLAY = "np.com.sunilpr.nil.action.BG_PLAY"
    private const val ACTION_PAUSE = "np.com.sunilpr.nil.action.BG_PAUSE"
    private const val ACTION_NEXT = "np.com.sunilpr.nil.action.BG_NEXT"
    private const val ACTION_PREVIOUS = "np.com.sunilpr.nil.action.BG_PREVIOUS"

    @Volatile private var instance: PlaybackService? = null
    @Volatile private var pending: BackgroundControls? = null

    fun attach(controls: BackgroundControls) {
      pending = controls
      instance?.bind(controls)
    }

    fun detach() {
      pending = null
      instance?.bind(null)
    }
  }
}
