@file:OptIn(
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
  ExperimentalFoundationApi::class,
)

package np.com.sunilpr.nil.ui.home

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import np.com.sunilpr.nil.NilApp
import np.com.sunilpr.nil.R
import np.com.sunilpr.nil.data.Provider
import np.com.sunilpr.nil.data.SourceType
import np.com.sunilpr.nil.data.hideHomeAddProvider
import np.com.sunilpr.nil.data.hiddenProviders
import np.com.sunilpr.nil.data.setProviderHidden
import androidx.compose.runtime.saveable.rememberSaveable
import np.com.sunilpr.nil.data.homeGrid
import np.com.sunilpr.nil.data.mergeDuplicates
import np.com.sunilpr.nil.data.setHomeGrid
import np.com.sunilpr.nil.ui.LocalListOptions
import np.com.sunilpr.nil.data.Backup
import np.com.sunilpr.nil.data.RestoreState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import np.com.sunilpr.nil.ui.ScrollingText
import np.com.sunilpr.nil.ui.channels.ChannelItem
import np.com.sunilpr.nil.ui.channels.ChannelStrip
import np.com.sunilpr.nil.ui.channels.SectionTitle
import np.com.sunilpr.nil.ui.provider.ProviderLogo
import np.com.sunilpr.nil.ui.rememberBackupFileImporter
import np.com.sunilpr.nil.ui.search.SearchViewModel

