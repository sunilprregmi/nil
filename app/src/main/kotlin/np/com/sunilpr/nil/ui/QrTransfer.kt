@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.util.concurrent.Executors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import np.com.sunilpr.nil.NilApp
import np.com.sunilpr.nil.data.Backup
import np.com.sunilpr.nil.data.ImportException
import np.com.sunilpr.nil.data.QrCodec

private fun qrBitmap(text: String): Bitmap {
  val hints = mapOf(
    EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L,
    EncodeHintType.MARGIN to 3,
    EncodeHintType.CHARACTER_SET to "UTF-8",
  )
  val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, hints)
  val pixels = IntArray(matrix.width * matrix.height) { i ->
    if (matrix.get(i % matrix.width, i / matrix.width)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
  }
  return Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
}

@Composable
fun QrExportDialog(onDismiss: () -> Unit) {
  val context = LocalContext.current.applicationContext
  var codes by remember { mutableStateOf<List<Bitmap>?>(null) }
  var failed by remember { mutableStateOf(false) }
  var page by rememberSaveable { mutableIntStateOf(0) }
  var playing by rememberSaveable { mutableStateOf(true) }
  var withFavourites by rememberSaveable { mutableStateOf(true) }

  LaunchedEffect(withFavourites) {
    codes = null
    failed = false
    page = 0
    try {
      codes = withContext(Dispatchers.Default) {
        val (json, count) = Backup.build((context as NilApp).repository, withFavourites)
        if (count == 0) emptyList() else QrCodec.encode(json).map(::qrBitmap)
      }
    } catch (e: kotlinx.coroutines.CancellationException) {
      throw e
    } catch (_: Exception) { failed = true }
  }
  val total = codes?.size ?: 0
  LaunchedEffect(playing, total) {
    while (playing && total > 1) {
      delay(2000)
      page = (page + 1) % total
    }
  }

  Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
      Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
      ) {
        Text("Export via QR", style = MaterialTheme.typography.headlineSmallEmphasized)
        val list = codes
        when {
          failed -> Text("Couldn't create the QR code")
          list == null -> LoadingIndicator()
          list.isEmpty() -> Text("There are no URL providers to export.", textAlign = TextAlign.Center)
          else -> {
            val shown = page.coerceIn(0, list.size - 1)
            Image(
              list[shown].asImageBitmap(),
              "QR code ${shown + 1} of ${list.size}",
              filterQuality = FilterQuality.None,
              modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp).aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(Color.White),
            )
            if (list.size > 1) {
              Text("Code ${shown + 1} of ${list.size}", style = MaterialTheme.typography.titleMedium)
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { playing = false; page = (shown - 1 + list.size) % list.size }) { Text("Previous") }
                FilledTonalButton(onClick = { playing = !playing }) { Text(if (playing) "Pause" else "Play") }
                OutlinedButton(onClick = { playing = false; page = (shown + 1) % list.size }) { Text("Next") }
              }
              Text(
                "On the other phone, open Import via QR and point it at this screen. The codes change by themselves; keep scanning until it finishes.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            } else {
              Text(
                "On the other phone, open Import via QR and point it at this code.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              Text("Include favourites", style = MaterialTheme.typography.bodyLarge)
              Switch(checked = withFavourites, onCheckedChange = { withFavourites = it })
            }
            Text(
              "Includes playlist links, logos, update times and user agents. Playlist files from this phone are not included. Turn favourites off for fewer codes.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        }
        FilledTonalButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text("Close") }
      }
    }
  }
}

