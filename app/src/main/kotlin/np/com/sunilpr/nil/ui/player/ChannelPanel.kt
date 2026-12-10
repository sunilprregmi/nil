@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui.player

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.map
import np.com.sunilpr.nil.NilApp
import np.com.sunilpr.nil.R
import np.com.sunilpr.nil.data.AdultFilter
import np.com.sunilpr.nil.data.ParentalLock
import np.com.sunilpr.nil.data.listOptions
import np.com.sunilpr.nil.data.playbackOptions
import np.com.sunilpr.nil.data.restrictedGroups
import np.com.sunilpr.nil.ui.CircleImage

private suspend fun LazyListState.centerOn(index: Int) {
  scrollToItem(index)
  val info = layoutInfo
  val item = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return
  val centre = (info.viewportStartOffset + info.viewportEndOffset) / 2
  scrollBy((item.offset + item.size / 2 - centre).toFloat())
}

private const val RECENT_GROUP = "\u0000recent"

@Composable
internal fun ChannelPanel(
  providerId: Long,
  currentId: Long,
  currentGroup: String,
  onSelect: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val repository = remember { (context.applicationContext as NilApp).repository }
  val groups by remember(providerId) { repository.observeGroups(providerId) }.collectAsStateWithLifecycle(emptyList())

  val restricted by remember { context.applicationContext.restrictedGroups() }.collectAsStateWithLifecycle(emptySet())
  var group by rememberSaveable { mutableStateOf<String?>(currentGroup) }
  LaunchedEffect(restricted) { group?.let { if (ParentalLock.key(providerId, it) in restricted) group = null } }
  val keepRecent by remember { context.applicationContext.playbackOptions().map { it.keepRecent } }.collectAsStateWithLifecycle(false)
  val hasRecents by remember(providerId) { repository.observeHasRecents(providerId) }.collectAsStateWithLifecycle(false)
  val showRecent = keepRecent && hasRecents
  LaunchedEffect(showRecent) { if (!showRecent && group == RECENT_GROUP) group = null }
  val channels by remember(providerId, group) {
    if (group == RECENT_GROUP) repository.observeRecentChannels(providerId) else repository.observeProviderChannels(providerId, group)
  }.collectAsStateWithLifecycle(emptyList())
  val hideNoUrl by remember { context.applicationContext.listOptions().map { it.hideNoUrl } }.collectAsStateWithLifecycle(true)
  val showAdult by remember { context.applicationContext.listOptions().map { it.showAdult } }.collectAsStateWithLifecycle(false)
  val visibleChannels = remember(channels, restricted, hideNoUrl, showAdult) {
    channels.filter { (!hideNoUrl || it.streamUrl.isNotBlank()) && (showAdult || !AdultFilter.isAdult(it.group, it.name)) && ParentalLock.key(providerId, it.group) !in restricted }
  }
  val listState = rememberLazyListState()
  val groupState = rememberLazyListState()
  val names = listOf<String?>(null) + listOfNotNull(RECENT_GROUP.takeIf { showRecent }) + groups.filterNot { it.equals("All", ignoreCase = true) || ParentalLock.key(providerId, it) in restricted || (!showAdult && AdultFilter.isAdultText(it)) }
  LaunchedEffect(group, visibleChannels.isNotEmpty()) {
    val index = visibleChannels.indexOfFirst { it.id == currentId }
    if (index >= 0) listState.centerOn(index)
  }
  LaunchedEffect(names.size) {
    val index = names.indexOf(group)
    if (index >= 0) groupState.centerOn(index)
  }

  SidePanel(modifier, maxWidth = 600.dp, minWidth = 360.dp, fraction = 0.55f) {
    Row(Modifier.weight(1f)) {
      LazyColumn(
        state = groupState,
        modifier = Modifier.weight(0.38f).fillMaxHeight(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        items(names, key = { it ?: "" }) { name ->
          PanelRow(
            when (name) { null -> "All"; RECENT_GROUP -> "Recently Played"; else -> name },
            { group = name },
            selected = group == name,
            compact = true,
          )
        }
      }
      VerticalDivider(color = Color.White.copy(alpha = 0.12f))
      LazyColumn(
        state = listState,
        modifier = Modifier.weight(0.62f).fillMaxHeight(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        items(visibleChannels, key = { it.id }) { channel ->
          PanelRow(
            channel.name,
            { onSelect(channel.id) },
            selected = channel.id == currentId,
            compact = true,
            leading = { CircleImage(channel.logoUrl, R.drawable.logo_tv, Modifier.size(36.dp)) },
          )
        }
      }
    }
  }
}
