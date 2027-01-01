@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)

package np.com.sunilpr.nil.ui.player

import androidx.annotation.DrawableRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.roundToInt
import np.com.sunilpr.nil.R
import np.com.sunilpr.nil.data.OrientationLock
import np.com.sunilpr.nil.player.PlaybackEngine
import np.com.sunilpr.nil.ui.ScrollingText
import np.com.sunilpr.nil.ui.channels.channelInitials

internal enum class HudKind { BRIGHTNESS, VOLUME, MESSAGE }
internal data class Hud(val kind: HudKind, val fraction: Float = 0f, val text: String = "", val boosted: Boolean = false)

internal fun formatTime(ms: Long): String {
  val total = ms / 1000
  val h = total / 3600
  val m = total / 60 % 60
  val s = total % 60
  return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s) else String.format(Locale.ROOT, "%02d:%02d", m, s)
}

@Composable
internal fun PlayerControls(
  title: String,
  group: String,
  logoUrl: String?,
  providerName: String,
  engine: PlaybackEngine,
  showCentre: Boolean,
  showPlay: Boolean,
  landscape: Boolean,
  isSample: Boolean,
  scrub: Long?,
  onScrub: (Long) -> Unit,
  onScrubEnd: () -> Unit,
  onBack: () -> Unit,
  onStep: (forward: Boolean) -> Unit,
  skipMs: Long,
  onSkip: (Long) -> Unit,
  onPlayPause: () -> Unit,
  onLock: () -> Unit,
  onAspect: () -> Unit,
  onTracks: () -> Unit,
  orientation: OrientationLock,
  onRotate: () -> Unit,
  onChannels: () -> Unit,
  onMore: () -> Unit,
) {
  val density = LocalDensity.current
  val layoutDirection = LocalLayoutDirection.current
  val gestures = WindowInsets.systemGestures
  val gestureStart = with(density) { gestures.getLeft(density, layoutDirection).toDp() }
  val gestureEnd = with(density) { gestures.getRight(density, layoutDirection).toDp() }
  val sideGap = 8.dp
  val edgeScale = 0.2f
  val cornerInset = np.com.sunilpr.nil.ui.rememberCornerInset()
  Box(
    Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          0f to Color.Black.copy(alpha = 0.7f),
          0.25f to Color.Transparent,
          0.6f to Color.Transparent,
          1f to Color.Black.copy(alpha = 0.85f),
        ),
      ),
  ) {
  Box(
    Modifier
      .fillMaxSize()
      .playerInsets()
      .padding(start = maxOf(sideGap, gestureStart) * edgeScale, end = maxOf(sideGap, gestureEnd) * edgeScale, top = 8.dp, bottom = 8.dp)
      .padding(horizontal = cornerInset * edgeScale, vertical = cornerInset),
  ) {
    Column(Modifier.align(Alignment.TopStart).fillMaxWidth()) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      TopButton(R.drawable.ic_back, "Back", onBack)
      np.com.sunilpr.nil.ui.CircleImage(logoUrl, R.drawable.logo_tv, Modifier.size(56.dp), initials = channelInitials(title))
      Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
        ScrollingText(title, color = Color.White, style = MaterialTheme.typography.titleLargeEmphasized)
        ScrollingText(
          listOf(providerName, group).filter { it.isNotBlank() }.joinToString(" · "),
          color = Color.White.copy(alpha = 0.7f),
          style = MaterialTheme.typography.bodyMedium,
        )
      }
      if (!isSample) TopButton(R.drawable.ic_list, "Channels and categories", onChannels)
      TopButton(R.drawable.ic_more, "More", onMore)
    }
    }

    Column(Modifier.align(Alignment.BottomCenter).then(if (landscape) Modifier.fillMaxWidth() else Modifier.widthIn(max = 720.dp).fillMaxWidth())) {
      Timeline(engine, scrub, onScrub, onScrubEnd)

      Row(Modifier.fillMaxWidth()) {
        Tool(R.drawable.ic_lock, "Lock", onLock)
        Tool(R.drawable.ic_aspect, "Aspect", onAspect)
        Tool(R.drawable.ic_tracks, "Tracks", onTracks)
        Tool(if (orientation != OrientationLock.NONE) R.drawable.ic_rotate_lock else R.drawable.ic_rotate, "Rotate", onRotate, active = orientation != OrientationLock.NONE)
      }
    }
  }
    if (showCentre) {
      TransportRow(
        middle = when {
          !showPlay -> Transport.LOADING
          engine.playing -> Transport.PAUSE
          else -> Transport.PLAY
        },
        canStep = !isSample,
        onStep = onStep,
        onMiddle = onPlayPause,
        modifier = Modifier.align(Alignment.Center),
      )
    }
  }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun Timeline(engine: PlaybackEngine, scrub: Long?, onScrub: (Long) -> Unit, onScrubEnd: () -> Unit) {
  val canSeek = engine.canSeek
  val total = engine.duration
  val shown = scrub ?: engine.position
  fun fraction(ms: Long) = if (total > 0) (ms.toFloat() / total).coerceIn(0f, 1f) else 0f
  val played = if (canSeek) fraction(shown) else 1f
  val buffered = fraction(engine.buffered)

  Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(formatTime(shown), color = Color.White, style = MaterialTheme.typography.labelLarge)
    if (total > 0) Text(formatTime(total), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelLarge)
  }
  val sliderState = androidx.compose.runtime.remember { androidx.compose.material3.SliderState() }
  if (sliderState.value != played) sliderState.value = played
  Slider(
    state = sliderState,
    onValueChange = { onScrub((it * total).toLong()) },
    onValueChangeFinished = onScrubEnd,
    enabled = canSeek,
    modifier = Modifier.padding(horizontal = 8.dp),
    track = { state ->
      Box(contentAlignment = Alignment.Center) {
        // Buffer sits behind the stock track, whose unplayed part is see-through.
        Box(Modifier.matchParentSize().clip(CircleShapeFull).background(Color.White.copy(alpha = 0.2f))) {
          Box(Modifier.fillMaxWidth(buffered).fillMaxHeight().background(Color.White.copy(alpha = 0.4f)))
        }
        androidx.compose.material3.SliderDefaults.Track(
          sliderState = state,
          enabled = canSeek,
          colors = androidx.compose.material3.SliderDefaults.colors(
            inactiveTrackColor = Color.Transparent,
            disabledInactiveTrackColor = Color.Transparent,
          ),
        )
      }
    },
  )
}

