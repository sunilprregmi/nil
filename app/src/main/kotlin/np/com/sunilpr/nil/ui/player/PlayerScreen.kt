@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui.player

import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import np.com.sunilpr.nil.ui.predictiveBackPanel
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import np.com.sunilpr.nil.NilApp
import np.com.sunilpr.nil.R
import np.com.sunilpr.nil.data.accentScheme
import np.com.sunilpr.nil.data.AspectMode
import np.com.sunilpr.nil.data.BufferSize
import np.com.sunilpr.nil.data.Channel
import np.com.sunilpr.nil.data.DecoderMode
import np.com.sunilpr.nil.data.OrientationLock
import np.com.sunilpr.nil.data.PlaybackOptions
import np.com.sunilpr.nil.data.ResumeMode
import np.com.sunilpr.nil.data.ambientPlayback
import np.com.sunilpr.nil.data.aspectMode
import np.com.sunilpr.nil.data.backgroundAudio
import np.com.sunilpr.nil.data.bufferSize
import np.com.sunilpr.nil.data.decoderMode
import np.com.sunilpr.nil.data.orientationLock
import np.com.sunilpr.nil.data.phoneDolbyDecoder
import np.com.sunilpr.nil.data.playbackOptions
import np.com.sunilpr.nil.data.proxyConfig
import np.com.sunilpr.nil.data.setAmbientPlayback
import np.com.sunilpr.nil.data.setDecoderMode
import np.com.sunilpr.nil.data.setOrientationLock
import np.com.sunilpr.nil.data.tunneledPlayback
import np.com.sunilpr.nil.data.volumeBoost
import np.com.sunilpr.nil.player.DisplayFixups
import np.com.sunilpr.nil.player.Media3Engine
import np.com.sunilpr.nil.player.PlaybackEngine
import np.com.sunilpr.nil.player.PlaybackService
import np.com.sunilpr.nil.player.ResumeStore

private val mainHandler = Handler(Looper.getMainLooper())
private var pendingOrientationReset: Runnable? = null

private class Loaded(val channel: Channel?, val proxy: np.com.sunilpr.nil.data.ProxyConfig?)

private class Setup(val tunneling: Boolean, val phoneDolby: Boolean, val aspect: AspectMode, val orientation: OrientationLock, val decoder: DecoderMode, val buffer: BufferSize, val ambient: Boolean, val boost: Boolean, val background: Boolean, val options: PlaybackOptions)

@Composable
fun PlayerScreen(channelId: Long, onBack: () -> Unit, sample: Channel? = null, sampleProxy: np.com.sunilpr.nil.data.ProxyConfig? = null, server: Int = 0) {
  val context = LocalContext.current
  val repository = remember { (context.applicationContext as NilApp).repository }
  val scope = rememberCoroutineScope()
  var currentId by rememberSaveable(channelId) { mutableLongStateOf(channelId) }

  val setup by produceState<Setup?>(null) {
    val app = context.applicationContext
    value = Setup(app.tunneledPlayback().first(), app.phoneDolbyDecoder().first(), app.aspectMode().first(), app.orientationLock().first(), app.decoderMode().first(), app.bufferSize().first(), app.ambientPlayback().first(), app.volumeBoost().first(), app.backgroundAudio().first(), app.playbackOptions().first())
  }

  val loaded by produceState<Loaded?>(null, currentId) {
    val found = sample ?: repository.getChannel(currentId)
    val proxy = if (sampleProxy != null) sampleProxy else if (found != null && found.providerId > 0) repository.getProvider(found.providerId)?.proxyConfig() else null
    value = Loaded(if (currentId == channelId) found?.onServer(server) else found, proxy)
  }
  val accent by produceState<np.com.sunilpr.nil.data.AccentScheme?>(null) { value = context.accentScheme().first() }
  val ready = if (accent == null) null else setup

  MaterialExpressiveTheme(colorScheme = remember(accent) { np.com.sunilpr.nil.ui.theme.colorSchemeFor(context, accent ?: np.com.sunilpr.nil.data.AccentScheme.MATERIAL_YOU, true) }, motionScheme = MotionScheme.expressive()) {
   CompositionLocalProvider(LocalContentColor provides Color.White) {
    val channel = loaded?.channel
    val proxy = loaded?.proxy
    when {
      ready == null || loaded == null -> Box(Modifier.fillMaxSize().background(Color.Black), Alignment.Center) { ContainedLoadingIndicator() }
      channel == null -> Box(Modifier.fillMaxSize().background(Color.Black).padding(32.dp), Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
          Text("This channel no longer exists.", color = Color.White, style = MaterialTheme.typography.titleMedium)
          Button(onClick = onBack, shapes = ButtonDefaults.shapes()) { Text("Back") }
        }
      }
      channel.streamUrl.isBlank() -> NoStream(channel, sample != null, onStep = { forward ->
        scope.launch {
          val id = if (forward) repository.nextChannelId(channel) else repository.previousChannelId(channel)
          if (id != null) currentId = id
        }
      }, onBack = onBack)
      else -> {
        var neighbours by remember { mutableStateOf<Triple<Long, Long?, Long?>?>(null) }
        LaunchedEffect(channel.id) {
          neighbours = Triple(channel.id, repository.previousChannelId(channel), repository.nextChannelId(channel))
        }
        PlayerContent(
        channel,
        ready.tunneling,
        ready.phoneDolby,
        ready.aspect,
        ready.orientation,
        ready.decoder,
        ready.buffer,
        ready.ambient,
        ready.boost,
        ready.background,
        ready.options,
        proxy,
        sample != null,
        onSelect = { currentId = it },
        onStep = { forward ->
          val known = neighbours?.takeIf { it.first == channel.id }
          if (known != null) {
            (if (forward) known.third else known.second)?.let { currentId = it }
          } else {
            scope.launch {
              val id = if (forward) repository.nextChannelId(channel) else repository.previousChannelId(channel)
              if (id != null) currentId = id
            }
          }
        },
        onBack = onBack,
      )
      }
    }
   }
  }
}

