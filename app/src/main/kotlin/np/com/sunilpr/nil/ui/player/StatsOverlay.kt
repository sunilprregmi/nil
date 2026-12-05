package np.com.sunilpr.nil.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

@Composable
internal fun StatsOverlay(stats: List<Pair<String, String>>, modifier: Modifier = Modifier) {
  Column(
    modifier
      .widthIn(max = 320.dp)
      .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
      .padding(horizontal = 12.dp, vertical = 8.dp),
  ) {
    if (stats.isEmpty()) Text("Collecting…", color = Color.White, style = MaterialTheme.typography.labelSmall)
    stats.forEach { (key, value) ->
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(key, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, modifier = Modifier.width(96.dp))
        Text(value, color = Color.White, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
      }
    }
  }
}
