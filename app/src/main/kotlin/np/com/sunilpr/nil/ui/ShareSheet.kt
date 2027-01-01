package np.com.sunilpr.nil.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.nfc.NfcAdapter
import android.nfc.tech.IsoDep
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.delay
import np.com.sunilpr.nil.Direct
import np.com.sunilpr.nil.data.ParentalLock
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import np.com.sunilpr.nil.NilApp
import np.com.sunilpr.nil.Share
import np.com.sunilpr.nil.data.Backup
import org.json.JSONArray
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareSheet(via: String, onClose: () -> Unit) {
  val context = LocalContext.current.applicationContext
  val scope = rememberCoroutineScope()
  var providers by remember { mutableStateOf(listOf<JSONObject>()) }
  var picked by remember { mutableStateOf(setOf<Int>()) }
  var ip by remember { mutableStateOf("") }
  var receiving by remember { mutableStateOf(false) }
  var qr by remember { mutableStateOf<Bitmap?>(null) }

  fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
  fun selection() = JSONObject().put("version", 1).put("providers", JSONArray(picked.sorted().map { providers[it] }))

  LaunchedEffect(Unit) {
    val list = Backup.build((context as NilApp).repository).first.getJSONArray("providers")
    providers = List(list.length()) { list.getJSONObject(it) }
  }

  if (receiving) DisposableEffect(Unit) {
    val server = runCatching { ServerSocket(Share.PORT) }.getOrNull()
    if (server == null) toast("Couldn't start receiving")
    thread {
      while (server != null && !server.isClosed) runCatching { Share.receive(context, server.accept()) }
    }
    onDispose { server?.close() }
  }

  ModalBottomSheet(onDismissRequest = onClose) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), Arrangement.spacedBy(8.dp)) {
      Text("Share via $via", style = MaterialTheme.typography.headlineSmall)
      if (via == "Wi-Fi") Row(verticalAlignment = Alignment.CenterVertically) {
        Text(if (receiving) "Receiving at ${Share.localIp() ?: "no Wi-Fi"}" else "Receive over Wi-Fi", Modifier.weight(1f))
        Switch(receiving, { receiving = it })
      }
      TextButton(onClick = { picked = if (picked.size == providers.size) emptySet() else providers.indices.toSet() }) { Text("Select all / none") }
      providers.forEachIndexed { i, p ->
        Row(verticalAlignment = Alignment.CenterVertically) {
          Checkbox(i in picked, { picked = if (it) picked + i else picked - i })
          Text(p.getString("name"))
        }
      }
      if (via == "Wi-Fi") OutlinedTextField(ip, { ip = it.trim() }, Modifier.fillMaxWidth(), label = { Text("Receiver IP") }, singleLine = true)
      if (via == "Wi-Fi") Button(
        enabled = picked.isNotEmpty() && ip.isNotEmpty(),
        modifier = Modifier.fillMaxWidth(),
        onClick = {
          val data = selection()
          scope.launch {
            val sent = withContext(Dispatchers.IO) { runCatching { Share.send(ip, data) }.isSuccess }
            toast(if (sent) "Sent. Accept on the other device" else "Couldn't send")
          }
        },
      ) { Text("Send over Wi-Fi") }
      if (via == "QR") FilledTonalButton(
        enabled = picked.size in 1..5,
        modifier = Modifier.fillMaxWidth(),
        onClick = {
          // Favourites are left out to keep the code scannable.
          val data = selection()
          val list = data.getJSONArray("providers")
          val slim = JSONArray(List(list.length()) { JSONObject(list.getJSONObject(it).toString()).apply { remove("favourites") } })
          qr = runCatching {
            val bits = QRCodeWriter().encode(Share.pack(data.put("providers", slim)), BarcodeFormat.QR_CODE, 800, 800)
            Bitmap.createBitmap(IntArray(800 * 800) { if (bits[it % 800, it / 800]) -0x1000000 else -1 }, 800, 800, Bitmap.Config.ARGB_8888)
          }.onFailure { toast("Too much for one QR code. Select fewer") }.getOrNull()
        },
      ) { Text("Show QR (up to 5)") }
      if (via == "NFC") NfcButtons(enabled = picked.isNotEmpty(), data = ::selection, onReceive = { receiving = it })
      Spacer(Modifier.height(16.dp))
    }
  }

  qr?.let {
    AlertDialog(
      onDismissRequest = { qr = null },
      confirmButton = { TextButton(onClick = { qr = null }) { Text("Done") } },
      text = { Image(it.asImageBitmap(), "QR code", Modifier.fillMaxWidth().aspectRatio(1f)) },
    )
  }
}

