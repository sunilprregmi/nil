@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil

import android.widget.Toast
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import kotlinx.coroutines.launch
import np.com.sunilpr.nil.data.Backup
import np.com.sunilpr.nil.data.Channel
import np.com.sunilpr.nil.data.SourceType
import np.com.sunilpr.nil.data.setLastProvider
import np.com.sunilpr.nil.ui.channels.ChannelsScreen
import np.com.sunilpr.nil.ui.home.HomeScreen
import np.com.sunilpr.nil.ui.player.PlayerScreen
import np.com.sunilpr.nil.ui.provider.AddProviderScreen
import np.com.sunilpr.nil.ui.samples.SamplesScreen
import np.com.sunilpr.nil.ui.search.SearchScreen
import np.com.sunilpr.nil.ui.settings.SettingsScreen
import np.com.sunilpr.nil.ui.stream.StreamScreen
import np.com.sunilpr.nil.ui.stream.streamName

@Composable
fun MainNavigation(start: List<NavKey>) {
  val backStack = rememberNavBackStack(*start.toTypedArray())
  val context = LocalContext.current.applicationContext
  val scope = rememberCoroutineScope()
  val go: (NavKey) -> Unit = { if (backStack.lastOrNull() != it) backStack.add(it) }

  val tab: (NavKey) -> Unit = { key ->
    if (backStack.lastOrNull() != key) {
      while (backStack.size > 1) backStack.removeLastOrNull()
      if (key != Home) backStack.add(key)
    }
  }
  val bar: @Composable (NavKey) -> Unit = { BottomBar(it, tab) }

  val incoming by Incoming.pending.collectAsState()
  LaunchedEffect(incoming) {
    val link = incoming ?: return@LaunchedEffect
    Incoming.pending.value = null
    when (link) {
      is IncomingLink.Problem -> Toast.makeText(context, link.text, Toast.LENGTH_LONG).show()
      is IncomingLink.Play -> go(SamplePlayer(link.name.ifBlank { streamName(link.url) }, link.url, group = link.category.ifBlank { "Samples" }))
      is IncomingLink.Add -> {
        val key = Backup.sourceKey(link.url)
        val existing = if (link.url.isEmpty()) null else
          (context as NilApp).repository.allProviders().firstOrNull { it.sourceType == SourceType.URL && Backup.sourceKey(it.source) == key }
        if (existing != null) {
          Toast.makeText(context, "Already added as \"${existing.name}\"", Toast.LENGTH_LONG).show()
          scope.launch { context.setLastProvider(existing.id) }
          go(Channels(existing.id))
        } else {
          go(EditProvider(0, link.url, link.name, link.logo, link.file, link.fileName))
        }
      }
    }
  }

  NavDisplay(
    backStack = backStack,
    onBack = { backStack.removeLastOrNull() },

    entryDecorators =
      listOf(
        rememberSaveableStateHolderNavEntryDecorator(),
        rememberViewModelStoreNavEntryDecorator(),
      ),
    entryProvider =
      entryProvider {
        entry<Home> {
          HomeScreen(
            onAdd = { go(EditProvider()) },
            onOpen = {
              scope.launch { context.setLastProvider(it) }
              go(Channels(it))
            },
            onEdit = { go(EditProvider(it)) },
            bottomBar = { bar(Home) },
          )
        }
        entry<EditProvider> { key ->
          AddProviderScreen(key.id, onBack = { backStack.removeLastOrNull() }, prefill = key)
        }
        entry<Channels> { key ->
          ChannelsScreen(
            key.providerId,
            onBack = { backStack.removeLastOrNull() },
            onPlay = { go(Player(it)) },
          )
        }
        entry<Player> { key -> PlayerScreen(key.channelId, onBack = { backStack.removeLastOrNull() }) }
        entry<Search> { SearchScreen(onPlay = { go(Player(it)) }, bottomBar = { bar(Search) }) }
        entry<Samples> {
          SamplesScreen(
            onPlay = { go(SamplePlayer(it.name, it.url, it.drmType, it.drmLicense)) },
            bottomBar = { bar(Samples) },
          )
        }
        entry<SingleStream> {
          StreamScreen(
            onPlay = { go(SamplePlayer(streamName(it.url), it.url, it.drmType, it.drmLicense, it.headers)) },
            bottomBar = { bar(SingleStream) },
          )
        }
        entry<SamplePlayer> { key ->
          PlayerScreen(
            0L,
            onBack = { backStack.removeLastOrNull() },
            sample = Channel(id = -1, providerId = 0, name = key.name, group = key.group, streamUrl = key.url, drmType = key.drmType, drmLicense = key.drmLicense, headers = key.headers),
          )
        }
        entry<Settings> { SettingsScreen(bottomBar = { bar(Settings) }) }
      },
  )
}

@Composable
private fun BottomBar(selected: NavKey, onSelect: (NavKey) -> Unit) {
  val tabs = listOf(
    Triple(Home, "Home", R.drawable.ic_home),
    Triple(SingleStream, "Stream", R.drawable.ic_stream),
    Triple(Search, "Search", R.drawable.ic_search),
    Triple(Samples, "Samples", R.drawable.ic_samples),
    Triple(Settings, "Settings", R.drawable.ic_settings),
  )
  ShortNavigationBar {
    tabs.forEach { (key, label, icon) ->
      ShortNavigationBarItem(
        selected = selected == key,
        onClick = { onSelect(key) },
        icon = { Icon(painterResource(icon), null) },
        label = { Text(label) },
      )
    }
  }
}
