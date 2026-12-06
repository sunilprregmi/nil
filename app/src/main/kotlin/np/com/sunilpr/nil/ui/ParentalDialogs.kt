@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import np.com.sunilpr.nil.data.LockState
import np.com.sunilpr.nil.data.ParentalLock
import np.com.sunilpr.nil.data.removePin
import np.com.sunilpr.nil.data.setGroupHidden
import np.com.sunilpr.nil.data.setGroupLocked
import np.com.sunilpr.nil.data.setPin

private const val MIN_PIN = 4
private const val MAX_PIN = 8

@Composable
fun PinDialog(
  title: String,
  message: String? = null,
  confirmLabel: String = "OK",
  onDismiss: () -> Unit,
  onSubmit: suspend (String) -> String?,
  onSuccess: () -> Unit,
) {
  var pin by rememberSaveable { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()
  fun submit() {
    if (pin.length < MIN_PIN) return
    scope.launch {
      val problem = onSubmit(pin)
      if (problem == null) {
        onSuccess()
        onDismiss()
      } else {
        error = problem
        pin = ""
      }
    }
  }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        OutlinedTextField(
          value = pin,
          onValueChange = { pin = it.filter(Char::isDigit).take(MAX_PIN); error = null },
          label = { Text("PIN") },
          singleLine = true,
          isError = error != null,
          supportingText = error?.let { { Text(it) } },
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = { TextButton(onClick = ::submit, enabled = pin.length >= MIN_PIN) { Text(confirmLabel) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
fun NewPinDialog(onDismiss: () -> Unit, onDone: () -> Unit) {
  var pin by rememberSaveable { mutableStateOf("") }
  var again by rememberSaveable { mutableStateOf("") }
  val context = LocalContext.current.applicationContext
  val scope = rememberCoroutineScope()
  val mismatch = again.isNotEmpty() && again != pin
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Set a PIN") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Use $MIN_PIN to $MAX_PIN digits. You need it to open locked groups. If you forget it, clear the app's storage to reset it.", style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(
          value = pin,
          onValueChange = { pin = it.filter(Char::isDigit).take(MAX_PIN) },
          label = { Text("New PIN") },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = again,
          onValueChange = { again = it.filter(Char::isDigit).take(MAX_PIN) },
          label = { Text("Repeat PIN") },
          singleLine = true,
          isError = mismatch,
          supportingText = if (mismatch) {
            { Text("The PINs do not match") }
          } else null,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          scope.launch {
            context.setPin(pin)
            ParentalLock.unlock()
            onDone()
            onDismiss()
          }
        },
        enabled = pin.length >= MIN_PIN && pin == again,
      ) { Text("Save") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
fun ConfirmRemovePinDialog(onDismiss: () -> Unit) {
  val context = LocalContext.current.applicationContext
  val scope = rememberCoroutineScope()
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Remove PIN?") },
    text = { Text("All groups will open without a PIN and nothing stays hidden.") },
    confirmButton = {
      TextButton(onClick = { scope.launch { context.removePin(); onDismiss() } }) { Text("Remove") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
fun GroupLockDialog(providerId: Long, groups: List<String>, state: LockState, onDismiss: () -> Unit) {
  val context = LocalContext.current.applicationContext
  val scope = rememberCoroutineScope()
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Parental lock") },
    text = {
      Column {
        Text(
          "Locked groups need your PIN to open. Hidden groups are not shown at all until you unlock. Both stay out of All, Favourites, Recently Played and search while locked.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().padding(end = 4.dp), horizontalArrangement = Arrangement.End) {
          Text("Lock", Modifier.width(64.dp), style = MaterialTheme.typography.labelMedium)
          Text("Hide", Modifier.width(64.dp), style = MaterialTheme.typography.labelMedium)
        }
        LazyColumn(Modifier.heightIn(max = 320.dp)) {
          items(groups, key = { it }) { group ->
            val entry = ParentalLock.key(providerId, group)
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
              Text(group, Modifier.weight(1f), maxLines = 1, style = MaterialTheme.typography.bodyLarge)
              Switch(
                checked = entry in state.locked,
                onCheckedChange = { scope.launch { context.setGroupLocked(providerId, group, it) } },
                modifier = Modifier.width(64.dp),
              )
              Switch(
                checked = entry in state.hidden,
                onCheckedChange = { scope.launch { context.setGroupHidden(providerId, group, it) } },
                modifier = Modifier.width(64.dp),
              )
            }
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    dismissButton = { TextButton(onClick = { ParentalLock.lockNow(); onDismiss() }) { Text("Lock now") } },
  )
}