@Composable
fun QrImportDialog(onDone: (String) -> Unit = {}, onDismiss: () -> Unit) {
  val context = LocalContext.current.applicationContext
  val activityContext = LocalContext.current
  var granted by remember {
    mutableStateOf(ContextCompat.checkSelfPermission(activityContext, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
  }
  var asked by rememberSaveable { mutableStateOf(false) }
  val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it; asked = true }
  LaunchedEffect(Unit) { if (!granted) permission.launch(Manifest.permission.CAMERA) }

  val assembler = remember { QrCodec.Assembler() }
  var status by remember { mutableStateOf("Point the camera at the QR code on the other phone.") }
  var busy by remember { mutableStateOf(false) }
  var finished by remember { mutableStateOf(false) }

  val onText: (String) -> Unit = { text ->
    if (!busy && !finished) when (val scan = assembler.add(text)) {
      QrCodec.Scan.NotOurs -> Unit
      QrCodec.Scan.Broken -> status = "That code was damaged. Scan again from the start."
      is QrCodec.Scan.Progress -> status = "Scanned ${scan.have} of ${scan.total}. Keep scanning."
      is QrCodec.Scan.Done -> {
        busy = true
        status = "Restoring. This can take a while."
        Backup.scope.launch {
          status = try {
            val result = Backup.restoreText(context, (context as NilApp).repository, scan.json)
            result.summary()
          } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
          } catch (e: ImportException) { e.message.orEmpty() } catch (_: Exception) { "Couldn't read the backup" }
          busy = false
          finished = true
          onDone(status)
        }
      }
    }
  }

  Dialog(onDismissRequest = { if (!busy) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
      Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Text("Import via QR", style = MaterialTheme.typography.headlineSmallEmphasized)
        Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
          when {
            !granted -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Text(
                if (asked) "Camera access is needed to scan the code." else "Allow camera access to scan the code.",
                textAlign = TextAlign.Center,
              )
              FilledTonalButton(onClick = { permission.launch(Manifest.permission.CAMERA) }, shapes = ButtonDefaults.shapes()) {
                Text("Allow camera")
              }
            }
            finished -> Text(status, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            else -> {
              QrScanner(onText, Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)))
              if (busy) LoadingIndicator()
            }
          }
        }
        if (granted && !finished) {
          Text(status, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        }
        FilledTonalButton(onClick = onDismiss, enabled = !busy, shapes = ButtonDefaults.shapes()) {
          Text(if (finished) "Done" else "Cancel")
        }
      }
    }
  }
}

@Composable
private fun QrScanner(onText: (String) -> Unit, modifier: Modifier) {
  val lifecycleOwner = LocalLifecycleOwner.current
  val latest by rememberUpdatedState(onText)
  val executor = remember { Executors.newSingleThreadExecutor() }
  var provider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
  DisposableEffect(Unit) {
    onDispose {
      provider?.unbindAll()
      executor.shutdown()
    }
  }
  AndroidView(
    modifier = modifier,
    factory = { ctx ->
      val view = PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
      val main = Handler(Looper.getMainLooper())
      val future = ProcessCameraProvider.getInstance(ctx)
      future.addListener({
        val cameraProvider = future.get()
        provider = cameraProvider
        val preview = Preview.Builder().build().also { it.surfaceProvider = view.surfaceProvider }
        val analysis = ImageAnalysis.Builder()
          .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
          .build()
        analysis.setAnalyzer(executor, QrAnalyzer { text -> main.post { latest(text) } })
        try {
          cameraProvider.unbindAll()
          cameraProvider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
        } catch (_: Exception) {}
      }, ContextCompat.getMainExecutor(ctx))
      view
    },
  )
}

private class QrAnalyzer(private val onText: (String) -> Unit) : ImageAnalysis.Analyzer {
  private val reader = MultiFormatReader().apply {
    setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE), DecodeHintType.TRY_HARDER to true))
  }
  private var lastText = ""
  private var lastTime = 0L

  override fun analyze(image: ImageProxy) {
    try {
      val plane = image.planes[0]
      val buffer = plane.buffer
      val data = ByteArray(buffer.remaining()).also { buffer.get(it) }
      val rowStride = plane.rowStride
      val source = PlanarYUVLuminanceSource(data, rowStride, image.height, 0, 0, image.width, image.height, false)
      val text = reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
      val now = System.currentTimeMillis()
      if (text != lastText || now - lastTime > 1500) {
        lastText = text
        lastTime = now
        onText(text)
      }
    } catch (_: Exception) {
    } finally {
      reader.reset()
      image.close()
    }
  }
}
