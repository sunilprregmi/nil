@file:OptIn(ExperimentalMaterial3Api::class)

package np.com.sunilpr.nil.ui.player

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import np.com.sunilpr.nil.R
import np.com.sunilpr.nil.player.TrackSection

@Composable
internal fun TrackPanel(sections: List<TrackSection>, onClose: () -> Unit, modifier: Modifier = Modifier) {
  var tab by rememberSaveable { mutableIntStateOf(0) }
  val index = tab.coerceIn(0, (sections.size - 1).coerceAtLeast(0))
  SidePanel("Tracks", onClose, modifier) {
    if (sections.isEmpty()) {
      Text("Reading tracks from the stream…", color = Color.White.copy(alpha = 0.7f), modifier = Modifier.padding(24.dp))
    } else {
      PrimaryTabRow(selectedTabIndex = index, containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.primary) {
        sections.forEachIndexed { i, section ->
          Tab(
            selected = i == index,
            onClick = { tab = i },
            text = { Text(section.title) },
            selectedContentColor = MaterialTheme.colorScheme.primary,
            unselectedContentColor = Color.White.copy(alpha = 0.7f),
          )
        }
      }
      val options = sections[index].options
      LazyColumn(
        Modifier.weight(1f),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        itemsIndexed(options, key = { i, _ -> "$index-$i" }) { _, option ->
          if (option.info) {
            Text(option.label, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
          } else {
            PanelRow(
              option.label,
              option.select,
              selected = option.selected,
              leading = {
                Box(Modifier.size(24.dp), Alignment.Center) {
                  if (option.selected) Icon(painterResource(R.drawable.ic_check), null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                }
              },
              trailing = if (option.playing) {
                { Text("Playing", color = if (option.selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge) }
              } else null,
            )
          }
        }
      }
    }
  }
}
