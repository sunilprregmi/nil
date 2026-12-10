package np.com.sunilpr.nil.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap

@Composable
fun CircleImage(rawModel: String?, @DrawableRes fallback: Int, modifier: Modifier = Modifier, ambient: Boolean = true, providerLogo: Boolean = false, tile: Color? = null, tint: Color? = null, shape: Shape = CircleShape, initials: String? = null) {
  val options = LocalListOptions.current
  val model = if (!providerLogo && options.hideChannelImage) null else rawModel
  val policy = if (if (providerLogo) options.providerLogoCache else options.logoCache) CachePolicy.ENABLED else CachePolicy.DISABLED
  var loaded by remember(model) { mutableStateOf(false) }
  var glow by remember(model) { mutableStateOf<Color?>(null) }
  val hasImage = !model.isNullOrBlank()
  val context = LocalContext.current
  val tiny = remember(model, policy) { if (hasImage) ImageRequest.Builder(context).data(model).size(8).allowHardware(false).diskCachePolicy(policy).build() else null }
  val full = remember(model, policy) { if (hasImage) ImageRequest.Builder(context).data(model).diskCachePolicy(policy).build() else null }
  Box(modifier.clip(shape).background(tile ?: MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
    if (ambient) {
      Box(
        Modifier.fillMaxSize().background(
          Brush.radialGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.30f), Color.Transparent)),
        ),
      )
      glow?.let { Box(Modifier.fillMaxSize().background(it)) }
      if (tiny != null) {
        AsyncImage(
          model = tiny,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          alpha = 0.8f,
          filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
          onSuccess = { state -> glow = averageGlow(state.result.image.toBitmap()) },
          modifier = Modifier.fillMaxSize(),
        )
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.2f)))
      }
    }
    if (!loaded) {
      if (initials != null) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text(
            initials,
            color = tint ?: MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            fontSize = (maxWidth.value * (if (initials.length > 1) 0.34f else 0.45f)).sp,
            maxLines = 1,
            softWrap = false,
          )
        }
      } else {
        Icon(painterResource(fallback), null, Modifier.fillMaxSize(0.55f), tint = tint ?: MaterialTheme.colorScheme.primary)
      }
    }
    if (hasImage) {
      Box(Modifier.fillMaxSize(if (ambient) 0.84f else 1f).clip(shape)) {
        AsyncImage(
          model = full,
          contentDescription = null,
          contentScale = if (ambient) ContentScale.Fit else ContentScale.Crop,
          onSuccess = { loaded = true },
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
  }
}

private fun averageGlow(bitmap: android.graphics.Bitmap): Color? {
  var r = 0f; var g = 0f; var b = 0f; var weight = 0f
  for (x in 0 until bitmap.width) for (y in 0 until bitmap.height) {
    val pixel = bitmap.getPixel(x, y)
    val a = android.graphics.Color.alpha(pixel) / 255f
    r += android.graphics.Color.red(pixel) * a
    g += android.graphics.Color.green(pixel) * a
    b += android.graphics.Color.blue(pixel) * a
    weight += a
  }
  if (weight < 1f) return null
  return Color(r / weight / 255f * 0.65f, g / weight / 255f * 0.65f, b / weight / 255f * 0.65f)
}
