package np.com.sunilpr.nil.ui

import androidx.compose.foundation.basicMarquee
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** A name on one line. It stays still when it fits and scrolls sideways when it does not. */
@Composable
fun ScrollingText(
  text: String,
  modifier: Modifier = Modifier,
  style: TextStyle = LocalTextStyle.current,
  color: Color = Color.Unspecified,
  fontWeight: FontWeight? = null,
  textAlign: TextAlign = TextAlign.Unspecified,
) {
  Text(
    text,
    modifier = modifier.basicMarquee(
      iterations = Int.MAX_VALUE,
      initialDelayMillis = 1500,
      repeatDelayMillis = 1500,
      velocity = 32.dp,
    ),
    style = style.copy(textAlign = textAlign),
    color = color,
    fontWeight = fontWeight,
    maxLines = 1,
    softWrap = false,
  )
}
