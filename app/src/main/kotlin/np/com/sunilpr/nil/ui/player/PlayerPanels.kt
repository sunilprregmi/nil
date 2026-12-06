@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui.player

import androidx.compose.ui.text.font.FontWeight
import np.com.sunilpr.nil.ui.ScrollingText
import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import np.com.sunilpr.nil.R
import np.com.sunilpr.nil.data.DecoderMode

/**
 * The player panels always sit on top of video, so they use one fixed dark palette instead of the app theme.
 * Otherwise the selected row took its colour from the wallpaper (Material You) or from light mode, and the
 * same version of the app looked different on every phone.
 */
private val PanelScheme = darkColorScheme(
  primary = Color(0xFFA8C7FA),
  onPrimary = Color(0xFF062E6F),
  primaryContainer = Color(0xFF284777),
  onPrimaryContainer = Color(0xFFD3E3FD),
  secondary = Color(0xFFBEC6DC),
  onSecondary = Color(0xFF283141),
  secondaryContainer = Color(0xFF3A4254),
  onSecondaryContainer = Color(0xFFE3E8F5),
  surface = Color(0xFF0E1014),
  onSurface = Color.White,
  surfaceVariant = Color(0xFF2B2F38),
  onSurfaceVariant = Color(0xFFC4C7D0),
  outline = Color(0xFF8E919A),
  outlineVariant = Color(0xFF44474F),
)

@Composable
internal fun SidePanel(
  title: String,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
  maxWidth: Dp = 460.dp,
  minWidth: Dp = 320.dp,
  fraction: Float = 0.5f,
  subtitle: String? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val configuration = LocalConfiguration.current
  val portrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
  // Width is a share of the screen in dp, clamped, so the panel keeps the same proportions on every phone
  // whatever its display size setting.
  val panelWidth = (configuration.screenWidthDp * fraction).dp.coerceIn(minWidth, maxWidth)
  // Large system font sizes made the group names wrap and the rows grow on some phones only.
  val density = LocalDensity.current
  val steady = remember(density.density, density.fontScale) { Density(density.density, density.fontScale.coerceIn(0.85f, 1.15f)) }
  CompositionLocalProvider(LocalDensity provides steady) {
    MaterialExpressiveTheme(colorScheme = PanelScheme, motionScheme = MotionScheme.expressive()) {
      Surface(
        modifier = if (portrait) modifier.fillMaxSize() else modifier.fillMaxHeight().width(panelWidth),
        color = Color(0xFF0E1014).copy(alpha = 0.92f),
        contentColor = Color.White,
      ) {
        // The panel is docked to the right edge, so only the right side (and top and bottom) can touch a notch or camera hole.
        // Padding the left would push the content in by the cutout size for no reason.
        val insets = if (portrait) WindowInsets.safeDrawing
        else WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Vertical)
        Column(Modifier.windowInsetsPadding(insets)) {
          if (subtitle != null) {
            Text(
              subtitle,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(start = 28.dp, top = 16.dp, bottom = 4.dp),
            )
          }
          content()
        }
      }
    }
  }
}

@Composable
internal fun PanelRow(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  selected: Boolean = false,
  supporting: String? = null,
  @DrawableRes icon: Int? = null,
  compact: Boolean = false,
  leading: (@Composable () -> Unit)? = null,
  trailing: (@Composable () -> Unit)? = null,
) {
  val ink = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else Color.White
  Row(
    modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
      .clickable(onClick = onClick)
      .heightIn(min = 56.dp)
      .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 16.dp),
  ) {
    if (icon != null) Icon(painterResource(icon), null, tint = ink)
    leading?.invoke()
    Column(Modifier.weight(1f)) {
      ScrollingText(
        label,
        style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
        color = ink,
        fontWeight = if (selected) FontWeight.SemiBold else null,
      )
      if (supporting != null) {
        Text(supporting, color = ink.copy(alpha = 0.7f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }
    trailing?.invoke()
  }
}

@Composable
private fun Chevron() {
  Icon(painterResource(R.drawable.ic_back), null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.rotate(180f))
}

@Composable
private fun CheckSlot(selected: Boolean) {
  Box(Modifier.size(24.dp), Alignment.Center) {
    if (selected) Icon(painterResource(R.drawable.ic_check), null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
  }
}

private enum class MorePage(val title: String) { ROOT("More"), SLEEP("Sleep timer"), DECODER("Decoder"), SPEED("Speed") }

@Composable
internal fun MorePanel(
  recording: Boolean,
  hasPip: Boolean,
  sleepMinutes: Int,
  onSleep: (Int) -> Unit,
  statsOn: Boolean,
  onStats: () -> Unit,
  ambientOn: Boolean,
  onAmbient: () -> Unit,
  decoder: DecoderMode,
  onDecoder: (DecoderMode) -> Unit,
  speed: Float,
  onSpeed: (Float) -> Unit,
  onPip: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var page by rememberSaveable { mutableStateOf(MorePage.ROOT) }
  androidx.activity.compose.BackHandler(enabled = page != MorePage.ROOT) { page = MorePage.ROOT }
  SidePanel(
    title = page.title,
    onClose = { if (page == MorePage.ROOT) onClose() else page = MorePage.ROOT },
    modifier = modifier,
    subtitle = page.title.takeIf { page != MorePage.ROOT },
  ) {
    LazyColumn(
      Modifier.weight(1f),
      contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      when (page) {
        MorePage.ROOT -> {
          item {
            PanelRow("Sleep timer", { page = MorePage.SLEEP }, icon = R.drawable.ic_timer, supporting = if (sleepMinutes > 0) "$sleepMinutes min" else "Off", trailing = { Chevron() })
          }
          item {
            PanelRow("Stats for nerds", onStats, icon = R.drawable.ic_info, trailing = { Switch(checked = statsOn, onCheckedChange = null) })
          }
          item {
            PanelRow("Ambient mode", onAmbient, icon = R.drawable.ic_brightness, supporting = "Glow from the video's edge colours", trailing = { Switch(checked = ambientOn, onCheckedChange = null) })
          }
          item {
            PanelRow("Decoder", { page = MorePage.DECODER }, icon = R.drawable.ic_decoder, supporting = decoder.label, trailing = { Chevron() })
          }
          if (recording) {
            item {
              PanelRow("Speed", { page = MorePage.SPEED }, icon = R.drawable.ic_speed, supporting = if (speed == 1f) "Normal" else "${speed}x", trailing = { Chevron() })
            }
          }
          if (hasPip) {
            item { PanelRow("Picture in picture", { onClose(); onPip() }, icon = R.drawable.ic_pip) }
          }
        }
        MorePage.SLEEP -> items(listOf(0, 15, 30, 45, 60, 90, 120)) { minutes ->
          PanelRow(
            if (minutes == 0) "Off" else "$minutes minutes",
            { onSleep(minutes); page = MorePage.ROOT },
            selected = minutes == sleepMinutes,
            leading = { CheckSlot(minutes == sleepMinutes) },
          )
        }
        MorePage.DECODER -> items(DecoderMode.entries.toList()) { mode ->
          PanelRow(
            mode.label,
            { onDecoder(mode); page = MorePage.ROOT },
            selected = mode == decoder,
            leading = { CheckSlot(mode == decoder) },
          )
        }
        MorePage.SPEED -> items(listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)) { value ->
          PanelRow(
            if (value == 1f) "Normal" else "${value}x",
            { onSpeed(value); page = MorePage.ROOT },
            selected = value == speed,
            leading = { CheckSlot(value == speed) },
          )
        }
      }
    }
  }
}
