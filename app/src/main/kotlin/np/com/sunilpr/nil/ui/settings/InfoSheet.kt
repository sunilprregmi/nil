@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.material3.toShape
import androidx.compose.ui.Alignment
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import np.com.sunilpr.nil.ui.ReachableTopBar
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import np.com.sunilpr.nil.R
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween

enum class InfoPage(val title: String) {
  DISCLAIMER("Usage policy"),
  PRIVACY("Privacy policy"),
  LICENCE("Licence (GPL-3.0)"),
  LIBRARIES("Open source libraries"),
}

@Composable
fun InfoPageScreen(page: InfoPage, onBack: () -> Unit) {
  val context = LocalContext.current
  val paragraphs: List<String> = when (page) {
    InfoPage.DISCLAIMER -> emptyList()
    InfoPage.LIBRARIES -> emptyList()
    InfoPage.PRIVACY -> stringArrayResource(R.array.privacy_policy).toList()
    InfoPage.LICENCE -> remember {
      listOf(context.assets.open("gpl-3.0.txt").bufferedReader().use { it.readText() }.trim())
    }
  }
  val rules = if (page == InfoPage.DISCLAIMER) stringArrayResource(R.array.usage_policy).toList() else emptyList()
  val notes = if (page == InfoPage.DISCLAIMER) stringArrayResource(R.array.disclaimer).toList() else emptyList()
  val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
  val links = LocalUriHandler.current
  Scaffold(
    modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.surface,
    topBar = {
      ReachableTopBar(
        title = page.title,
        scroll = scroll,
        large = true,
        navigationIcon = { IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), "Back") } },
      )
    },
  ) { padding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(padding),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      when (page) {
        InfoPage.LIBRARIES -> {
          val credits = Credits.all
          itemsIndexed(credits, key = { _, credit -> credit.name }) { i, credit ->
            GroupedItem(i, credits.size, Modifier.fillMaxWidth(), onClick = { links.openUri(credit.sourceUrl) }) {
              Row(
                Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(Modifier.weight(1f)) {
                  Text(credit.name, style = MaterialTheme.typography.titleMedium)
                  Text(credit.purpose, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text(
                    listOfNotNull(credit.version, credit.license).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp),
                  )
                }
                Icon(painterResource(R.drawable.ic_forward), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
        InfoPage.DISCLAIMER -> {
          item {
            Text(
              "What you agree to",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 6.dp),
            )
          }
          itemsIndexed(rules) { i, text -> PolicyPoint(i, rules.size, text, number = i + 1) }
          item {
            Text(
              "Disclaimer",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 6.dp),
            )
          }
          itemsIndexed(notes) { i, text -> PolicyPoint(i, notes.size, text, number = null) }
        }
        else -> {
          val blocks = paragraphs.filter { it.isNotBlank() }
          itemsIndexed(blocks) { i, text ->
            GroupedItem(i, blocks.size, Modifier.fillMaxWidth()) {
              Text(text.trim(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(20.dp))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PolicyPoint(index: Int, count: Int, text: String, number: Int?) {
  val clean = text.trim()
  val cut = clean.indexOf(". ").takeIf { it in 1..120 } ?: -1
  val lead = if (cut > 0) clean.substring(0, cut + 1) else clean
  val rest = if (cut > 0) clean.substring(cut + 2) else ""
  GroupedItem(index, count, Modifier.fillMaxWidth()) {
    Row(
      Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Box(
        Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
        Alignment.Center,
      ) {
        if (number != null) {
          Text(number.toString(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
        } else {
          Icon(painterResource(R.drawable.ic_info), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
      }
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(lead, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
        if (rest.isNotEmpty()) {
          Text(rest, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    }
  }
}

@Suppress("DEPRECATION")
fun appVersion(context: android.content.Context): String = try {
  val info = context.packageManager.getPackageInfo(context.packageName, 0)
  "${info.versionName} (${info.longVersionCode})"
} catch (_: Exception) {
  "unknown"
}

@Composable
fun AboutHeader() {
  val context = LocalContext.current
  val scheme = MaterialTheme.colorScheme
  val dark = scheme.surface.luminance() < 0.5f
  val outer = if (dark) scheme.tertiaryContainer else scheme.tertiary
  val inner = if (dark) scheme.onTertiaryContainer else scheme.onPrimaryContainer
  val glyph = if (dark) scheme.tertiaryContainer else scheme.primaryContainer
  Row(
    Modifier.fillMaxWidth().padding(start = 32.dp, end = 24.dp, top = 8.dp, bottom = 20.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f)) {
      Text(
        "Nil Player",
        style = MaterialTheme.typography.displaySmall,
        fontWeight = FontWeight.Medium,
      )
      Spacer(Modifier.height(12.dp))
      Surface(shape = CircleShape, color = scheme.secondaryContainer) {
        Text(
          "Version ${appVersion(context)}",
          style = MaterialTheme.typography.labelLarge,
          color = scheme.onSecondaryContainer,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
      }
      Spacer(Modifier.height(14.dp))
      Text(
        "Free player for your own M3U playlists",
        style = MaterialTheme.typography.bodyLarge,
        color = scheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(6.dp))
      Text(
        "By Sunil Prasad Regmi",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Normal,
        color = scheme.onSurfaceVariant,
      )
    }
    Spacer(Modifier.width(16.dp))
    val animate = remember {
      android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    val transition = rememberInfiniteTransition(label = "logo")
    val outerTurn by transition.animateFloat(
      0f, 360f, infiniteRepeatable(tween(24_000, easing = LinearEasing)), label = "outer",
    )
    val innerTurn by transition.animateFloat(
      0f, -360f, infiniteRepeatable(tween(36_000, easing = LinearEasing)), label = "inner",
    )
    val pulse by transition.animateFloat(
      0.94f, 1.06f, infiniteRepeatable(tween(2_400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse",
    )
    Box(Modifier.size(112.dp), Alignment.Center) {
      Box(
        Modifier
          .size(112.dp)
          .graphicsLayer { if (animate) rotationZ = outerTurn }
          .clip(MaterialShapes.Sunny.toShape())
          .background(outer),
      )
      Box(
        Modifier
          .size(76.dp)
          .graphicsLayer { if (animate) { rotationZ = innerTurn; scaleX = pulse; scaleY = pulse } }
          .clip(MaterialShapes.Cookie9Sided.toShape())
          .background(inner),
      )
      Icon(
        painterResource(R.drawable.ic_logo_mark),
        null,
        Modifier.size(44.dp).graphicsLayer { if (animate) { scaleX = pulse; scaleY = pulse } },
        tint = glyph,
      )
    }
  }
}