@Composable
private fun NfcButtons(enabled: Boolean, data: () -> JSONObject, onReceive: (Boolean) -> Unit) {
  val activity = androidx.activity.compose.LocalActivity.current ?: return
  val adapter = remember { NfcAdapter.getDefaultAdapter(activity) } ?: return
  val scope = rememberCoroutineScope()
  var mode by remember { mutableStateOf(0) } // 0 idle, 1 send, 2 receive
  var status by remember { mutableStateOf("") }
  val permissions = if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
    else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
  val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
    status = if (it.values.all { granted -> granted }) "Tap the button again" else "Permission needed"
  }

  fun start(next: Int) {
    if (permissions.any { activity.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }) {
      ParentalLock.keepThroughNextStop()
      ask.launch(permissions)
    } else if (!adapter.isEnabled) status = "Turn on NFC and Wi-Fi"
    else mode = next
  }

  if (mode != 0) DisposableEffect(mode) {
    val direct = Direct(activity)
    if (mode == 2) {
      direct.host { ok ->
        status = if (ok) "Hold the sender's phone to the back of this one" else "Wi-Fi Direct failed. Is Wi-Fi on?"
        if (ok) onReceive(true)
      }
    } else {
      status = "Hold to the back of the receiving phone"
      val json = data()
      var busy = false
      adapter.enableReaderMode(activity, { tag ->
        val offer = IsoDep.get(tag)?.let { runCatching { Direct.read(it) }.getOrNull() }
        if (offer != null && !busy) {
          busy = true
          scope.launch {
            status = "Connecting…"
            direct.join(offer.first, offer.second) { ok -> if (!ok) { status = "Couldn't connect. Tap again"; busy = false } }
            val sent = withContext(Dispatchers.IO) {
              (1..20).any { delay(1000); runCatching { Share.send(Direct.OWNER_IP, json) }.isSuccess }
            }
            status = if (sent) "Sent. Accept on the other device" else "Couldn't send. Tap again"
            busy = false
          }
        }
      }, NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK, null)
    }
    onDispose {
      if (mode == 1) adapter.disableReaderMode(activity) else onReceive(false)
      direct.close()
    }
  }

  OutlinedButton(enabled = enabled && mode != 2, modifier = Modifier.fillMaxWidth(), onClick = { if (mode == 1) mode = 0 else start(1) }) {
    Text(if (mode == 1) "Stop NFC send" else "Send with NFC tap")
  }
  OutlinedButton(enabled = mode != 1, modifier = Modifier.fillMaxWidth(), onClick = { if (mode == 2) mode = 0 else start(2) }) {
    Text(if (mode == 2) "Stop NFC receive" else "Receive with NFC tap")
  }
  if (status.isNotEmpty()) Text(status)
}

@Composable
fun ImportDialog(file: String, onClose: () -> Unit) {
  val context = LocalContext.current.applicationContext
  AlertDialog(
    onDismissRequest = onClose,
    title = { Text("Add shared providers?") },
    text = { Text("Only accept from someone you trust.") },
    dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    confirmButton = {
      TextButton(onClick = {
        onClose()
        Backup.scope.launch {
          val message = runCatching { Backup.restore(context, (context as NilApp).repository, Uri.parse(file)).summary() }
            .getOrDefault("Couldn't import")
          Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
      }) { Text("Add") }
    },
  )
}
