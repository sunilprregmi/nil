package np.com.sunilpr.nil.ui.provider

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import np.com.sunilpr.nil.R
import np.com.sunilpr.nil.data.LogoType
import np.com.sunilpr.nil.ui.CircleImage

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
fun ProviderLogo(type: LogoType, value: String?, modifier: Modifier = Modifier, size: Dp = 48.dp, ambient: Boolean = true) {
  val icon = builtInLogos[value].takeIf { type == LogoType.BUILTIN } ?: R.drawable.logo_tv
  CircleImage(value?.takeIf { type == LogoType.URL }, icon, modifier.size(size), ambient, providerLogo = true)
}
