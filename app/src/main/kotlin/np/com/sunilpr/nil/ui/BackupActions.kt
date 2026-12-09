package np.com.sunilpr.nil.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import np.com.sunilpr.nil.NilApp
import np.com.sunilpr.nil.data.Backup
import np.com.sunilpr.nil.data.ImportException

@Composable
fun rememberBackupFileImporter(onBusy: (Boolean) -> Unit = {}, onDone: (String) -> Unit = {}): () -> Unit {
  val context = LocalContext.current.applicationContext
  val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) Backup.scope.launch {
      onBusy(true)
      Toast.makeText(context, "Restoring. This can take a while.", Toast.LENGTH_SHORT).show()
      val message = try {
        val result = Backup.restore(context, (context as NilApp).repository, uri)
        result.summary()
      } catch (e: CancellationException) {
        throw e
      } catch (e: ImportException) { e.message.orEmpty() } catch (_: Exception) { "Couldn't read the backup" }
      onBusy(false)
      onDone(message)
      Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }
  }
  return { np.com.sunilpr.nil.data.ParentalLock.keepThroughNextStop(); launcher.launch(arrayOf("*/*")) }
}

@Composable
fun rememberBackupFileExporter(): () -> Unit {
  val context = LocalContext.current.applicationContext
  val scope = rememberCoroutineScope()
  val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
    if (uri != null) scope.launch {
      val message = try {
        val count = Backup.export(context, (context as NilApp).repository, uri)
        "Saved $count providers"
      } catch (_: Exception) { "Couldn't save the backup" }
      Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }
  }
  return { np.com.sunilpr.nil.data.ParentalLock.keepThroughNextStop(); launcher.launch("nil-player-backup.json") }
}
