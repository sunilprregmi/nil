@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.style.TextAlign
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
import np.com.sunilpr.nil.R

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
    InfoPage.DISCLAIMER -> stringArrayResource(R.array.usage_policy).toList() + stringArrayResource(R.array.disclaimer).toList()
    InfoPage.LIBRARIES -> emptyList()
    InfoPage.PRIVACY -> stringArrayResource(R.array.privacy_policy).toList()
    InfoPage.LICENCE -> remember {
      context.assets.open("gpl-3.0.txt").bufferedReader().use { it.readText() }.split("\n\n")
    }
  }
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
  val background = colorResource(R.color.icon_bg)
  val foreground = colorResource(R.color.icon_fg)
  Surface(
    shape = RoundedCornerShape(28.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
  ) {
    Column(
      Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Canvas(Modifier.size(104.dp).clip(RoundedCornerShape(34.dp))) {
        drawRect(background)
        val unit = size.width / 108f
        val triangle = Path().apply {
          moveTo(42f * unit, 34f * unit)
          lineTo(76f * unit, 54f * unit)
          lineTo(42f * unit, 74f * unit)
          close()
        }
        drawPath(triangle, foreground)
      }
      Spacer(Modifier.height(24.dp))
      Text("Nil Player", style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
      Spacer(Modifier.height(6.dp))
      Text(
        "Free player for your own M3U playlists",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(20.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
          Text(
            appVersion(context),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
          )
        }
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiaryContainer) {
          Text(
            "GPL-3.0",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
          )
        }
      }
      Spacer(Modifier.height(24.dp))
      HorizontalDivider(Modifier.fillMaxWidth(0.5f), color = MaterialTheme.colorScheme.outlineVariant)
      Spacer(Modifier.height(20.dp))
      Text("Created by", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Spacer(Modifier.height(2.dp))
      Text("Sunil Prasad Regmi", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
  }
}
