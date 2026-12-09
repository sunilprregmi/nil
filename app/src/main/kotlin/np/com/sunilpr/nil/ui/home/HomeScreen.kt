@file:OptIn(
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
  ExperimentalFoundationApi::class,
)

package np.com.sunilpr.nil.ui.home

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import np.com.sunilpr.nil.NilApp
import np.com.sunilpr.nil.R
import np.com.sunilpr.nil.data.Provider
import np.com.sunilpr.nil.data.SourceType
import np.com.sunilpr.nil.data.hideHomeAddProvider
import np.com.sunilpr.nil.data.homeGrid
import np.com.sunilpr.nil.data.mergeDuplicates
import np.com.sunilpr.nil.data.setHomeGrid
import np.com.sunilpr.nil.ui.LocalListOptions
import np.com.sunilpr.nil.ui.QrImportDialog
import np.com.sunilpr.nil.ui.ScrollingText
import np.com.sunilpr.nil.ui.provider.ProviderLogo
import np.com.sunilpr.nil.ui.rememberBackupFileImporter

@Composable
fun HomeScreen(
  onAdd: () -> Unit,
  onOpen: (Long) -> Unit,
  onEdit: (Long) -> Unit,
  bottomBar: @Composable () -> Unit,
) {
  val context = LocalContext.current.applicationContext
  val repository = remember { (context as NilApp).repository }
  val providers by remember { repository.observeProviders() }.collectAsStateWithLifecycle(null)

  val merge by remember { context.mergeDuplicates() }.collectAsStateWithLifecycle(true)
  val counts by remember(merge) { repository.observeCounts(merge) }.collectAsStateWithLifecycle(emptyList())
  val countOf = remember(counts) { counts.associate { it.providerId to it.total } }
  val grid by remember { context.homeGrid() }.collectAsStateWithLifecycle(null)
  val hideAdd by remember { context.hideHomeAddProvider() }.collectAsStateWithLifecycle(false)
  val showUrl = LocalListOptions.current.showUrl
  val gridState = rememberLazyGridState()
  var fabExpanded by remember { mutableStateOf(true) }
  var fabTick by remember { mutableIntStateOf(0) }
  LaunchedEffect(fabTick, fabExpanded) {
    if (!fabExpanded) {
      delay(10_000)
      fabExpanded = true
    }
  }
  LaunchedEffect(gridState) {
    snapshotFlow { !gridState.canScrollBackward }.collect { if (it) fabExpanded = true }
  }
  val fabScroll = remember {
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (available.y < -2f) {
          fabExpanded = false
          fabTick++
        } else if (available.y > 2f) {
          fabTick++
        }
        return Offset.Zero
      }
    }
  }
  val scope = rememberCoroutineScope()
  var deleting by remember { mutableStateOf<Provider?>(null) }
  val importBackup = rememberBackupFileImporter()
  var qrImport by remember { mutableStateOf(false) }
  val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

  Scaffold(
    modifier = Modifier.nestedScroll(scroll.nestedScrollConnection).nestedScroll(fabScroll),
    topBar = {
      np.com.sunilpr.nil.ui.ReachableTopBar(
        title = "Nil Player",
        scroll = scroll,
        large = true,
        actions = {
          grid?.let { isGrid ->
            IconButton(onClick = { scope.launch { context.setHomeGrid(!isGrid) } }) {
              Icon(
                painterResource(if (isGrid) R.drawable.ic_list else R.drawable.ic_grid),
                if (isGrid) "Show as list" else "Show as grid",
              )
            }
          }
        },
      )
    },
    floatingActionButton = {
      if (!hideAdd || providers.isNullOrEmpty()) ExtendedFloatingActionButton(
        onClick = onAdd,
        expanded = fabExpanded,
        icon = { Icon(painterResource(R.drawable.ic_add), "Add provider") },
        text = { Text("Add provider") },
      )
    },
    bottomBar = bottomBar,
  ) { padding ->
    val list = providers
    val isGrid = grid

    val spacing = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 96.dp)
    val area = Modifier.fillMaxSize().padding(padding)
    when {
      list == null || isGrid == null -> Box(area, Alignment.Center) { LoadingIndicator() }
      list.isEmpty() -> Box(area.padding(24.dp), Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
          Text(
            "Add your first provider",
            style = MaterialTheme.typography.headlineSmallEmphasized,
            textAlign = TextAlign.Center,
          )
          Text(
            "Or bring your providers over from another phone.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
          FilledTonalButton(onClick = importBackup, shapes = ButtonDefaults.shapes()) { Text("Import from backup") }
          OutlinedButton(onClick = { qrImport = true }) { Text("Import via QR") }
        }
      }
      else -> LazyVerticalGrid(
        columns = GridCells.Fixed(if (isGrid) 3 else 1),
        state = gridState,
        modifier = area,
        contentPadding = spacing,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        items(list, key = { it.id }) { provider ->
          ProviderItem(
            provider,
            { onOpen(provider.id) },
            { scope.launch { repository.setProviderFavourite(provider, !provider.isFavourite) } },
            { onEdit(provider.id) },
            { deleting = provider },
          ) {
            if (isGrid) {
              Column(
                Modifier.fillMaxWidth().padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                FavouriteBadge(provider.isFavourite, countOf[provider.id]) { ProviderLogo(provider.logoType, provider.logoValue, size = 96.dp, seed = provider.id) }
                ScrollingText(
                  provider.name,
                  style = MaterialTheme.typography.labelLarge,
                  textAlign = TextAlign.Center,
                )
                if (showUrl && provider.sourceType == SourceType.URL) ProviderUrl(provider.source, TextAlign.Center)
              }
            } else {
              Row(
                Modifier.fillMaxWidth().padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                FavouriteBadge(provider.isFavourite, null) { ProviderLogo(provider.logoType, provider.logoValue, size = 56.dp, seed = provider.id) }
                Column(Modifier.weight(1f)) {
                  ScrollingText(provider.name, style = MaterialTheme.typography.labelLarge)
                  if (showUrl && provider.sourceType == SourceType.URL) ProviderUrl(provider.source, TextAlign.Start)
                }
                countOf[provider.id]?.let {
                  Text(
                    it.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp),
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  if (qrImport) QrImportDialog { qrImport = false }

  deleting?.let { provider ->
    AlertDialog(
      onDismissRequest = { deleting = null },
      icon = { Icon(painterResource(R.drawable.ic_delete), null) },
      title = { Text("Delete provider?") },
      text = { Text("\"${provider.name}\" and its channels and favourites will be removed.") },
      confirmButton = {
        Button(
          onClick = {
            deleting = null
            scope.launch {
              repository.deleteProvider(provider)
              np.com.sunilpr.nil.data.UpdateWorker.cancel(context, provider.id)
              releaseFile(context, provider, providers.orEmpty())
            }
          },
          shapes = ButtonDefaults.shapes(),
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
        ) { Text("Delete") }
      },
      dismissButton = {
        FilledTonalButton(onClick = { deleting = null }, shapes = ButtonDefaults.shapes()) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun ProviderItem(
  provider: Provider,
  onClick: () -> Unit,
  onFavourite: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
  content: @Composable () -> Unit,
) {
  var menu by remember(provider.id) { mutableStateOf(false) }
  Box {
    Box(
      Modifier
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.large)
        .combinedClickable(
          onClick = onClick,
          onLongClickLabel = "Edit or delete",
          onLongClick = { menu = true },
        ),
    ) { content() }
    DropdownMenuPopup(expanded = menu, onDismissRequest = { menu = false }) {
      DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 3)) {
        DropdownMenuItem(
          text = { Text(if (provider.isFavourite) "Remove from favourites" else "Add to favourites") },
          onClick = { menu = false; onFavourite() },
          shape = MenuDefaults.itemShape(0, 1).shape,
          leadingIcon = {
            Icon(painterResource(if (provider.isFavourite) R.drawable.ic_star_outline else R.drawable.ic_star), null)
          },
        )
      }
      Spacer(Modifier.height(MenuDefaults.GroupSpacing))
      DropdownMenuGroup(shapes = MenuDefaults.groupShape(1, 3)) {
        DropdownMenuItem(
          text = { Text("Edit") },
          onClick = { menu = false; onEdit() },
          shape = MenuDefaults.itemShape(0, 1).shape,
          leadingIcon = { Icon(painterResource(R.drawable.ic_edit), null) },
        )
      }
      Spacer(Modifier.height(MenuDefaults.GroupSpacing))
      DropdownMenuGroup(shapes = MenuDefaults.groupShape(2, 3)) {
        DropdownMenuItem(
          text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
          onClick = { menu = false; onDelete() },
          shape = MenuDefaults.itemShape(0, 1).shape,
          leadingIcon = { Icon(painterResource(R.drawable.ic_delete), null, tint = MaterialTheme.colorScheme.error) },
        )
      }
    }
  }
}

@Composable
private fun ProviderUrl(url: String, align: TextAlign) {
  ScrollingText(
    url,
    style = MaterialTheme.typography.labelSmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = align,
    modifier = Modifier.fillMaxWidth(),
  )
}

@Composable
private fun FavouriteBadge(favourite: Boolean, count: Int?, content: @Composable () -> Unit) {
  Box {
    content()

    if (count != null) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        border = androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.background),
        modifier = Modifier.align(Alignment.BottomEnd),
      ) {
        Text(
          count.toString(),
          style = MaterialTheme.typography.labelSmall,
          modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
      }
    }
    if (favourite) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.align(Alignment.TopEnd),
      ) {
        Icon(painterResource(R.drawable.ic_star), "Favourite", Modifier.padding(3.dp).size(14.dp))
      }
    }
  }
}

private fun releaseFile(context: Context, removed: Provider, all: List<Provider>) {
  if (removed.sourceType != SourceType.FILE) return
  if (all.any { it.id != removed.id && it.source == removed.source }) return
  runCatching {
    context.contentResolver.releasePersistableUriPermission(
      Uri.parse(removed.source), Intent.FLAG_GRANT_READ_URI_PERMISSION,
    )
  }
}
