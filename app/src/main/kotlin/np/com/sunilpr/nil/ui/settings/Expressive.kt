@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun groupShape(index: Int, count: Int): Shape {
  val top = if (index == 0) 28.dp else 4.dp
  val bottom = if (index == count - 1) 28.dp else 4.dp
  return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

@Composable
fun GroupedItem(
  index: Int,
  count: Int,
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  color: Color = MaterialTheme.colorScheme.surfaceContainer,
  content: @Composable () -> Unit,
) {
  val shape = groupShape(index, count)
  if (onClick != null) {
    Surface(onClick = onClick, modifier = modifier, shape = shape, color = color, content = content)
  } else {
    Surface(modifier = modifier, shape = shape, color = color, content = content)
  }
}

@Composable
fun RoundIcon(@DrawableRes icon: Int, background: Color, content: Color, size: Dp = 44.dp) {
  Box(Modifier.size(size).clip(CircleShape).background(background), Alignment.Center) {
    Icon(painterResource(icon), null, Modifier.size(size / 2), tint = content)
  }
}

@Composable
fun HeroBadge(@DrawableRes icon: Int, shape: Shape, modifier: Modifier = Modifier, size: Dp = 112.dp) {
  Box(modifier.size(size).clip(shape).background(MaterialTheme.colorScheme.primaryContainer), Alignment.Center) {
    Icon(painterResource(icon), null, Modifier.size(size / 2), tint = MaterialTheme.colorScheme.onPrimaryContainer)
  }
}
