@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import np.com.sunilpr.nil.data.askedBattery
import np.com.sunilpr.nil.data.askedNotifications
import np.com.sunilpr.nil.data.setAskedBattery
import np.com.sunilpr.nil.data.setAskedNotifications

fun notificationsAllowed(context: Context) =
  ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

fun batteryUnrestricted(context: Context) =
  context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

fun requestBatteryUnrestricted(context: Context) {
  try {
    context.startActivity(
      Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
  } catch (_: Exception) {
    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
  }
}

@Composable
fun PermissionPrompts() {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var step by remember { mutableIntStateOf(0) }
  var showBattery by remember { mutableStateOf(false) }
  val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
    scope.launch { context.setAskedNotifications() }
    step = 1
  }
  LaunchedEffect(step) {
    when (step) {
      0 -> {
        if (!notificationsAllowed(context) && !context.askedNotifications().first()) {
          notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
          step = 1
        }
      }
      1 -> {
        if (!batteryUnrestricted(context) && !context.askedBattery().first()) showBattery = true
      }
    }
  }
  if (showBattery) {
    AlertDialog(
      onDismissRequest = { showBattery = false; scope.launch { context.setAskedBattery() } },
      title = { Text("Keep playlists up to date") },
      text = { Text("Allow Nil Player to run without battery limits, so automatic playlist updates are not delayed or skipped while the phone sleeps.") },
      confirmButton = {
        Button(
          onClick = {
            showBattery = false
            scope.launch { context.setAskedBattery() }
            requestBatteryUnrestricted(context)
          },
          shapes = ButtonDefaults.shapes(),
        ) { Text("Allow") }
      },
      dismissButton = {
        FilledTonalButton(
          onClick = { showBattery = false; scope.launch { context.setAskedBattery() } },
          shapes = ButtonDefaults.shapes(),
        ) { Text("Not now") }
      },
    )
  }
}
