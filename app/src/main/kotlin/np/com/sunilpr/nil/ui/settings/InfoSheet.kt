@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import np.com.sunilpr.nil.ui.ReachableTopBar
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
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
    InfoPage.ABOUT -> {
      val email = stringResource(R.string.contact_email)
      listOfNotNull(
        "Nil Player",
        "Version ${appVersion(context)}",
        "By Sunil Prasad Regmi",
        "A free, ad-free player for your own M3U playlists. It plays HLS, DASH, SmoothStreaming, RTSP, RTMP and files, with Widevine, PlayReady and ClearKey protection, picture-in-picture, track selection and Dolby audio.",
        "Free software under the GNU General Public License, version 3 or later. It comes with no warranty.",
        "Built with Media3, AndroidX, Coil, OkHttp and the Jellyfin FFmpeg decoder for Media3 (GPL-3.0). See Open source libraries for the full list, with licences and links to each source.",
        email.takeIf { it.isNotBlank() }?.let { "Contact: $it" },
      )
    }
    InfoPage.DISCLAIMER -> stringArrayResource(R.array.usage_policy).toList() + stringArrayResource(R.array.disclaimer).toList()
    InfoPage.LIBRARIES -> emptyList()
    InfoPage.PRIVACY -> stringArrayResource(R.array.privacy_policy).toList()
    InfoPage.LICENCE -> remember {
      context.assets.open("gpl-3.0.txt").bufferedReader().use { it.readText() }.split("\n\n")
    }
  }
  val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
  Scaffold(
    modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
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
      contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 32.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(paragraphs) { Text(it, style = MaterialTheme.typography.bodyMedium) }
      if (page == InfoPage.LIBRARIES) {
        item {
          Text(
            "Nil Player is free software and is built on the open source projects below. Tap Source to open each project's code.",
            style = MaterialTheme.typography.bodyMedium,
          )
        }
        items(Credits.all, key = { it.name }) { credit -> CreditCard(credit) }
      }
      if (page == InfoPage.ABOUT) {
        item {
          val links = LocalUriHandler.current
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { links.openUri(context.getString(R.string.project_url)) }, modifier = Modifier.fillMaxWidth()) {
              Text("Project website and source code")
            }
            OutlinedButton(onClick = { links.openUri(context.getString(R.string.issues_url)) }, modifier = Modifier.fillMaxWidth()) {
              Text("Report a problem or suggest a feature")
            }
            OutlinedButton(onClick = { links.openUri(context.getString(R.string.developer_url)) }, modifier = Modifier.fillMaxWidth()) {
              Text("Developer website")
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CreditCard(credit: Credit) {
  val links = LocalUriHandler.current
  Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(credit.name, style = MaterialTheme.typography.titleMedium)
      Text(credit.purpose, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AssistChip(onClick = {}, label = { Text(credit.license) })
        credit.version?.let { AssistChip(onClick = {}, label = { Text(it) }) }
      }
      TextButton(onClick = { links.openUri(credit.sourceUrl) }) { Text("Source") }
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
