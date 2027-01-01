@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui.search

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import np.com.sunilpr.nil.NilApp
import np.com.sunilpr.nil.R
import np.com.sunilpr.nil.data.channelGrid
import np.com.sunilpr.nil.data.setChannelGrid
import np.com.sunilpr.nil.ui.ReachableTopBar
import np.com.sunilpr.nil.ui.SearchField
import np.com.sunilpr.nil.ui.channels.ChannelItem
import np.com.sunilpr.nil.ui.channels.ChannelStrip
import np.com.sunilpr.nil.ui.channels.SectionTitle
import np.com.sunilpr.nil.ui.provider.ProviderLogo
import np.com.sunilpr.nil.ui.reachableScroll

@Composable
fun SearchScreen(onPlay: (Long) -> Unit, bottomBar: @Composable () -> Unit) {
  val application = LocalContext.current.applicationContext as Application
  val viewModel = viewModel { SearchViewModel(application) }
  val query by viewModel.query.collectAsStateWithLifecycle()
  val results by viewModel.results.collectAsStateWithLifecycle()
  val providerFilter by viewModel.provider.collectAsStateWithLifecycle()
  val recent by viewModel.recentSearches.collectAsStateWithLifecycle()
  val watching by viewModel.continueWatching.collectAsStateWithLifecycle()
  val favourites by viewModel.favourites.collectAsStateWithLifecycle()
  val providerList by remember { (application as NilApp).repository.observeProviders() }.collectAsStateWithLifecycle(emptyList())
  val providers = remember(providerList) { providerList.associateBy { it.id } }
  val grid by remember { application.channelGrid() }.collectAsStateWithLifecycle(false)
  val scope = rememberCoroutineScope()
  val focus = LocalFocusManager.current
  val state = rememberLazyGridState()

  val scrollKey = "$query|$providerFilter"
  var lastScrollKey by rememberSaveable { mutableStateOf(scrollKey) }
  LaunchedEffect(scrollKey) {
    if (lastScrollKey != scrollKey) {
      state.scrollToItem(0)
      lastScrollKey = scrollKey
    }
  }

  LaunchedEffect(providerList, providerFilter) {
    val selected = providerFilter
    if (selected != null && providerList.none { it.id == selected }) viewModel.setProvider(null)
  }

  BackHandler(enabled = query.isNotEmpty()) {
    viewModel.setQuery("")
    focus.clearFocus()
  }

  val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
  Scaffold(
    modifier = Modifier.reachableScroll(scroll),
    topBar = { ReachableTopBar("Search", scroll, large = false) },
    bottomBar = bottomBar,
  ) { padding ->
    Column(Modifier.fillMaxSize().padding(padding)) {
      SearchField(
        value = query,
        onValueChange = viewModel::setQuery,
        placeholder = "Search all channels",
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        onSearch = { viewModel.commit(); focus.clearFocus() },
      )
      if (query.isBlank()) {
        val nothing = recent.isEmpty() && watching.isEmpty() && favourites.isEmpty()
        if (nothing) {
          Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
            Text(
              if (providerList.isEmpty()) "Add a provider to search its channels" else "Search across all your providers",
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        } else {
          LazyColumn(
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
          ) {
            if (recent.isNotEmpty()) {
              item(key = "recent") {
                Column(Modifier.padding(horizontal = 16.dp)) {
                  SectionTitle("Recent searches") {
                    TextButton(onClick = viewModel::clearRecentSearches) { Text("Clear all") }
                  }
                  FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    recent.forEach { term ->
                      AssistChip(
                        onClick = { viewModel.setQuery(term) },
                        label = { Text(term) },
                        leadingIcon = {
                          Icon(painterResource(R.drawable.ic_timer), null, Modifier.size(AssistChipDefaults.IconSize))
                        },
                      )
                    }
                  }
                }
              }
            }
            if (watching.isNotEmpty()) {
              item(key = "watching") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  SectionTitle("Continue watching", Modifier.padding(horizontal = 16.dp))
                  ChannelStrip(watching, providers, { onPlay(it.id) })
                }
              }
            }
            if (favourites.isNotEmpty()) {
              item(key = "favourites") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  SectionTitle("Favourites", Modifier.padding(horizontal = 16.dp))
                  ChannelStrip(favourites, providers, { onPlay(it.id) })
                }
              }
            }
          }
        }
      } else {
        LazyRow(
          contentPadding = PaddingValues(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          item(key = "all") {
            FilterChip(
              selected = providerFilter == null,
              onClick = { viewModel.setProvider(null) },
              label = { Text("All") },
            )
          }
          items(providerList, key = { it.id }) { provider ->
            FilterChip(
              selected = providerFilter == provider.id,
              onClick = { viewModel.setProvider(provider.id) },
              label = { Text(provider.name) },
              leadingIcon = {
                ProviderLogo(provider.logoType, provider.logoValue, size = FilterChipDefaults.IconSize, ambient = false, seed = provider.id, name = provider.name)
              },
            )
          }
        }
        val list = results
        if (list == null) {
          Box(Modifier.fillMaxSize(), Alignment.Center) { LoadingIndicator() }
        } else {
          Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              if (list.size == 1) "1 channel" else "${list.size} channels",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { scope.launch { application.setChannelGrid(!grid) } }) {
              Icon(
                painterResource(if (grid) R.drawable.ic_list else R.drawable.ic_grid),
                if (grid) "Show as list" else "Show as grid",
              )
            }
          }
          if (list.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) { Text("No channels found") }
          } else {
            LazyVerticalGrid(
              columns = GridCells.Fixed(if (grid) 3 else 1),
              state = state,
              modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(if (grid) 12.dp else 8.dp),
            ) {
              items(list, key = { it.id }) { channel ->
                ChannelItem(
                  channel.name,
                  channel.logoUrl,
                  channel.isFavourite,
                  grid,
                  { viewModel.commit(); onPlay(channel.id) },
                  { viewModel.toggleFavourite(channel) },
                  providers[channel.providerId],
                  channel.streamUrl,
                  channel.group,
                  !grid,
                  channelId = channel.id,
                )
              }
            }
          }
        }
      }
    }
  }
}
