package np.com.sunilpr.nil.ui

import android.view.RoundedCorner
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Composable
fun rememberScreenCorner(): Dp {
  val view = LocalView.current
  val density = LocalDensity.current
  val orientation = LocalConfiguration.current.orientation
  val tick = WindowInsets.systemBars.getTop(density) + WindowInsets.systemBars.getBottom(density) +
    WindowInsets.displayCutout.getLeft(density, LayoutDirection.Ltr) + WindowInsets.displayCutout.getTop(density)
  return remember(view, density.density, orientation, tick) {
    val insets = view.rootWindowInsets
    var px = 0
    if (android.os.Build.VERSION.SDK_INT >= 31 && insets != null) {
      for (position in intArrayOf(RoundedCorner.POSITION_TOP_LEFT, RoundedCorner.POSITION_TOP_RIGHT, RoundedCorner.POSITION_BOTTOM_LEFT, RoundedCorner.POSITION_BOTTOM_RIGHT)) {
        px = maxOf(px, insets.getRoundedCorner(position)?.radius ?: 0)
      }
    }
    with(density) { px.toDp() }
  }
}

@Composable
fun rememberCornerInset(): Dp = rememberScreenCorner() * 0.3f

fun Modifier.predictiveBackPanel(bottom: Boolean = false, progress: () -> Float): Modifier = graphicsLayer {
  val p = progress()
  val scale = 1f - 0.1f * p
  scaleX = scale
  scaleY = scale
  if (bottom) translationY = size.height * 0.06f * p else translationX = size.width * 0.06f * p
  transformOrigin = if (bottom) TransformOrigin(0.5f, 1f) else TransformOrigin(1f, 0.5f)
  if (p > 0f) {
    shape = RoundedCornerShape(28.dp)
    clip = true
  }
}
