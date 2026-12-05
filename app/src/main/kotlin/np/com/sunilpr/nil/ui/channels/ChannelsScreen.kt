@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui.channels

import np.com.sunilpr.nil.ui.ScrollingText
import android.app.Application
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import np.com.sunilpr.nil.data.channelGrid
import np.com.sunilpr.nil.data.setChannelGrid
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import np.com.sunilpr.nil.R
import np.com.sunilpr.nil.data.Channel
import np.com.sunilpr.nil.data.SourceType

@Composable
fun ChannelsScreen(providerId: Long, onBack: () -> Unit, onPlay: (Long) -> Unit) {
  val application = LocalContext.current.applicationContext as Application
  val viewModel = viewModel { ChannelsViewModel(application, providerId) }
  val channels = viewModel.channels.collectAsLazyPagingItems()
  val filters by viewModel.filters.collectAsStateWithLifecycle()
  val groups by remember { viewModel.groups }.collectAsStateWithLifecycle(emptyList())
  val provider by viewModel.provider.collectAsStateWithLifecycle()
  val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
  val error by viewModel.error.collectAsStateWithLifecycle()
  val hasFavourites by remember { viewModel.hasFavourites }.collectAsStateWithLifecycle(null)
  val hasRecents by remember { viewModel.hasRecents }.collectAsStateWithLifecycle(null)
  val snackbar = remember { SnackbarHostState() }
  val appContext = LocalContext.current.applicationContext
  val grid by remember { appContext.channelGrid() }.collectAsStateWithLifecycle(false)
  val scope = rememberCoroutineScope()

  LaunchedEffect(error) {
    error?.let {
      snackbar.showSnackbar(it)
      viewModel.errorShown()
    }
  }

  LaunchedEffect(groups) {
    if (groups.isNotEmpty() && filters.group != null && filters.group !in groups) viewModel.setGroup(null)
  }

  LaunchedEffect(hasFavourites) {
    if (hasFavourites == false && filters.favouritesOnly) viewModel.setGroup(null)
  }

  LaunchedEffect(hasRecents) {
    if (hasRecents == false && filters.recentOnly) viewModel.setGroup(null)
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { ScrollingText(provider?.name.orEmpty()) },
        navigationIcon = {
          IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), "Back") }
        },
        actions = {
          IconButton(onClick = { scope.launch { appContext.setChannelGrid(!grid) } }) {
            Icon(
              painterResource(if (grid) R.drawable.ic_list else R.drawable.ic_grid),
              if (grid) "Show as list" else "Show as grid",
            )
          }
          if (refreshing) {
            Box(Modifier.size(48.dp), Alignment.Center) { LoadingIndicator(Modifier.size(28.dp)) }
          } else {
            IconButton(onClick = viewModel::refresh) { Icon(painterResource(R.drawable.ic_refresh), "Refresh channels") }
          }
        },
      )
    },
    snackbarHost = { SnackbarHost(snackbar) },
  ) { padding ->
    Column(Modifier.fillMaxSize().padding(padding)) {
      OutlinedTextField(
        value = filters.search,
        onValueChange = viewModel::setSearch,
        placeholder = { Text("Search channels") },
        singleLine = true,
        shape = MaterialTheme.shapes.extraLarge,
        trailingIcon = if (filters.search.isEmpty()) null else {
          { TextButton(onClick = { viewModel.setSearch("") }) { Text("Clear") } }
        },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      )
      LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        item {
          FilterChip(
            selected = filters.group == null && !filters.favouritesOnly && !filters.recentOnly,
            onClick = { viewModel.setGroup(null) },
            label = { Text("All") },
          )
        }
        if (hasRecents == true) {
          item {
            FilterChip(
              selected = filters.recentOnly,
              onClick = viewModel::showRecent,
              label = { Text("Recently Played") },
              leadingIcon = {
                Icon(painterResource(R.drawable.ic_timer), null, Modifier.size(FilterChipDefaults.IconSize))
              },
            )
          }
        }
        if (hasFavourites == true) {
          item {
            FilterChip(
              selected = filters.favouritesOnly,
              onClick = viewModel::showFavourites,
              label = { Text("Favourites") },
              leadingIcon = {
                Icon(painterResource(R.drawable.ic_star), null, Modifier.size(FilterChipDefaults.IconSize))
              },
            )
          }
        }
        items(groups, key = { it }) { group ->
          FilterChip(
            selected = filters.group == group,
            onClick = { viewModel.setGroup(group) },
            label = { ScrollingText(group, Modifier.widthIn(max = 140.dp)) },
          )
        }
      }

      val list: @Composable () -> Unit = {
        val empty = channels.itemCount == 0 && channels.loadState.refresh is LoadState.NotLoading

        LazyVerticalGrid(
          columns = GridCells.Fixed(if (grid) 3 else 2),
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(if (grid) 12.dp else 4.dp),
        ) {
          items(channels.itemCount, key = channels.itemKey { it.id }) { index ->
            channels[index]?.let { channel ->
              ChannelItem(channel.name, channel.logoUrl, channel.isFavourite, grid, { onPlay(channel.id) }, { viewModel.toggleFavourite(channel) }, streamUrl = channel.streamUrl)
            }
          }

          if (empty) {
            item(span = { GridItemSpan(maxLineSpan) }) {
              Box(Modifier.fillMaxWidth().padding(48.dp), Alignment.Center) { Text("No channels found") }
            }
          }
        }
      }
      if (provider?.sourceType == SourceType.URL) {
        PullToRefreshBox(
          isRefreshing = refreshing,
          onRefresh = viewModel::refresh,
          modifier = Modifier.fillMaxSize(),
        ) { list() }
      } else {
        list()
      }
    }
  }
}
