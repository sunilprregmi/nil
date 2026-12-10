@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui.channels

import android.app.Application
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import np.com.sunilpr.nil.R
import np.com.sunilpr.nil.data.LockState
import np.com.sunilpr.nil.data.ParentalLock
import np.com.sunilpr.nil.data.channelGrid
import np.com.sunilpr.nil.data.channelSortByGroup
import np.com.sunilpr.nil.data.setChannelGrid
import np.com.sunilpr.nil.data.setChannelSortByGroup
import np.com.sunilpr.nil.data.setGroupLocked
import np.com.sunilpr.nil.data.unlockWithPin
import np.com.sunilpr.nil.ui.GroupLockDialog
import np.com.sunilpr.nil.ui.NewPinDialog
import np.com.sunilpr.nil.ui.PinDialog
import np.com.sunilpr.nil.ui.ReachableTopBar
import np.com.sunilpr.nil.ui.ScrollingText
import np.com.sunilpr.nil.ui.SearchField
import np.com.sunilpr.nil.ui.reachHandle
import np.com.sunilpr.nil.ui.reachableScroll

@Composable
fun ChannelsScreen(providerId: Long, onBack: () -> Unit, onPlay: (Long) -> Unit) {
  val application = LocalContext.current.applicationContext as Application
  val viewModel = viewModel { ChannelsViewModel(application, providerId) }
  val rows = viewModel.rows.collectAsLazyPagingItems()
  val filters by viewModel.filters.collectAsStateWithLifecycle()
  val groups by remember { viewModel.groups }.collectAsStateWithLifecycle(emptyList())
  val allGroups by remember { viewModel.allGroups }.collectAsStateWithLifecycle(emptyList())
  val lockState by remember { viewModel.lockState }.collectAsStateWithLifecycle(LockState())
  val unlocked by ParentalLock.unlocked.collectAsStateWithLifecycle()
  var askPinFor by remember { mutableStateOf<String?>(null) }
  var askUnlock by remember { mutableStateOf(false) }
  var setPin by remember { mutableStateOf(false) }
  var afterAuth by remember { mutableStateOf<String?>(null) }
  var groupOptions by remember { mutableStateOf<String?>(null) }
  var manage by remember { mutableStateOf(false) }
  val provider by viewModel.provider.collectAsStateWithLifecycle()
  val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
  val error by viewModel.error.collectAsStateWithLifecycle()
  val hasFavourites by remember { viewModel.hasFavourites }.collectAsStateWithLifecycle(null)
  val hasRecents by remember { viewModel.hasRecents }.collectAsStateWithLifecycle(null)
  val snackbar = remember { SnackbarHostState() }
  val appContext = LocalContext.current.applicationContext
  val grid by remember { appContext.channelGrid() }.collectAsStateWithLifecycle(false)
  val byGroup by remember { appContext.channelSortByGroup() }.collectAsStateWithLifecycle(false)
  val scope = rememberCoroutineScope()
  var more by remember { mutableStateOf(false) }
  val gridState = rememberLazyGridState()
  val showTop by remember { derivedStateOf { gridState.firstVisibleItemIndex > 12 } }
  val scrollKey = "${filters.group}|${filters.favouritesOnly}|${filters.recentOnly}|${filters.search}|$byGroup"
  var lastScrollKey by rememberSaveable { mutableStateOf(scrollKey) }
  LaunchedEffect(scrollKey) {
    if (lastScrollKey != scrollKey) {
      gridState.scrollToItem(0)
      lastScrollKey = scrollKey
    }
  }

  LaunchedEffect(error) {
    error?.let {
      snackbar.showSnackbar(it)
      viewModel.errorShown()
    }
  }

  LaunchedEffect(groups) {
    if (groups.isNotEmpty() && filters.group != null && filters.group !in groups) viewModel.setGroup(null)
  }

  LaunchedEffect(unlocked, lockState) {
    val current = filters.group
    if (current != null && lockState.pinSet && !unlocked && ParentalLock.key(providerId, current) in lockState.locked) viewModel.setGroup(null)
  }

  LaunchedEffect(hasFavourites) {
    if (hasFavourites == false && filters.favouritesOnly) viewModel.setGroup(null)
  }

  LaunchedEffect(hasRecents) {
    if (hasRecents == false && filters.recentOnly) viewModel.setGroup(null)
  }

  val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
  Scaffold(
    modifier = Modifier.reachableScroll(scroll),
    topBar = {
      ReachableTopBar(
        scroll = scroll,
        large = false,
        title = { ScrollingText(provider?.name.orEmpty()) },
        navigationIcon = {
          IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), "Back") }
        },
        actions = {
          if (refreshing) {
            Box(Modifier.size(48.dp), Alignment.Center) { LoadingIndicator(Modifier.size(28.dp)) }
          } else {
            IconButton(onClick = viewModel::refresh) { Icon(painterResource(R.drawable.ic_refresh), "Refresh channels") }
          }
          IconButton(onClick = { scope.launch { appContext.setChannelGrid(!grid) } }) {
            Icon(
              painterResource(if (grid) R.drawable.ic_list else R.drawable.ic_grid),
              if (grid) "Show as list" else "Show as grid",
            )
          }
          Box {
            IconButton(onClick = { more = true }) { Icon(painterResource(R.drawable.ic_more), "More") }
            DropdownMenuPopup(expanded = more, onDismissRequest = { more = false }) {
              DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 2)) {
                DropdownMenuItem(
                  text = { Text(if (byGroup) "Sort by playlist order" else "Sort by group") },
                  onClick = { more = false; scope.launch { appContext.setChannelSortByGroup(!byGroup) } },
                  shape = MenuDefaults.itemShape(0, 1).shape,
                  leadingIcon = { Icon(painterResource(R.drawable.ic_list), null) },
                )
              }
              Spacer(Modifier.height(MenuDefaults.GroupSpacing))
              DropdownMenuGroup(shapes = MenuDefaults.groupShape(1, 2)) {
                DropdownMenuItem(
                  text = {
                    Text(
                      when {
                        !lockState.pinSet -> "Set up parental lock"
                        !unlocked -> "Unlock groups"
                        else -> "Parental lock"
                      },
                    )
                  },
                  onClick = {
                    more = false
                    when {
                      !lockState.pinSet -> setPin = true
                      !unlocked -> askUnlock = true
                      else -> manage = true
                    }
                  },
                  shape = MenuDefaults.itemShape(0, 1).shape,
                  leadingIcon = {
                    Icon(
                      painterResource(R.drawable.ic_lock),
                      null,
                      tint = if (lockState.pinSet && unlocked) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                    )
                  },
                )
              }
            }
          }
        },
      )
    },
    snackbarHost = { SnackbarHost(snackbar) },
  ) { padding ->
    Column(Modifier.fillMaxSize().padding(padding)) {
      Column(Modifier.reachHandle(scroll)) {
        SearchField(
          value = filters.search,
          onValueChange = viewModel::setSearch,
          placeholder = "Search channels",
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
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
            val isLocked = lockState.pinSet && !unlocked && ParentalLock.key(providerId, group) in lockState.locked
            LongPressChip(
              selected = filters.group == group,
              onClick = { if (isLocked) askPinFor = group else viewModel.setGroup(group) },
              onLongClick = {
                when {
                  !lockState.pinSet -> { afterAuth = group; setPin = true }
                  !unlocked -> { afterAuth = group; askUnlock = true }
                  else -> groupOptions = group
                }
              },
              label = { ScrollingText(group, Modifier.widthIn(max = 140.dp)) },
              leadingIcon = if (isLocked) {
                { Icon(painterResource(R.drawable.ic_lock), null, Modifier.size(FilterChipDefaults.IconSize)) }
              } else null,
            )
          }
        }

      }

      askPinFor?.let { target ->
        PinDialog(
          title = "Enter PIN",
          message = "This group is locked.",
          onDismiss = { askPinFor = null },
          onSubmit = { appContext.unlockWithPin(it) },
          onSuccess = { viewModel.setGroup(target) },
        )
      }
      if (askUnlock) {
        PinDialog(
          title = "Unlock groups",
          message = "Enter your PIN to show locked and hidden groups.",
          confirmLabel = "Unlock",
          onDismiss = { askUnlock = false; afterAuth = null },
          onSubmit = { appContext.unlockWithPin(it) },
          onSuccess = { afterAuth?.let { groupOptions = it } },
        )
      }
      if (setPin) NewPinDialog(
        onDismiss = { setPin = false; afterAuth = null },
        onDone = { afterAuth?.let { groupOptions = it } ?: run { manage = true } },
      )
      groupOptions?.let { target ->
        val isLocked = ParentalLock.key(providerId, target) in lockState.locked
        AlertDialog(
          onDismissRequest = { groupOptions = null },
          title = { Text(target) },
          text = {
            Text(
              if (isLocked) "This group is locked. Remove the lock to open it without a PIN."
              else "Lock this group so it needs your PIN to open. It also stays out of All, Favourites and search while locked.",
            )
          },
          confirmButton = {
            TextButton(onClick = {
              scope.launch { appContext.setGroupLocked(providerId, target, !isLocked) }
              groupOptions = null
            }) { Text(if (isLocked) "Remove lock" else "Lock group") }
          },
          dismissButton = { TextButton(onClick = { groupOptions = null }) { Text("Cancel") } },
        )
      }
      if (manage) GroupLockDialog(providerId, allGroups, lockState, onDismiss = { manage = false })
      Box(Modifier.fillMaxWidth().weight(1f)) {
        val empty = rows.itemCount == 0 && rows.loadState.refresh is LoadState.NotLoading
        LazyVerticalGrid(
          columns = GridCells.Fixed(if (grid) 3 else 2),
          state = gridState,
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(if (grid) 12.dp else 8.dp),
        ) {
          items(
            count = rows.itemCount,
            key = rows.itemKey { it.key },
            span = { index -> if (rows.peek(index) is ChannelRow.Header) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
          ) { index ->
            when (val row = rows[index]) {
              is ChannelRow.Header -> Text(
                row.group,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 2.dp),
              )
              is ChannelRow.Item -> {
                val channel = row.channel
                ChannelItem(
                  channel.name,
                  channel.logoUrl,
                  channel.isFavourite,
                  grid,
                  { onPlay(channel.id) },
                  { viewModel.toggleFavourite(channel) },
                  streamUrl = channel.streamUrl,
                  group = null,
                  swipe = !grid,
                  compact = !grid,
                  channelId = channel.id,
                )
              }
              null -> Unit
            }
          }

          if (empty) {
            item(span = { GridItemSpan(maxLineSpan) }) {
              Box(Modifier.fillMaxWidth().padding(48.dp), Alignment.Center) { Text("No channels found") }
            }
          }
        }
        androidx.compose.animation.AnimatedVisibility(
          visible = showTop,
          modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
          enter = fadeIn() + scaleIn(),
          exit = fadeOut() + scaleOut(),
        ) {
          FloatingActionButton(onClick = { scope.launch { gridState.animateScrollToItem(0) } }) {
            Icon(painterResource(R.drawable.ic_arrow_up), "Scroll to top")
          }
        }
      }
    }
  }
}

@Composable
private fun LongPressChip(
  selected: Boolean,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  label: @Composable () -> Unit,
  leadingIcon: (@Composable () -> Unit)?,
) {
  val source = remember { MutableInteractionSource() }
  var consumed by remember { mutableStateOf(false) }
  val latestLongClick by rememberUpdatedState(onLongClick)
  LaunchedEffect(source) {
    var timer: Job? = null
    source.interactions.collect { event ->
      when (event) {
        is PressInteraction.Press -> {
          consumed = false
          timer?.cancel()
          timer = launch {
            delay(500)
            consumed = true
            latestLongClick()
          }
        }
        is PressInteraction.Release, is PressInteraction.Cancel -> timer?.cancel()
        else -> Unit
      }
    }
  }
  FilterChip(
    selected = selected,
    onClick = { if (consumed) consumed = false else onClick() },
    label = label,
    leadingIcon = leadingIcon,
    interactionSource = source,
  )
}