internal enum class Transport { PLAY, PAUSE, LOADING, RETRY, COUNTDOWN, DISABLED }

@Composable
internal fun TransportRow(
  middle: Transport,
  canStep: Boolean,
  onStep: (forward: Boolean) -> Unit,
  onMiddle: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val landscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
  Row(
    modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(if (landscape) 64.dp else 32.dp),
  ) {
    if (canStep) SideButton(R.drawable.ic_previous, "Previous channel") { onStep(false) }
    when (middle) {
      Transport.LOADING -> Spacer(Modifier.size(88.dp))
      Transport.COUNTDOWN -> ContainedLoadingIndicator(
        Modifier.size(88.dp).clip(CircleShapeFull).clickable(onClickLabel = "Retry now", onClick = onMiddle),
      )
      else -> {
        val (icon, label) = when (middle) {
          Transport.PAUSE -> R.drawable.ic_pause to "Pause"
          Transport.RETRY -> R.drawable.ic_refresh to "Retry"
          else -> R.drawable.ic_play to "Play"
        }
        FilledIconButton(onClick = onMiddle, enabled = middle != Transport.DISABLED, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(88.dp)) {
          Icon(painterResource(icon), label, Modifier.size(44.dp))
        }
      }
    }
    if (canStep) SideButton(R.drawable.ic_next, "Next channel") { onStep(true) }
  }
}

