@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui.search

import np.com.sunilpr.nil.ui.reachableScroll
import np.com.sunilpr.nil.ui.ReachableTopBar
import android.app.Application
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.map
import np.com.sunilpr.nil.NilApp
import np.com.sunilpr.nil.R
import np.com.sunilpr.nil.ui.channels.ChannelItem

@Composable
fun SearchScreen(onPlay: (Long) -> Unit, bottomBar: @Composable () -> Unit) {
  val application = LocalContext.current.applicationContext as Application
  val viewModel = viewModel { SearchViewModel(application) }
  val query by viewModel.query.collectAsStateWithLifecycle()
  val results by viewModel.results.collectAsStateWithLifecycle()
  val providers by remember { (application as NilApp).repository.observeProviders().map { list -> list.associateBy { it.id } } }
    .collectAsStateWithLifecycle(emptyMap())
  val state = rememberLazyGridState()

  LaunchedEffect(query) { state.scrollToItem(0) }

  val scroll = androidx.compose.material3.TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
  Scaffold(
    modifier = Modifier.reachableScroll(scroll),
    topBar = { ReachableTopBar("Search", scroll, large = false) },
    bottomBar = bottomBar,
  ) { padding ->
    Column(Modifier.fillMaxSize().padding(padding)) {
      OutlinedTextField(
        value = query,
        onValueChange = viewModel::setQuery,
        placeholder = { Text("Search all channels") },
        singleLine = true,
        shape = MaterialTheme.shapes.extraLarge,
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
        trailingIcon = if (query.isEmpty()) null else {
          { TextButton(onClick = { viewModel.setQuery("") }) { Text("Clear") } }
        },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      )
      val list = results
      when {
        list == null -> Box(Modifier.fillMaxSize(), Alignment.Center) { LoadingIndicator() }
        list.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
          Text(if (query.isBlank()) "Add a provider to see channels here" else "No channels found")
        }
        else -> LazyVerticalGrid(
          columns = GridCells.Fixed(3),
          state = state,
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          items(list, key = { it.id }) { channel ->
            ChannelItem(
              channel.name,
              channel.logoUrl,
              channel.isFavourite,
              true,
              { onPlay(channel.id) },
              { viewModel.toggleFavourite(channel) },
              providers[channel.providerId],
              channel.streamUrl,
            )
          }
        }
      }
    }
  }
}
