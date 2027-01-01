package np.com.sunilpr.nil.ui.provider

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import np.com.sunilpr.nil.R
import np.com.sunilpr.nil.data.LogoType
import np.com.sunilpr.nil.ui.CircleImage
import np.com.sunilpr.nil.ui.theme.tonal

val builtInLogos: Map<String, Int> = linkedMapOf(
    "tv" to R.drawable.logo_tv,
    "play" to R.drawable.logo_play,
    "film" to R.drawable.logo_film,
    "clapper" to R.drawable.logo_clapper,
    "football" to R.drawable.logo_football,
    "cricket" to R.drawable.logo_cricket,
    "basketball" to R.drawable.logo_basketball,
    "news" to R.drawable.logo_news,
    "music" to R.drawable.logo_music,
    "mic" to R.drawable.logo_mic,
    "kids" to R.drawable.logo_kids,
    "globe" to R.drawable.logo_globe,
    "satellite" to R.drawable.logo_satellite,
    "antenna" to R.drawable.logo_antenna,
    "star" to R.drawable.logo_star,
    "heart" to R.drawable.logo_heart,
    "camera" to R.drawable.logo_camera,
    "book" to R.drawable.logo_book,
    "game" to R.drawable.logo_game,
    "folder" to R.drawable.logo_folder,
)

@Composable
fun ProviderLogo(type: LogoType, value: String?, modifier: Modifier = Modifier, size: Dp? = 48.dp, ambient: Boolean = true, seed: Long = 0L, shape: Shape = CircleShape, name: String = "") {
  val icon = builtInLogos[value].takeIf { type == LogoType.BUILTIN } ?: R.drawable.logo_tv
  val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
  val colours = if (type == LogoType.URL) null else providerColours(seed, dark)
  CircleImage(value?.takeIf { type == LogoType.URL }, icon, if (size != null) modifier.size(size) else modifier, ambient && type == LogoType.URL, providerLogo = true, tile = colours?.first, tint = colours?.second, shape = shape,
    initials = name.filter { it.isLetterOrDigit() }.take(2).uppercase().takeIf { type == LogoType.DEFAULT && it.isNotEmpty() })
}

fun providerColours(seed: Long, dark: Boolean): Pair<Color, Color> {
  val hue = ((seed * 137.508f + 23f) % 360f).let { if (it < 0f) it + 360f else it }
  return if (dark) tonal(hue, 0.60f, 30f) to tonal(hue, 0.60f, 90f)
  else tonal(hue, 0.60f, 90f) to tonal(hue, 0.60f, 30f)
}

fun fallbackLogo(seed: Long): Int {
  val icons = builtInLogos.values.toList()
  return icons[((seed % icons.size) + icons.size).toInt() % icons.size]
}
