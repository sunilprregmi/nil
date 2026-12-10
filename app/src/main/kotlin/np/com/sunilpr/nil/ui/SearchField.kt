package np.com.sunilpr.nil.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import np.com.sunilpr.nil.R

@Composable
fun SearchField(
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String,
  modifier: Modifier = Modifier,
  onSearch: () -> Unit = {},
) {
  val container = MaterialTheme.colorScheme.surfaceContainerHigh
  TextField(
    value = value,
    onValueChange = onValueChange,
    modifier = modifier.fillMaxWidth(),
    placeholder = { Text(placeholder) },
    singleLine = true,
    shape = CircleShape,
    leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
    trailingIcon = if (value.isEmpty()) null else {
      { IconButton(onClick = { onValueChange("") }) { Icon(painterResource(R.drawable.ic_close), "Clear search") } }
    },
    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
    colors = TextFieldDefaults.colors(
      focusedContainerColor = container,
      unfocusedContainerColor = container,
      disabledContainerColor = container,
      errorContainerColor = container,
      focusedIndicatorColor = Color.Transparent,
      unfocusedIndicatorColor = Color.Transparent,
      disabledIndicatorColor = Color.Transparent,
      errorIndicatorColor = Color.Transparent,
    ),
  )
}
