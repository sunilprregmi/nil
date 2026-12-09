@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui

import android.content.res.Configuration
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import np.com.sunilpr.nil.data.reachableMode
import np.com.sunilpr.nil.player.DeviceCapabilities

@Composable
fun reachableEnabled(): Boolean {
  val context = LocalContext.current.applicationContext
  val enabled by remember { context.reachableMode() }.collectAsStateWithLifecycle(DeviceCapabilities.isOneUi)
  return enabled
}

@Composable
fun useTallHeader(): Boolean =
  DeviceCapabilities.isOneUi && reachableEnabled() && LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT

@Composable
fun ReachableTopBar(
  title: String,
  scroll: TopAppBarScrollBehavior,
  large: Boolean,
  navigationIcon: @Composable () -> Unit = {},
  actions: @Composable RowScope.() -> Unit = {},
) = ReachableTopBar(scroll = scroll, large = large, navigationIcon = navigationIcon, actions = actions, title = { Text(title) })

@Composable
fun ReachableTopBar(
  scroll: TopAppBarScrollBehavior,
  large: Boolean,
  title: @Composable () -> Unit,
  navigationIcon: @Composable () -> Unit = {},
  actions: @Composable RowScope.() -> Unit = {},
) {
  val tall = useTallHeader()
  if (tall || large) {
    val screen = LocalConfiguration.current.screenHeightDp
    LargeFlexibleTopAppBar(
      title = title,
      navigationIcon = navigationIcon,
      actions = actions,
      expandedHeight = if (tall) (screen * 0.3f).dp.coerceIn(180.dp, 300.dp) else 112.dp,
      scrollBehavior = scroll,
    )
  } else {
    TopAppBar(title = title, navigationIcon = navigationIcon, actions = actions)
  }
}

@Composable
fun Modifier.reachableScroll(scroll: TopAppBarScrollBehavior, always: Boolean = false): Modifier =
  if (always || useTallHeader()) this.nestedScroll(scroll.nestedScrollConnection) else this

@Stable
class ReachDrag(val move: (Float) -> Unit, val settle: suspend () -> Unit)

val LocalReachDrag = staticCompositionLocalOf<ReachDrag?> { null }

@Composable
fun Modifier.reachHandle(scroll: TopAppBarScrollBehavior): Modifier {
  val tall = useTallHeader()
  val drag = LocalReachDrag.current
  val state = rememberDraggableState { delta ->
    if (tall) {
      val bar = scroll.state
      bar.heightOffset = (bar.heightOffset + delta).coerceIn(bar.heightOffsetLimit, 0f)
    } else {
      drag?.move(delta)
    }
  }
  return if (tall || drag != null) {
    this.draggable(state, Orientation.Vertical, onDragStopped = { if (!tall) drag?.let { it.settle() } })
  } else this
}

@Composable
fun SwipeDownReach(enabled: Boolean, resetKey: Any?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  var height by remember { mutableIntStateOf(0) }
  var shift by remember { mutableFloatStateOf(0f) }
  val reach = height * 0.4f
  val latestReach by rememberUpdatedState(reach)
  val latestEnabled by rememberUpdatedState(enabled)

  suspend fun settle() {
    val target = if (shift > latestReach / 2f) latestReach else 0f
    if (shift != target) animate(shift, target) { value, _ -> shift = value }
  }

  val connection = remember {
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (!latestEnabled || shift <= 0f || available.y >= 0f) return Offset.Zero
        val next = (shift + available.y).coerceAtLeast(0f)
        val used = next - shift
        shift = next
        return Offset(0f, used)
      }

      override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (!latestEnabled || source != NestedScrollSource.UserInput || available.y <= 0f || latestReach <= 0f) return Offset.Zero
        val next = (shift + available.y * 0.9f).coerceAtMost(latestReach)
        val used = next - shift
        shift = next
        return Offset(0f, used / 0.9f)
      }

      override suspend fun onPreFling(available: Velocity): Velocity {
        if (shift > 0f) settle()
        return Velocity.Zero
      }

      override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (shift > 0f) settle()
        return Velocity.Zero
      }
    }
  }

  LaunchedEffect(resetKey, enabled) { if (shift != 0f) { shift = 0f } }

  val handle = remember {
    ReachDrag(
      move = { delta -> if (latestEnabled) shift = (shift + delta * 0.9f).coerceIn(0f, latestReach) },
      settle = { settle() },
    )
  }

  Box(
    modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .onSizeChanged { height = it.height }
      .nestedScroll(connection)
      .clipToBounds(),
  ) {
    Box(Modifier.fillMaxSize().offset { IntOffset(0, shift.roundToInt()) }) {
      CompositionLocalProvider(LocalReachDrag provides handle) { content() }
    }
    if (shift > 0f) {
      Box(
        Modifier
          .fillMaxWidth()
          .height(with(density) { shift.toDp() })
          .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
            scope.launch { animate(shift, 0f) { value, _ -> shift = value } }
          },
      )
    }
  }
}