@Composable
private fun PlayerContent(
  channel: Channel,
  tunneling: Boolean,
  phoneDolby: Boolean,
  defaultAspect: AspectMode,
  savedOrientation: OrientationLock,
  savedDecoder: DecoderMode,
  buffer: BufferSize,
  ambientSaved: Boolean,
  boostOn: Boolean,
  backgroundOn: Boolean,
  options: PlaybackOptions,
  proxy: np.com.sunilpr.nil.data.ProxyConfig?,
  isSample: Boolean,
  onSelect: (Long) -> Unit,
  onStep: (forward: Boolean) -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val activity = remember(context) { context.findActivity() }
  val view = LocalView.current
  val scope = rememberCoroutineScope()
  val latestStep by rememberUpdatedState(onStep)

  var aspectMode by rememberSaveable { mutableStateOf(defaultAspect) }

  var decoder by rememberSaveable { mutableStateOf(savedDecoder) }
  val providerName by produceState("", channel.providerId) {
    value = (context.applicationContext as NilApp).repository.getProvider(channel.providerId)?.name.orEmpty()
  }
  val engine = remember(decoder, proxy) {
    Media3Engine(context, tunneling, phoneDolby, aspectMode, decoder, buffer, options.skipSilence, options.frameRateCheck, options.rememberAudio, proxy, options.dv7AsHdr10)
  }
  SideEffect { engine.autoRetrySeconds = options.autoRetrySeconds }
  val buffering = engine.buffering
  val isPlaying = engine.playing
  val error = engine.error
  val videoAspect = engine.aspect

  var controlsVisible by remember { mutableStateOf(true) }
  var interaction by remember { mutableIntStateOf(0) }
  var locked by rememberSaveable { mutableStateOf(false) }
  var showTracks by remember { mutableStateOf(false) }
  var showChannels by remember { mutableStateOf(false) }
  var showStats by rememberSaveable { mutableStateOf(false) }

  var orientationLock by rememberSaveable { mutableStateOf(savedOrientation) }
  var showMore by remember { mutableStateOf(false) }
  var ambientOn by rememberSaveable { mutableStateOf(ambientSaved) }
  var hud by remember { mutableStateOf<Hud?>(null) }
  var hudJob by remember { mutableStateOf<Job?>(null) }
  var scrub by remember { mutableStateOf<Long?>(null) }
  var holding by remember { mutableStateOf(false) }
  var inPip by remember { mutableStateOf(activity?.isInPictureInPictureMode == true) }
  val hasPip = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) }
  val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
  val gestureInsets = WindowInsets.systemGestures
  val layoutDirection = LocalLayoutDirection.current

  DisposableEffect(engine) {
    onDispose { engine.release() }
  }
  LaunchedEffect(engine, channel.id) {
    scrub = null
    engine.changeScaling(aspectMode)
    engine.load(channel)
  }
  LaunchedEffect(engine, showStats) { engine.statsEnabled = showStats }
  var serviceFailed by remember { mutableStateOf(false) }
  val backgroundActive = backgroundOn && !serviceFailed
  DisposableEffect(backgroundOn, engine) {
    val intent = android.content.Intent(context, PlaybackService::class.java)
    var started = false
    if (backgroundOn) {
      PlaybackService.attach(engine.mediaControls(steps = !isSample, onStep = { latestStep(it) }))
      try {
        androidx.core.content.ContextCompat.startForegroundService(context, intent)
        started = true
      } catch (_: IllegalStateException) {
        serviceFailed = true
      } catch (_: SecurityException) {
        serviceFailed = true
      }
    }
    onDispose {
      PlaybackService.detach()
      if (started) context.stopService(intent)
    }
  }
  var sleepAt by remember { mutableLongStateOf(0L) }
  var sleepMinutes by remember { mutableIntStateOf(0) }
  LaunchedEffect(sleepAt) {
    if (sleepAt > 0L) {
      delay((sleepAt - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L))
      engine.pause()
      sleepAt = 0L
      sleepMinutes = 0
      controlsVisible = true
    }
  }
  LaunchedEffect(engine) {
    while (true) {
      engine.updateProgress()
      delay(500)
    }
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner, engine, backgroundActive) {
    var wasPlaying = false
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_STOP ->
          if (backgroundActive) engine.setVideoEnabled(false)
          else { wasPlaying = engine.playing || engine.buffering; engine.pause() }
        Lifecycle.Event.ON_START -> {
          if (backgroundActive) engine.setVideoEnabled(true)
          else if (wasPlaying && engine.error == null) engine.play()
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  DisposableEffect(activity) {
    val window = activity?.window
    val controller = window?.let { WindowCompat.getInsetsController(it, view) }
    controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    val lightStatus = controller?.isAppearanceLightStatusBars
    val lightNav = controller?.isAppearanceLightNavigationBars
    controller?.isAppearanceLightStatusBars = false
    controller?.isAppearanceLightNavigationBars = false
    controller?.hide(WindowInsetsCompat.Type.systemBars())
    view.keepScreenOn = true
    DisplayFixups.forVideo(activity, true)

    pendingOrientationReset?.let { mainHandler.removeCallbacks(it) }
    val before = activity?.resources?.configuration?.orientation
    onDispose {
      lightStatus?.let { controller.isAppearanceLightStatusBars = it }
      lightNav?.let { controller.isAppearanceLightNavigationBars = it }
      DisplayFixups.forVideo(activity, false)
      if (!np.com.sunilpr.nil.ui.theme.ImmersiveState.enabled) controller?.show(WindowInsetsCompat.Type.systemBars())
      view.keepScreenOn = false
      activity?.requestedOrientation =
        if (before == Configuration.ORIENTATION_LANDSCAPE) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

      pendingOrientationReset = Runnable { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
        .also { mainHandler.postDelayed(it, 800) }
      window?.let {
        val params = it.attributes
        params.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        it.attributes = params
      }
    }
  }

  fun pipParams(autoEnter: Boolean): PictureInPictureParams {
    val aspect = (aspectMode.ratio ?: videoAspect).coerceIn(0.5f, 2.35f)
    val builder = PictureInPictureParams.Builder()
      .setAspectRatio(Rational((aspect * 1000).roundToInt(), 1000))
    if (android.os.Build.VERSION.SDK_INT >= 31) builder.setAutoEnterEnabled(autoEnter)
    return builder.build()
  }
  LaunchedEffect(isPlaying, videoAspect, aspectMode, error) {
    if (hasPip) activity?.setPictureInPictureParams(pipParams(autoEnter = isPlaying && error == null && options.autoPip))
  }
  DisposableEffect(activity) {
    val consumer = Consumer<PictureInPictureModeChangedInfo> { inPip = it.isInPictureInPictureMode }
    activity?.addOnPictureInPictureModeChangedListener(consumer)
    onDispose {
      activity?.removeOnPictureInPictureModeChangedListener(consumer)
      if (hasPip && android.os.Build.VERSION.SDK_INT >= 31) {
        activity?.setPictureInPictureParams(PictureInPictureParams.Builder().setAutoEnterEnabled(false).build())
      }
    }
  }
  // Android 10 and 11 have no auto-enter, so enter picture-in-picture when the user leaves
  val leaveToPip by rememberUpdatedState(hasPip && isPlaying && error == null && options.autoPip)
  DisposableEffect(activity) {
    val onLeave = Runnable {
      if (android.os.Build.VERSION.SDK_INT < 31 && leaveToPip) activity?.enterPictureInPictureMode(pipParams(autoEnter = false))
    }
    activity?.addOnUserLeaveHintListener(onLeave)
    onDispose { activity?.removeOnUserLeaveHintListener(onLeave) }
  }
  val resumable = engine.seekable && engine.duration > 0
  var resumeAt by remember(channel.streamUrl) { mutableStateOf<Long?>(null) }
  LaunchedEffect(engine, channel.streamUrl, resumable) {
    if (!resumable || options.resume == ResumeMode.OFF) return@LaunchedEffect
    val saved = ResumeStore.get(context, channel.streamUrl)
    if (saved > 10_000L && saved < engine.duration - 15_000L) {
      if (options.resume == ResumeMode.ON) engine.seekTo(saved) else resumeAt = saved
    }
  }
  LaunchedEffect(engine, channel.streamUrl) {
    if (options.resume == ResumeMode.OFF) return@LaunchedEffect
    while (true) {
      delay(5_000)
      if (engine.seekable && engine.playing && resumeAt == null) {
        ResumeStore.put(context, channel.streamUrl, engine.position, engine.duration)
      }
    }
  }
  DisposableEffect(engine, channel.streamUrl) {
    onDispose {
      if (options.resume != ResumeMode.OFF && engine.seekable && resumeAt == null && engine.position > 0) {
        ResumeStore.put(context, channel.streamUrl, engine.position, engine.duration)
      }
    }
  }
  resumeAt?.let { position ->
    AlertDialog(
      onDismissRequest = { resumeAt = null },
      title = { Text("Resume playback?") },
      text = { Text("Continue from ${formatTime(position)}?") },
      confirmButton = { TextButton(onClick = { engine.seekTo(position); resumeAt = null }) { Text("Resume") } },
      dismissButton = { TextButton(onClick = { ResumeStore.remove(context, channel.streamUrl); resumeAt = null }) { Text("Start over") } },
    )
  }
  LaunchedEffect(inPip) { if (inPip) { showTracks = false; showChannels = false; showMore = false } }
  LaunchedEffect(locked) {
    if (locked) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
    else applyOrientation(activity, orientationLock)
  }

  val recentRepository = remember { (context.applicationContext as NilApp).repository }
  LaunchedEffect(channel.id, isPlaying, options.keepRecent) {
    if (options.keepRecent && isPlaying && !isSample && channel.id > 0) recentRepository.recordPlayed(recentRepository.getChannel(channel.id) ?: channel)
  }

  LaunchedEffect(controlsVisible, isPlaying, showTracks, showMore, interaction, scrub != null, locked) {
    if (controlsVisible && (isPlaying || locked) && !showTracks && !showMore && scrub == null) {
      delay(4000)
      controlsVisible = false
    }
  }

  BackHandler(enabled = locked) { controlsVisible = true }
  var backProgress by remember { mutableFloatStateOf(0f) }
  androidx.activity.compose.PredictiveBackHandler(enabled = (showChannels || showTracks || showMore) && !locked) { events ->
    try {
      events.collect { backProgress = it.progress }
      showChannels = false
      showTracks = false
      showMore = false
    } finally {
      backProgress = 0f
    }
  }
  val cornerInset = np.com.sunilpr.nil.ui.rememberCornerInset()

  val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
  val maxVolume = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
  var brightness by remember {
    mutableFloatStateOf(
      activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f }
        ?: (Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f),
    )
  }
  var volume by remember { mutableFloatStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC) / maxVolume.toFloat()) }

  var boost by remember { mutableFloatStateOf(0f) }
  LaunchedEffect(engine) { engine.setBoost(1f + boost) }

  fun showHud(value: Hud) {
    hudJob?.cancel()
    hud = value
    hudJob = scope.launch { delay(800); hud = null }
  }
  fun adjust(kind: HudKind, delta: Float) {
    if (kind == HudKind.BRIGHTNESS) {
      brightness = (brightness + delta).coerceIn(0.01f, 1f)
      activity?.window?.let {
        val params = it.attributes
        params.screenBrightness = brightness
        it.attributes = params
      }
      showHud(Hud(kind, brightness))
    } else {
      val cap = if (boostOn) 1.25f else 1f
      val total = (volume + boost + delta).coerceIn(0f, cap)
      volume = minOf(total, 1f)
      boost = (total - 1f).coerceAtLeast(0f)
      audio.setStreamVolume(AudioManager.STREAM_MUSIC, (volume * maxVolume).roundToInt(), 0)
      engine.setBoost(1f + boost)
      showHud(Hud(kind, total / cap, text = "${(total * 100).roundToInt()}", boosted = boost > 0f))
    }
  }
  LaunchedEffect(serviceFailed) {
    if (serviceFailed) showHud(Hud(HudKind.MESSAGE, text = "Background playback is not available right now"))
  }
  LaunchedEffect(engine.notice) {
    engine.notice?.let { showHud(Hud(HudKind.MESSAGE, text = it)); engine.consumeNotice() }
  }
  val skipMs = options.skipSeconds * 1000L
  var seekTotal by remember { mutableLongStateOf(0L) }
  var seekAt by remember { mutableLongStateOf(0L) }
  fun skip(deltaMs: Long) {
    if (!engine.canSeek) return
    val now = android.os.SystemClock.uptimeMillis()
    seekTotal = if (now - seekAt < 1000L && (seekTotal > 0L) == (deltaMs > 0L)) seekTotal + deltaMs else deltaMs
    seekAt = now
    engine.seekTo(engine.position + deltaMs)
    val seconds = abs(seekTotal) / 1000L
    showHud(Hud(HudKind.MESSAGE, text = if (seekTotal > 0L) "+$seconds s" else "-$seconds s"))
  }
  fun setAspect(mode: AspectMode) {
    aspectMode = mode
    engine.changeScaling(mode)
    showHud(Hud(HudKind.MESSAGE, text = mode.label))
  }
  fun rotate() {
    val choice = when {
      orientationLock != OrientationLock.NONE -> OrientationLock.NONE
      landscape -> OrientationLock.LANDSCAPE
      else -> OrientationLock.PORTRAIT
    }
    orientationLock = choice
    scope.launch { context.applicationContext.setOrientationLock(choice) }
    activity?.requestedOrientation =
      if (choice == OrientationLock.NONE) ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
      else ActivityInfo.SCREEN_ORIENTATION_LOCKED
    showHud(Hud(HudKind.MESSAGE, text = if (choice == OrientationLock.NONE) "Auto-rotate" else "Rotation locked"))
  }
  fun togglePlay() { if (engine.playing) engine.pause() else engine.play() }

  Box(Modifier.fillMaxSize().background(Color.Black)) {
    if (ambientOn && !inPip) AmbientGlow(engine)
    val forced = aspectMode.ratio
    key(engine) {
      engine.Video(if (forced == null) Modifier.fillMaxSize() else Modifier.align(Alignment.Center).aspectRatio(forced))
    }

    if (!inPip) {
      Box(
        Modifier
          .fillMaxSize()
          .pointerInput(engine, locked, options.doubleTapSeek, options.holdSpeed, skipMs) {
            var lastSeekAt = 0L
            var lastZone = 0
            var previousSpeed = 1f
            fun zoneOf(x: Float) = when {
              x < size.width / 3f -> -1
              x > size.width * 2 / 3f -> 1
              else -> 0
            }
            detectTapGestures(
              onPress = {
                tryAwaitRelease()
                if (holding) {
                  holding = false
                  engine.changeSpeed(previousSpeed)
                }
              },
              onLongPress = if (locked || !options.holdSpeed) null else { _ ->
                previousSpeed = engine.speed
                holding = true
                engine.changeSpeed(2f)
              },
              onTap = { at ->
                val zone = zoneOf(at.x)
                val now = android.os.SystemClock.uptimeMillis()
                when {
                  showMore -> showMore = false
                  showChannels -> showChannels = false
                  showTracks -> showTracks = false
                  !locked && options.doubleTapSeek && zone != 0 && zone == lastZone && now - lastSeekAt < 1000L -> {
                    lastSeekAt = now
                    skip(if (zone < 0) -skipMs else skipMs)
                  }
                  else -> controlsVisible = !controlsVisible
                }
              },
              onDoubleTap = if (locked || !options.doubleTapSeek) null else { at ->
                val zone = zoneOf(at.x)
                if (zone == 0) {
                  togglePlay()
                } else {
                  lastZone = zone
                  lastSeekAt = android.os.SystemClock.uptimeMillis()
                  skip(if (zone < 0) -skipMs else skipMs)
                }
              },
            )
          }
          .pointerInput(engine, locked) {
            if (locked) return@pointerInput
            var kind = HudKind.VOLUME
            var center = false
            var pipDrag = 0f
            detectVerticalDragGestures(
              onDragStart = { start ->
                center = hasPip && start.x > size.width / 3f && start.x < size.width * 2 / 3f
                pipDrag = 0f
                kind = if (start.x < size.width / 2) HudKind.BRIGHTNESS else HudKind.VOLUME

                volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC) / maxVolume.toFloat()
              },
              onDragEnd = {
                if (center && pipDrag > size.height * 0.12f) {
                  try { activity?.enterPictureInPictureMode(pipParams(false)) } catch (_: IllegalStateException) {}
                }
              },
            ) { change, dragY ->
              if (center) {
                change.consume()
                pipDrag += dragY
                return@detectVerticalDragGestures
              }
              val allowed = if (kind == HudKind.BRIGHTNESS) options.brightnessGesture else options.volumeGesture
              if (!allowed) return@detectVerticalDragGestures
              change.consume()
              adjust(kind, -dragY / size.height * 1.3f)
            }
          }
          .pointerInput(engine, locked, options.swipeChannels, landscape) {
            if (locked) return@pointerInput
            val edge = maxOf(
              gestureInsets.getLeft(this, layoutDirection),
              gestureInsets.getRight(this, layoutDirection),
              24.dp.roundToPx(),
            ) + 12.dp.roundToPx()
            var moved = 0f
            var fromEdge = false
            detectHorizontalDragGestures(
              onDragStart = { start ->
                moved = 0f
                fromEdge = start.x < edge || start.x > size.width - edge
              },
              onDragEnd = {
                if (!fromEdge && engine.seekable && engine.duration > 0) {
                  if (abs(moved) > size.width * 0.03f) {
                    val delta = (moved / size.width * 90_000f).toLong()
                    engine.seekTo((engine.position + delta).coerceIn(0L, engine.duration))
                    showHud(Hud(HudKind.MESSAGE, text = (if (delta > 0) "+" else "−") + "${abs(delta) / 1000}s"))
                  }
                } else if (!fromEdge && !isSample && options.swipeChannels && abs(moved) > size.width * 0.12f) {
                  val forward = moved < 0
                  showHud(Hud(HudKind.MESSAGE, text = if (forward) "Next channel" else "Previous channel"))
                  latestStep(forward)
                }
              },
              onDragCancel = {},
            ) { change, dragX ->
              if (!fromEdge) change.consume()
              moved += dragX
            }
          }
          .pointerInput(engine, locked) {
            if (locked) return@pointerInput
            awaitEachGesture {
              awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
              var zoom = 1f
              var done = false
              do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.count { it.pressed } >= 2) {
                  zoom *= event.calculateZoom()
                  event.changes.forEach { it.consume() }
                  if (!done && (zoom > 1.15f || zoom < 0.87f)) {
                    done = true
                    setAspect(if (zoom > 1f) AspectMode.ZOOM else AspectMode.FIT)
                  }
                }
              } while (event.changes.any { it.pressed })
            }
          },
      )
    }

    if (buffering && error == null) {
      ContainedLoadingIndicator(Modifier.align(Alignment.Center).size(88.dp))
    }

    val errorOverlay: @Composable BoxScope.() -> Unit = {
      error?.let { message ->
        Box(
          Modifier.align(Alignment.TopCenter).fillMaxWidth().fillMaxHeight(0.5f).padding(start = 32.dp, end = 32.dp, bottom = 60.dp),
          contentAlignment = Alignment.BottomCenter,
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(message, color = Color.White, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
            engine.retryIn?.let {
              Text("Trying again in $it s", color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
            }
          }
        }
        if (!inPip && !locked) {
          TransportRow(
            middle = if (engine.retryIn != null) Transport.COUNTDOWN else Transport.RETRY,
            canStep = !isSample,
            onStep = onStep,
            onMiddle = engine::retry,
            modifier = Modifier.align(Alignment.Center),
          )
        }
      }
    }

    if (!inPip) {
      AnimatedVisibility(
        visible = controlsVisible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize(),
      ) {
        if (locked) {
          LockedControls(onUnlock = { locked = false; interaction++ })
        } else {
          PlayerControls(
            title = channel.name,
            group = channel.group,
            logoUrl = channel.logoUrl,
            providerName = providerName,
            engine = engine,
            showCentre = error == null,
            showPlay = !buffering,
            landscape = landscape,
            isSample = isSample,
            scrub = scrub,
            onScrub = { scrub = it },
            onScrubEnd = { scrub?.let(engine::seekTo); scrub = null },
            onBack = onBack,
            onStep = { interaction++; onStep(it) },
            skipMs = skipMs,
            onSkip = { interaction++; skip(it) },
            onPlayPause = { interaction++; togglePlay() },
            onLock = { locked = true; interaction++ },
            onAspect = { interaction++; setAspect(AspectMode.entries[(aspectMode.ordinal + 1) % AspectMode.entries.size]) },
            onTracks = { showTracks = true; controlsVisible = false },
            orientation = orientationLock,
            onRotate = { interaction++; rotate() },
            onChannels = { showChannels = true; controlsVisible = false },
            onMore = { showMore = true; controlsVisible = true },
          )
        }
      }
      hud?.let { PlayerHud(it) }
      if (holding) HoldBadge(Modifier.align(Alignment.TopCenter))
      if (showStats) {
        StatsOverlay(engine.stats, Modifier.align(Alignment.TopStart).playerInsets().padding(start = 12.dp + cornerInset, top = 26.dp + cornerInset))
      }
      errorOverlay()
      AnimatedVisibility(
        visible = showTracks,
        enter = if (landscape) slideInHorizontally { it } else slideInVertically { it },
        exit = if (landscape) slideOutHorizontally { it } else slideOutVertically { it },
        modifier = Modifier.align(if (landscape) Alignment.CenterEnd else Alignment.BottomCenter).predictiveBackPanel(bottom = !landscape) { backProgress },
      ) {
        TrackPanel(engine.sections)
      }
      AnimatedVisibility(
        visible = showChannels,
        enter = if (landscape) slideInHorizontally { it } else slideInVertically { it },
        exit = if (landscape) slideOutHorizontally { it } else slideOutVertically { it },
        modifier = Modifier.align(if (landscape) Alignment.CenterEnd else Alignment.BottomCenter).predictiveBackPanel(bottom = !landscape) { backProgress },
      ) {
        ChannelPanel(
          providerId = channel.providerId,
          currentId = channel.id,
          currentGroup = channel.group,
          onSelect = onSelect,
        )
      }
      AnimatedVisibility(
        visible = showMore,
        enter = if (landscape) slideInHorizontally { it } else slideInVertically { it },
        exit = if (landscape) slideOutHorizontally { it } else slideOutVertically { it },
        modifier = Modifier.align(if (landscape) Alignment.CenterEnd else Alignment.BottomCenter).predictiveBackPanel(bottom = !landscape) { backProgress },
      ) {
        MorePanel(
          recording = engine.seekable,
          hasPip = hasPip,
          sleepMinutes = sleepMinutes,
          onSleep = {
            sleepMinutes = it
            sleepAt = if (it == 0) 0L else android.os.SystemClock.elapsedRealtime() + it * 60_000L
            showHud(Hud(HudKind.MESSAGE, text = if (it == 0) "Sleep timer off" else "Pausing in $it min"))
          },
          statsOn = showStats,
          onStats = { showStats = !showStats },
          ambientOn = ambientOn,
          onAmbient = {
            ambientOn = !ambientOn
            scope.launch { context.applicationContext.setAmbientPlayback(ambientOn) }
          },
          decoder = decoder,
          onDecoder = {
            decoder = it
            scope.launch { context.applicationContext.setDecoderMode(it) }
          },
          speed = engine.speed,
          onSpeed = { engine.changeSpeed(it) },
          onPip = {
            try { activity?.enterPictureInPictureMode(pipParams(false)) } catch (_: IllegalStateException) {}
          },
          onClose = { showMore = false },
        )
      }
    } else {
      errorOverlay()
    }
  }
}