private val CircleShapeFull = androidx.compose.foundation.shape.CircleShape

@Composable
internal fun TopButton(@DrawableRes icon: Int, label: String, onClick: () -> Unit) {
  IconButton(onClick = onClick, shapes = IconButtonDefaults.shapes()) {
    Icon(painterResource(icon), label, tint = Color.White)
  }
}

@Composable
private fun SideButton(@DrawableRes icon: Int, label: String, onClick: () -> Unit) {
  FilledTonalIconButton(onClick = onClick, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(60.dp)) {
    Icon(painterResource(icon), label, Modifier.size(28.dp))
  }
}

@Composable
private fun RowScope.Tool(@DrawableRes icon: Int, label: String, onClick: () -> Unit, onLongClick: (() -> Unit)? = null, badge: Boolean = false, active: Boolean = false) {
  Column(
    Modifier
      .weight(1f)
      .clip(MaterialTheme.shapes.large)
      .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick)
      .padding(vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Box {
      Icon(painterResource(icon), null, tint = if (active) MaterialTheme.colorScheme.primary else Color.White)
      if (badge) {
        Icon(painterResource(R.drawable.ic_lock), null, tint = Color.White, modifier = Modifier.size(12.dp).align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp))
      }
    }
    Text(label, color = if (active) MaterialTheme.colorScheme.primary else Color.White, style = MaterialTheme.typography.labelSmall, maxLines = 1)
  }
}

@Composable
internal fun LockedControls(onUnlock: () -> Unit) {
  Box(Modifier.fillMaxSize().playerInsets().padding(24.dp).padding(np.com.sunilpr.nil.ui.rememberCornerInset())) {
    androidx.compose.material3.Surface(
      shape = CircleShapeFull,
      color = MaterialTheme.colorScheme.secondaryContainer,
      modifier = Modifier.align(Alignment.BottomCenter).clip(CircleShapeFull)
        .combinedClickable(onClick = {}, onLongClick = onUnlock, onLongClickLabel = "Unlock"),
    ) {
      Row(Modifier.padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.ic_lock), null)
        Spacer(Modifier.width(8.dp))
        Text("Hold to unlock")
      }
    }
  }
}

@Composable
internal fun PlayerHud(hud: Hud) {
  Box(Modifier.fillMaxSize().playerInsets().padding(24.dp).padding(np.com.sunilpr.nil.ui.rememberCornerInset())) {
    if (hud.kind == HudKind.MESSAGE) {
      Surface(
        shape = CircleShapeFull,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 56.dp),
      ) {
        Text(hud.text, Modifier.padding(horizontal = 24.dp, vertical = 12.dp), style = MaterialTheme.typography.titleMediumEmphasized)
      }
    } else {
      val brightness = hud.kind == HudKind.BRIGHTNESS
      Surface(
        shape = CircleShapeFull,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
        modifier = Modifier.align(if (brightness) Alignment.CenterStart else Alignment.CenterEnd).width(56.dp),
      ) {
        Column(
          Modifier.padding(vertical = 16.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(hud.text.ifEmpty { "${(hud.fraction * 100).roundToInt()}" }, style = MaterialTheme.typography.labelLarge)
          Box(
            Modifier.width(12.dp).height(140.dp).clip(CircleShapeFull).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.BottomCenter,
          ) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(hud.fraction.coerceIn(0f, 1f)).background(if (hud.boosted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary))
          }
          Icon(
            painterResource(if (brightness) R.drawable.ic_brightness else R.drawable.ic_volume),
            if (brightness) "Brightness" else "Volume",
          )
        }
      }
    }
  }
}

@Composable
internal fun Modifier.playerInsets(): Modifier {
  val landscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
  return windowInsetsPadding(if (landscape) WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical) else WindowInsets.safeDrawing)
}
