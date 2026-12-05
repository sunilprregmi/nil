@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import np.com.sunilpr.nil.data.AccentScheme

/** Set by MainActivity so screens that change the system bars (the player) can respect immersive mode. */
object ImmersiveState {
  @Volatile var enabled: Boolean = false
}

@Composable
fun NilPlayerTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  accent: AccentScheme = AccentScheme.MATERIAL_YOU,
  amoled: Boolean = false,
  content: @Composable () -> Unit,
) {
  val context = LocalContext.current
  val base = remember(darkTheme, accent) { colorSchemeFor(context, accent, darkTheme) }
  MaterialExpressiveTheme(
    colorScheme = if (darkTheme && amoled) base.toAmoled() else base,
    motionScheme = MotionScheme.expressive(),
    content = content,
  )
}

fun colorSchemeFor(context: android.content.Context, accent: AccentScheme, dark: Boolean): ColorScheme {
  val hue = accent.hue
  return when {
    hue == null -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    dark -> darkScheme(hue)
    else -> lightScheme(hue)
  }
}

private fun ColorScheme.toAmoled() = copy(
  background = Color.Black,
  surface = Color.Black,
  surfaceDim = Color.Black,
  surfaceContainerLowest = Color.Black,
  surfaceContainerLow = Color(0xFF0A0A0A),
  surfaceContainer = Color(0xFF121212),
  surfaceContainerHigh = Color(0xFF1A1A1A),
  surfaceContainerHighest = Color(0xFF222222),
)

/**
 * A colour of the given hue whose perceptual lightness (CIE L*, the same scale as Material "tone")
 * is [tone]. Using tone keeps the contrast between roles the same as the standard Material schemes.
 */
private fun tonal(hue: Float, saturation: Float, tone: Float): Color {
  var low = 0f
  var high = 1f
  repeat(24) {
    val mid = (low + high) / 2
    val lab = DoubleArray(3)
    ColorUtils.colorToLAB(ColorUtils.HSLToColor(floatArrayOf(hue, saturation, mid)), lab)
    if (lab[0] < tone) low = mid else high = mid
  }
  return Color(ColorUtils.HSLToColor(floatArrayOf(hue, saturation, (low + high) / 2)))
}

private class Palette(hue: Float) {
  private val primary = hue to 0.62f
  private val secondary = hue to 0.20f
  private val tertiary = ((hue + 60f) % 360f) to 0.34f
  private val neutral = hue to 0.06f
  private val neutralVariant = hue to 0.10f
  fun p(t: Int) = tonal(primary.first, primary.second, t.toFloat())
  fun s(t: Int) = tonal(secondary.first, secondary.second, t.toFloat())
  fun t(t: Int) = tonal(tertiary.first, tertiary.second, t.toFloat())
  fun n(t: Int) = tonal(neutral.first, neutral.second, t.toFloat())
  fun nv(t: Int) = tonal(neutralVariant.first, neutralVariant.second, t.toFloat())
}

private fun lightScheme(hue: Float): ColorScheme {
  val c = Palette(hue)
  return lightColorScheme(
    primary = c.p(40), onPrimary = Color.White, primaryContainer = c.p(90), onPrimaryContainer = c.p(10),
    secondary = c.s(40), onSecondary = Color.White, secondaryContainer = c.s(90), onSecondaryContainer = c.s(10),
    tertiary = c.t(40), onTertiary = Color.White, tertiaryContainer = c.t(90), onTertiaryContainer = c.t(10),
    background = c.n(98), onBackground = c.n(10),
    surface = c.n(98), onSurface = c.n(10),
    surfaceVariant = c.nv(90), onSurfaceVariant = c.nv(30),
    surfaceTint = c.p(40),
    inverseSurface = c.n(20), inverseOnSurface = c.n(95), inversePrimary = c.p(80),
    outline = c.nv(50), outlineVariant = c.nv(80),
    surfaceDim = c.n(87), surfaceBright = c.n(98),
    surfaceContainerLowest = Color.White, surfaceContainerLow = c.n(96), surfaceContainer = c.n(94),
    surfaceContainerHigh = c.n(92), surfaceContainerHighest = c.n(90),
  )
}

private fun darkScheme(hue: Float): ColorScheme {
  val c = Palette(hue)
  return darkColorScheme(
    primary = c.p(80), onPrimary = c.p(20), primaryContainer = c.p(30), onPrimaryContainer = c.p(90),
    secondary = c.s(80), onSecondary = c.s(20), secondaryContainer = c.s(30), onSecondaryContainer = c.s(90),
    tertiary = c.t(80), onTertiary = c.t(20), tertiaryContainer = c.t(30), onTertiaryContainer = c.t(90),
    background = c.n(6), onBackground = c.n(90),
    surface = c.n(6), onSurface = c.n(90),
    surfaceVariant = c.nv(30), onSurfaceVariant = c.nv(80),
    surfaceTint = c.p(80),
    inverseSurface = c.n(90), inverseOnSurface = c.n(20), inversePrimary = c.p(40),
    outline = c.nv(60), outlineVariant = c.nv(30),
    surfaceDim = c.n(6), surfaceBright = c.n(24),
    surfaceContainerLowest = c.n(4), surfaceContainerLow = c.n(10), surfaceContainer = c.n(12),
    surfaceContainerHigh = c.n(17), surfaceContainerHighest = c.n(22),
  )
}
