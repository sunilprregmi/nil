@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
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
  ABOUT("About"),
  DISCLAIMER("Usage policy"),
  PRIVACY("Privacy policy"),
  LICENCE("Licence (GPL-3.0)"),
  LIBRARIES("Open source libraries"),
}

@Composable
fun InfoPageScreen(page: InfoPage, onBack: () -> Unit) {
  val context = LocalContext.current
  val paragraphs: List<String> = when (page) {
    InfoPage.ABOUT -> emptyList()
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
        InfoPage.ABOUT -> {
          item {
            Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
              HeroBadge(R.drawable.ic_play, MaterialShapes.Cookie9Sided.toShape(), size = 120.dp)
              Text("Nil Player", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 16.dp))
              Text(
                "Version ${appVersion(context)}",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                "By Sunil Prasad Regmi",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          val actions = listOf(
            Triple(R.drawable.ic_stream, "Website and source code", context.getString(R.string.project_url)),
            Triple(R.drawable.ic_edit, "Report a problem", context.getString(R.string.issues_url)),
            Triple(R.drawable.ic_home, "Developer", context.getString(R.string.developer_url)),
          )
          itemsIndexed(actions) { i, (icon, title, url) ->
            GroupedItem(i, actions.size, Modifier.fillMaxWidth(), onClick = { links.openUri(url) }) {
              Row(
                Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                RoundIcon(icon, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Icon(painterResource(R.drawable.ic_forward), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
          item { Spacer(Modifier.height(14.dp)) }
          val email = context.getString(R.string.contact_email)
          val notes = listOfNotNull(
            "A free, ad-free player for your own M3U playlists.",
            "Free software under the GNU General Public License, version 3 or later. No warranty.",
            email.takeIf { it.isNotBlank() }?.let { "Contact: $it" },
          )
          itemsIndexed(notes) { i, text ->
            GroupedItem(i, notes.size, Modifier.fillMaxWidth()) {
              Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(20.dp))
            }
          }
        }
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
