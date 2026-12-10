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
import np.com.sunilpr.nil.data.RestoreNotifier

@Composable
fun rememberBackupFileImporter(onBusy: (Boolean) -> Unit = {}, onDone: (String) -> Unit = {}): () -> Unit {
  val context = LocalContext.current.applicationContext
  val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) Backup.scope.launch {
      onBusy(true)
      Backup.begin()
      RestoreNotifier.progress(context, 0, 0)
      var success = true
      val message = try {
        val result = Backup.restore(context, (context as NilApp).repository, uri)
        success = result.restored > 0 || result.failed == 0
        result.summary()
      } catch (e: CancellationException) {
        Backup.clear()
        throw e
      } catch (e: ImportException) {
        success = false
        e.message.orEmpty()
      } catch (_: Exception) {
        success = false
        "Couldn't read the backup"
      }
      onBusy(false)
      onDone(message)
      Backup.finish(message, success)
      RestoreNotifier.finish(context, message, success)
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
