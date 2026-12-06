@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui.channels

import np.com.sunilpr.nil.ui.ScrollingText
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.border
import np.com.sunilpr.nil.R
import np.com.sunilpr.nil.data.Provider
import np.com.sunilpr.nil.ui.provider.ProviderLogo
import np.com.sunilpr.nil.ui.CircleImage
import np.com.sunilpr.nil.ui.LocalListOptions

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
) {
  val missing = streamUrl != null && streamUrl.isBlank()
  val showUrl = missing || (LocalListOptions.current.showUrl && !streamUrl.isNullOrBlank())
  var menu by remember(name, logoUrl) { mutableStateOf(false) }
  val action = if (favourite) "Remove from favourites" else "Add to favourites"
  val press = Modifier
    .fillMaxWidth()
    .clip(MaterialTheme.shapes.large)
    .alpha(if (missing) 0.6f else 1f)
    .combinedClickable(onClick = onClick, onLongClickLabel = action, onLongClick = { menu = true })
    .padding(4.dp)
  Box {
    if (grid) {
      Column(press, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ChannelLogo(logoUrl, favourite, provider, 28.dp, Modifier.fillMaxWidth().aspectRatio(1f))
        ScrollingText(name, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        if (showUrl) UrlLine(streamUrl.orEmpty(), TextAlign.Center)
      }
    } else {
      Row(press, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ChannelLogo(logoUrl, favourite, provider, 22.dp, Modifier.size(56.dp))
        Column(Modifier.weight(1f)) {
          ScrollingText(name, style = MaterialTheme.typography.labelLarge)
          if (showUrl) UrlLine(streamUrl.orEmpty(), TextAlign.Start)
        }
      }
    }
    DropdownMenuPopup(expanded = menu, onDismissRequest = { menu = false }) {
      DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
        DropdownMenuItem(
          text = { Text(action) },
          onClick = { menu = false; onFavourite() },
          shape = MenuDefaults.itemShape(0, 1).shape,
          leadingIcon = {
            Icon(painterResource(if (favourite) R.drawable.ic_star_outline else R.drawable.ic_star), null)
          },
        )
      }
    }
  }
}

@Composable
private fun ChannelLogo(logoUrl: String?, favourite: Boolean, provider: Provider?, badgeSize: androidx.compose.ui.unit.Dp, modifier: Modifier) {
  Box(modifier) {
    CircleImage(logoUrl, R.drawable.logo_tv, Modifier.fillMaxSize())
    if (favourite) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.align(if (provider != null) Alignment.TopEnd else Alignment.BottomEnd),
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
        ProviderLogo(provider.logoType, provider.logoValue, size = badgeSize, ambient = false)
      }
    }
  }
}

@Composable
private fun UrlLine(url: String, align: TextAlign) {
  Text(
    url.ifBlank { "No stream URL" },
    style = MaterialTheme.typography.labelSmall,
    color = if (url.isBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    textAlign = align,
    modifier = Modifier.fillMaxWidth(),
  )
}
