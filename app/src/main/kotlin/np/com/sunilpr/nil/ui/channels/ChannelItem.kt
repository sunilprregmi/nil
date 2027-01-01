@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui.channels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import np.com.sunilpr.nil.R
import np.com.sunilpr.nil.data.Provider
import np.com.sunilpr.nil.ui.CircleImage
import np.com.sunilpr.nil.ui.LocalListOptions
import np.com.sunilpr.nil.ui.ScrollingText
import np.com.sunilpr.nil.ui.provider.ProviderLogo
import np.com.sunilpr.nil.ui.provider.providerColours
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import np.com.sunilpr.nil.NilApp
import np.com.sunilpr.nil.data.Channel

private val RowShape = RoundedCornerShape(20.dp)

@Composable
internal fun ChannelItem(
  name: String,
  logoUrl: String?,
  favourite: Boolean,
  grid: Boolean,
  onClick: () -> Unit,
  onFavourite: () -> Unit,
  provider: Provider? = null,
  streamUrl: String? = null,
  group: String? = null,
  swipe: Boolean = false,
  compact: Boolean = false,
  channelId: Long = 0,
) {
  val missing = streamUrl != null && streamUrl.isBlank()
  val showUrl = missing || (LocalListOptions.current.showUrl && !streamUrl.isNullOrBlank())
  var menu by remember(name, logoUrl) { mutableStateOf(false) }
  val action = if (favourite) "Remove from favourites" else "Add to favourites"
  val context = LocalContext.current
  val extended = LocalListOptions.current.extendedMenu && channelId != 0L
  val full by produceState<Channel?>(null, menu, extended, channelId) {
    if (menu && extended) value = (context.applicationContext as NilApp).repository.getChannel(channelId)
  }
  val copies = remember(full) { full?.let(::copyActions).orEmpty() }
  val detail = listOfNotNull(group?.takeIf { it.isNotBlank() }, provider?.name).joinToString(" · ")
  Box {
    if (grid) {
      Column(
        Modifier
          .fillMaxWidth()
          .clip(MaterialTheme.shapes.large)
          .alpha(if (missing) 0.6f else 1f)
          .combinedClickable(onClick = onClick, onLongClickLabel = action, onLongClick = { menu = true })
          .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ChannelLogo(name, logoUrl, favourite, provider, 28.dp, Modifier.fillMaxWidth().aspectRatio(1f))
        ScrollingText(name, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        if (detail.isNotEmpty()) Detail(detail, TextAlign.Center)
        if (showUrl) UrlLine(streamUrl.orEmpty(), TextAlign.Center)
      }
    } else {
      val card: @Composable () -> Unit = {
        Surface(
          shape = RowShape,
          color = MaterialTheme.colorScheme.surfaceContainer,
          modifier = Modifier.fillMaxWidth().alpha(if (missing) 0.6f else 1f),
        ) {
          Row(
            Modifier
              .combinedClickable(onClick = onClick, onLongClickLabel = action, onLongClick = { menu = true })
              .padding(start = if (compact) 8.dp else 12.dp, top = 8.dp, end = if (compact) 10.dp else 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
          ) {
            ChannelLogo(name, logoUrl, false, provider, 22.dp, Modifier.size(if (compact) 40.dp else 48.dp))
            Column(Modifier.weight(1f)) {
              ScrollingText(name, style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall)
              if (detail.isNotEmpty()) Detail(detail, TextAlign.Start)
              if (showUrl) UrlLine(streamUrl.orEmpty(), TextAlign.Start)
            }
            if (compact) {
              if (favourite) Icon(painterResource(R.drawable.ic_star), "Favourite", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            } else {
              IconButton(onClick = onFavourite) {
                Icon(
                  painterResource(if (favourite) R.drawable.ic_star else R.drawable.ic_star_outline),
                  action,
                  tint = if (favourite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
      if (swipe) SwipeToFavourite(favourite, onFavourite, card) else card()
    }
    DropdownMenuPopup(expanded = menu, onDismissRequest = { menu = false }) {
      val groups = if (copies.isEmpty()) 1 else 2
      DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, groups)) {
        DropdownMenuItem(
          text = { Text(action) },
          onClick = { menu = false; onFavourite() },
          shape = MenuDefaults.itemShape(0, 1).shape,
          leadingIcon = {
            Icon(painterResource(if (favourite) R.drawable.ic_star_outline else R.drawable.ic_star), null)
          },
        )
      }
      if (copies.isNotEmpty()) {
        DropdownMenuGroup(shapes = MenuDefaults.groupShape(1, 2)) {
          copies.forEachIndexed { i, (label, value) ->
            DropdownMenuItem(
              text = { Text(label) },
              onClick = { menu = false; copyText(context, label, value) },
              shape = MenuDefaults.itemShape(i, copies.size).shape,
              leadingIcon = { Icon(painterResource(R.drawable.ic_copy), null) },
            )
          }
        }
      }
    }
  }
}

private fun copyActions(channel: Channel): List<Pair<String, String>> {
  fun header(name: String) = channel.headers.entries
    .firstOrNull { it.key.equals(name, ignoreCase = true) }?.value?.takeIf { it.isNotBlank() }
  return listOfNotNull(
    channel.name.takeIf { it.isNotBlank() }?.let { "Copy name" to it },
    channel.drmLicense?.takeIf { it.isNotBlank() && channel.drmType.equals("clearkey", ignoreCase = true) }?.let { "Copy ClearKey" to it },
    header("user-agent")?.let { "Copy user agent" to it },
    header("origin")?.let { "Copy origin" to it },
    header("referer")?.let { "Copy referer" to it },
    header("cookie")?.let { "Copy cookie" to it },
    channel.streamUrl.takeIf { it.isNotBlank() }?.let { "Copy URL" to it },
  )
}

private fun copyText(context: android.content.Context, label: String, value: String) {
  val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
  clipboard.setPrimaryClip(ClipData.newPlainText(label.removePrefix("Copy ").replaceFirstChar { it.uppercase() }, value))
  if (android.os.Build.VERSION.SDK_INT < 33) Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
}

@Composable
private fun SwipeToFavourite(favourite: Boolean, onToggle: () -> Unit, content: @Composable () -> Unit) {
  val latest by rememberUpdatedState(onToggle)
  val state = rememberSwipeToDismissBoxState()
  LaunchedEffect(state.currentValue) {
    if (state.currentValue != SwipeToDismissBoxValue.Settled) {
      latest()
      state.snapTo(SwipeToDismissBoxValue.Settled)
    }
  }
  SwipeToDismissBox(
    state = state,
    backgroundContent = {
      if (state.dismissDirection != SwipeToDismissBoxValue.Settled) {
        Box(
          Modifier
            .fillMaxSize()
            .clip(RowShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 24.dp),
          contentAlignment = if (state.dismissDirection == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd,
        ) {
          Icon(
            painterResource(if (favourite) R.drawable.ic_star_outline else R.drawable.ic_star),
            null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
      }
    },
    content = { content() },
  )
}

@Composable
internal fun ChannelLogo(
  name: String,
  logoUrl: String?,
  favourite: Boolean,
  provider: Provider?,
  badgeSize: Dp,
  modifier: Modifier,
  shape: Shape = CircleShape,
) {
  val seed = remember(name) { name.hashCode().toLong() }
  val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
  val colours = remember(seed, dark) { providerColours(seed, dark) }
  val initials = remember(name) { channelInitials(name) }
  Box(modifier) {
    CircleImage(
      logoUrl,
      R.drawable.logo_tv,
      Modifier.fillMaxSize(),
      ambient = !logoUrl.isNullOrBlank(),
      tile = colours.first,
      tint = colours.second,
      shape = shape,
      initials = initials,
    )
    if (favourite) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.align(if (provider != null) Alignment.TopEnd else Alignment.BottomEnd).padding(4.dp),
      ) {
        Icon(painterResource(R.drawable.ic_star), "Favourite", Modifier.padding(3.dp).size(14.dp))
      }
    }

    if (provider != null) {
      Box(
        Modifier
          .align(Alignment.BottomEnd)
          .size(badgeSize)
          .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
          .padding(2.dp),
      ) {
        ProviderLogo(provider.logoType, provider.logoValue, size = badgeSize, ambient = false, seed = provider.id, name = provider.name)
      }
    }
  }
}

@Composable
private fun Detail(text: String, align: TextAlign) {
  ScrollingText(
    text,
    style = MaterialTheme.typography.labelSmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = align,
    modifier = Modifier.fillMaxWidth(),
  )
}

@Composable
private fun UrlLine(url: String, align: TextAlign) {
  ScrollingText(
    url.ifBlank { "No stream URL" },
    style = MaterialTheme.typography.labelSmall,
    color = if (url.isBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = align,
    modifier = Modifier.fillMaxWidth(),
  )
}

internal fun channelInitials(name: String): String {
  val words = name.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
  val text = when {
    words.isEmpty() -> "TV"
    words.size == 1 -> words[0].take(2)
    else -> "${words[0].first()}${words[1].first()}"
  }
  return text.uppercase()
}