@Composable
fun HomeScreen(
  onAdd: () -> Unit,
  onOpen: (Long) -> Unit,
  onEdit: (Long) -> Unit,
  onPlay: (Long) -> Unit,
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
  val search = viewModel { SearchViewModel(context as Application) }
  val continueWatching by search.continueWatching.collectAsStateWithLifecycle()
  val restore by Backup.state.collectAsStateWithLifecycle()
  val hidden by remember { context.hiddenProviders() }.collectAsStateWithLifecycle(emptySet())
  var showHidden by rememberSaveable { mutableStateOf(false) }
  val providerMap = remember(providers) { providers.orEmpty().associateBy { it.id } }
  val gridState = rememberLazyGridState()
  val scope = rememberCoroutineScope()
  var deleting by remember { mutableStateOf<Provider?>(null) }
  val importBackup = rememberBackupFileImporter()
  val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
  val restoring = restore is RestoreState.Running
  val anyHidden = providers.orEmpty().any { it.id in hidden }
  LaunchedEffect(anyHidden) { if (!anyHidden) showHidden = false }

  LaunchedEffect(restore) {
    if (restore is RestoreState.Finished) {
      delay(5_000)
      Backup.clear()
    }
  }

  Scaffold(
    modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
    topBar = {
      np.com.sunilpr.nil.ui.ReachableTopBar(
        title = "Home",
        scroll = scroll,
        large = true,
        actions = {
          if (anyHidden) {
            IconButton(onClick = { showHidden = !showHidden }) {
              Icon(
                painterResource(if (showHidden) R.drawable.ic_visibility else R.drawable.ic_visibility_off),
                if (showHidden) "Hide hidden providers" else "Show hidden providers",
              )
            }
          }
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
      if (!hideAdd && !providers.isNullOrEmpty()) FloatingActionButton(onClick = onAdd) {
        Icon(painterResource(R.drawable.ic_add), "Add")
      }
    },
    bottomBar = bottomBar,
  ) { padding ->
    val all = providers
    val list = all?.filter { showHidden || it.id !in hidden }
    val isGrid = grid

    val area = Modifier.fillMaxSize().padding(padding)
    Column(area) {
      RestoreBanner(restore, Modifier.padding(horizontal = 16.dp))
      Box(Modifier.fillMaxWidth().weight(1f)) {
        when {
          list == null || isGrid == null -> Box(Modifier.fillMaxSize(), Alignment.Center) { LoadingIndicator() }
          all.orEmpty().isEmpty() -> if (!restoring) EmptyHome(onAdd, importBackup)
          list.isEmpty() -> Column(
            Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            Text("All providers are hidden", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            FilledTonalButton(onClick = { showHidden = true }, shapes = ButtonDefaults.shapes()) { Text("Show hidden") }
          }
          else -> LazyVerticalGrid(
            columns = GridCells.Fixed(if (isGrid) 3 else 1),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(if (isGrid) 10.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (isGrid) 10.dp else 12.dp),
          ) {
            val recent = if (showHidden) continueWatching else continueWatching.filter { it.providerId !in hidden }
            if (recent.isNotEmpty()) {
              item(key = "continue-title", span = { GridItemSpan(maxLineSpan) }) { SectionTitle("Continue watching") }
              item(key = "continue-row", span = { GridItemSpan(maxLineSpan) }) {
                ChannelStrip(
                  recent.take(5),
                  providerMap,
                  { onPlay(it.id) },
                  contentPadding = PaddingValues(0.dp),
                )
              }
              item(key = "providers-title", span = { GridItemSpan(maxLineSpan) }) { SectionTitle("Providers") }
            }
            items(list, key = { "p${it.id}" }) { provider ->
              val count = countOf[provider.id]?.let { if (it == 1) "1 channel" else "$it channels" }
              Box(Modifier.animateItem()) {
                ProviderItem(
                  provider,
                  { onOpen(provider.id) },
                  { scope.launch { repository.setProviderFavourite(provider, !provider.isFavourite) } },
                  { onEdit(provider.id) },
                  { deleting = provider },
                  isGrid,
                  provider.id in hidden,
                  { scope.launch { context.setProviderHidden(provider.id, provider.id !in hidden) } },
                ) {
                  if (isGrid) {
                    Column(
                      Modifier.fillMaxWidth().padding(vertical = 4.dp),
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                        ProviderLogo(provider.logoType, provider.logoValue, Modifier.fillMaxSize(), size = null, seed = provider.id, name = provider.name)
                        if (count != null) {
                          Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.align(Alignment.BottomEnd).border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
                          ) {
                            Text(
                              countOf[provider.id].toString(),
                              style = MaterialTheme.typography.labelMedium,
                              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                          }
                        }
                        if (provider.isFavourite) {
                          Icon(
                            painterResource(R.drawable.ic_star),
                            "Favourite",
                            Modifier.align(Alignment.TopEnd).size(20.dp),
                            tint = MaterialTheme.colorScheme.primary,
                          )
                        }
                      }
                      ScrollingText(
                        provider.name,
                        style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                      )
                      if (showUrl && provider.sourceType == SourceType.URL) ProviderUrl(provider.source, TextAlign.Center)
                    }
                  } else {
                    Row(
                      Modifier.fillMaxWidth().padding(start = 16.dp, top = 10.dp, end = 4.dp, bottom = 10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                      ProviderLogo(provider.logoType, provider.logoValue, size = 48.dp, seed = provider.id, name = provider.name)
                      Column(Modifier.weight(1f)) {
                        ScrollingText(provider.name, style = MaterialTheme.typography.titleMedium)
                        if (count != null) CountLine(count, TextAlign.Start)
                        if (showUrl && provider.sourceType == SourceType.URL) ProviderUrl(provider.source, TextAlign.Start)
                      }
                      IconButton(
                        onClick = { scope.launch { repository.setProviderFavourite(provider, !provider.isFavourite) } },
                      ) {
                        Icon(
                          painterResource(if (provider.isFavourite) R.drawable.ic_star else R.drawable.ic_star_outline),
                          if (provider.isFavourite) "Remove from favourites" else "Add to favourites",
                          tint = if (provider.isFavourite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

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
              context.setProviderHidden(provider.id, false)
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
  plain: Boolean,
  hidden: Boolean,
  onHide: () -> Unit,
  content: @Composable () -> Unit,
) {
  var menu by remember(provider.id) { mutableStateOf(false) }
  Box {
    Surface(
      shape = if (plain) RoundedCornerShape(16.dp) else CardShape,
      color = if (plain) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
      modifier = Modifier.fillMaxWidth().alpha(if (hidden) 0.5f else 1f),
    ) {
      Box(
        Modifier.combinedClickable(
          onClick = onClick,
          onLongClickLabel = "Favourite, edit or delete",
          onLongClick = { menu = true },
        ),
      ) { content() }
    }
    DropdownMenuPopup(expanded = menu, onDismissRequest = { menu = false }) {
      DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 4)) {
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
      DropdownMenuGroup(shapes = MenuDefaults.groupShape(1, 4)) {
        DropdownMenuItem(
          text = { Text("Edit") },
          onClick = { menu = false; onEdit() },
          shape = MenuDefaults.itemShape(0, 1).shape,
          leadingIcon = { Icon(painterResource(R.drawable.ic_edit), null) },
        )
      }
      Spacer(Modifier.height(MenuDefaults.GroupSpacing))
      DropdownMenuGroup(shapes = MenuDefaults.groupShape(2, 4)) {
        DropdownMenuItem(
          text = { Text(if (hidden) "Unhide provider" else "Hide provider") },
          onClick = { menu = false; onHide() },
          shape = MenuDefaults.itemShape(0, 1).shape,
          leadingIcon = { Icon(painterResource(if (hidden) R.drawable.ic_visibility else R.drawable.ic_visibility_off), null) },
        )
      }
      Spacer(Modifier.height(MenuDefaults.GroupSpacing))
      DropdownMenuGroup(shapes = MenuDefaults.groupShape(3, 4)) {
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
private fun CountLine(text: String, align: TextAlign) {
  Text(
    text,
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = align,
    modifier = Modifier.fillMaxWidth(),
  )
}

@Composable
private fun EmptyHome(onAdd: () -> Unit, onRestore: () -> Unit) {
  Column(
    Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 24.dp),
    verticalArrangement = Arrangement.Bottom,
  ) {
    Icon(
      painterResource(R.drawable.ic_home),
      null,
      Modifier.size(56.dp),
      tint = MaterialTheme.colorScheme.primary,
    )
    Spacer(Modifier.height(24.dp))
    Text("Add your first provider", style = MaterialTheme.typography.headlineMedium)
    Spacer(Modifier.height(8.dp))
    Text(
      "Paste a playlist link, pick a file, or bring everything back from a backup.",
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(32.dp))
    Button(
      onClick = onAdd,
      shapes = ButtonDefaults.shapes(),
      modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) {
      Icon(painterResource(R.drawable.ic_add), null, Modifier.size(ButtonDefaults.IconSize))
      Spacer(Modifier.width(ButtonDefaults.IconSpacing))
      Text("Add provider", style = MaterialTheme.typography.titleMedium)
    }
    Spacer(Modifier.height(8.dp))
    FilledTonalButton(
      onClick = onRestore,
      shapes = ButtonDefaults.shapes(),
      modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) {
      Icon(painterResource(R.drawable.ic_paste), null, Modifier.size(ButtonDefaults.IconSize))
      Spacer(Modifier.width(ButtonDefaults.IconSpacing))
      Text("Restore from backup", style = MaterialTheme.typography.titleMedium)
    }
  }
}

@Composable
private fun RestoreBanner(state: RestoreState, modifier: Modifier = Modifier) {
  var last by remember { mutableStateOf<RestoreState?>(null) }
  if (state !is RestoreState.Idle) last = state
  AnimatedVisibility(
    visible = state !is RestoreState.Idle,
    modifier = modifier,
    enter = expandVertically() + fadeIn(),
    exit = shrinkVertically() + fadeOut(),
  ) {
    val shown = last
    val running = shown as? RestoreState.Running
    val finished = shown as? RestoreState.Finished
    val target = if (running != null && running.total > 0) running.done / running.total.toFloat() else if (finished != null) 1f else 0f
    val progress by animateFloatAsState(target, tween(400), label = "restore progress")
    Surface(
      shape = RoundedCornerShape(28.dp),
      color = if (finished != null && !finished.success) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
      modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    ) {
      Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          when {
            finished != null -> if (finished.success) "Restore complete" else "Restore failed"
            else -> "Restoring providers"
          },
          style = MaterialTheme.typography.titleMedium,
        )
        Text(
          when {
            finished != null -> finished.message
            running != null && running.total > 0 -> "${running.done} of ${running.total} loaded"
            else -> "Reading backup"
          },
          style = MaterialTheme.typography.bodyMedium,
        )
        if (running != null && running.total == 0) {
          LinearWavyProgressIndicator(Modifier.fillMaxWidth())
        } else {
          LinearWavyProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        }
      }
    }
  }
}

private val CardShape = RoundedCornerShape(28.dp)

private fun releaseFile(context: Context, removed: Provider, all: List<Provider>) {
  if (removed.sourceType != SourceType.FILE) return
  if (all.any { it.id != removed.id && it.source == removed.source }) return
  if (removed.source.startsWith("file:")) {
    runCatching {
      val file = java.io.File(requireNotNull(Uri.parse(removed.source).path))
      if (file.startsWith(context.filesDir)) file.delete()
    }
    return
  }
  runCatching {
    context.contentResolver.releasePersistableUriPermission(
      Uri.parse(removed.source), Intent.FLAG_GRANT_READ_URI_PERMISSION,
    )
  }
}