@Composable
private fun HoldBadge(modifier: Modifier) {
  Surface(
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.secondaryContainer,
    modifier = modifier.playerInsets().padding(top = 56.dp),
  ) {
    Row(
      Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(painterResource(R.drawable.ic_forward), null, Modifier.size(20.dp))
      Text("2× speed", style = MaterialTheme.typography.titleMediumEmphasized)
    }
  }
}

@Composable
private fun NoStream(channel: Channel, isSample: Boolean, onStep: (Boolean) -> Unit, onBack: () -> Unit) {
  Box(Modifier.fillMaxSize().background(Color.Black)) {
    Box(Modifier.align(Alignment.TopStart).playerInsets().padding(8.dp)) {
      TopButton(R.drawable.ic_back, "Back", onBack)
    }
    Box(
      Modifier.align(Alignment.TopCenter).fillMaxWidth().fillMaxHeight(0.5f).padding(start = 32.dp, end = 32.dp, bottom = 60.dp),
      contentAlignment = Alignment.BottomCenter,
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(channel.name, color = Color.White, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
          "This playlist lists the channel without a stream URL, so there is nothing to play.",
          color = Color.White.copy(alpha = 0.7f),
          textAlign = TextAlign.Center,
          style = MaterialTheme.typography.bodyMedium,
        )
      }
    }
    TransportRow(Transport.DISABLED, canStep = !isSample, onStep = onStep, onMiddle = {}, modifier = Modifier.align(Alignment.Center))
  }
}

