@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import np.com.sunilpr.nil.NilApp
import np.com.sunilpr.nil.R
import np.com.sunilpr.nil.data.playbackOptions
import np.com.sunilpr.nil.ui.CircleImage
import kotlinx.coroutines.flow.map

/** Not a real playlist group: stands for the Recently Played list. Cannot clash with a group name. */
private const val RECENT_GROUP = "\u0000recent"

@Composable
internal fun ChannelPanel(
  providerId: Long,
  currentId: Long,
  currentGroup: String,
  onSelect: (Long) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val repository = remember { (context.applicationContext as NilApp).repository }
  val groups by remember(providerId) { repository.observeGroups(providerId) }.collectAsStateWithLifecycle(emptyList())

  var group by rememberSaveable { mutableStateOf<String?>(currentGroup) }
  val keepRecent by remember { context.applicationContext.playbackOptions().map { it.keepRecent } }.collectAsStateWithLifecycle(false)
  val hasRecents by remember(providerId) { repository.observeHasRecents(providerId) }.collectAsStateWithLifecycle(false)
  val showRecent = keepRecent && hasRecents
  LaunchedEffect(showRecent) { if (!showRecent && group == RECENT_GROUP) group = null }
  val channels by remember(providerId, group) {
    if (group == RECENT_GROUP) repository.observeRecentChannels(providerId) else repository.observeProviderChannels(providerId, group)
  }.collectAsStateWithLifecycle(emptyList())
  val listState = rememberLazyListState()
  LaunchedEffect(group, channels.isNotEmpty()) {
    val index = channels.indexOfFirst { it.id == currentId }
    if (index >= 0) listState.scrollToItem(index)
  }

  SidePanel("Channels", onClose, modifier, maxWidth = 600.dp, minWidth = 360.dp, fraction = 0.55f) {
    Row(Modifier.weight(1f)) {
      LazyColumn(
        Modifier.weight(0.38f).fillMaxHeight(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        val names = listOf<String?>(null) + listOfNotNull(RECENT_GROUP.takeIf { showRecent }) + groups.filterNot { it.equals("All", ignoreCase = true) }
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
        items(channels, key = { it.id }) { channel ->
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