private fun applyOrientation(activity: ComponentActivity?, choice: OrientationLock) {
  activity?.requestedOrientation = when (choice) {
    OrientationLock.NONE -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
    OrientationLock.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    OrientationLock.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    OrientationLock.REVERSE_PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT
    OrientationLock.REVERSE_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
  }
}

private tailrec fun Context.findActivity(): ComponentActivity? = when (this) {
  is ComponentActivity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}

@Composable
private fun AmbientGlow(engine: PlaybackEngine) {
  var edges by remember(engine) { mutableStateOf<List<Color>?>(null) }
  LaunchedEffect(engine) {
    val bitmap = android.graphics.Bitmap.createBitmap(8, 8, android.graphics.Bitmap.Config.ARGB_8888)
    while (true) {
      delay(1000)
      if (!engine.playing) continue
      engine.snapshot(bitmap) { ok ->
        if (!ok) return@snapshot
        fun average(x0: Int, x1: Int, y0: Int, y1: Int): Color {
          var r = 0; var g = 0; var b = 0; var n = 0
          for (x in x0 until x1) for (y in y0 until y1) {
            val c = bitmap.getPixel(x, y)
            r += android.graphics.Color.red(c); g += android.graphics.Color.green(c); b += android.graphics.Color.blue(c); n++
          }
          return Color(r / n, g / n, b / n)
        }
        edges = listOf(average(0, 8, 0, 4), average(0, 8, 4, 8), average(0, 4, 0, 8), average(4, 8, 0, 8))
      }
    }
  }
  val colors = edges ?: return
  val spec = androidx.compose.animation.core.tween<Color>(900)
  val top by androidx.compose.animation.animateColorAsState(colors[0], spec, label = "top")
  val bottom by androidx.compose.animation.animateColorAsState(colors[1], spec, label = "bottom")
  val left by androidx.compose.animation.animateColorAsState(colors[2], spec, label = "left")
  val right by androidx.compose.animation.animateColorAsState(colors[3], spec, label = "right")
  Box(
    Modifier
      .fillMaxSize()
      .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(top.copy(alpha = 0.55f), bottom.copy(alpha = 0.55f))))
      .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(left.copy(alpha = 0.35f), right.copy(alpha = 0.35f)))),
  )
}
