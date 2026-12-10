package np.com.sunilpr.nil.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import np.com.sunilpr.nil.R

object RestoreNotifier {
  private const val CHANNEL = "backup_restore"
  private const val ID = 7101

  private fun allowed(context: Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

  private fun builder(context: Context): NotificationCompat.Builder {
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(NotificationChannel(CHANNEL, "Backup restore", NotificationManager.IMPORTANCE_LOW))
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val pending = launch?.let {
      PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
    return NotificationCompat.Builder(context, CHANNEL)
      .setSmallIcon(R.drawable.ic_refresh)
      .setContentIntent(pending)
      .setPriority(NotificationCompat.PRIORITY_LOW)
  }

  private fun post(context: Context, notification: android.app.Notification) {
    try { NotificationManagerCompat.from(context).notify(ID, notification) } catch (_: SecurityException) {}
  }

  fun progress(context: Context, done: Int, total: Int) {
    if (!allowed(context)) return
    val notification = builder(context)
      .setContentTitle("Restoring providers")
      .setContentText(if (total > 0) "$done of $total" else "Reading backup")
      .setProgress(total, done, total == 0)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setSilent(true)
      .build()
    post(context, notification)
  }

  fun finish(context: Context, message: String, success: Boolean) {
    if (!allowed(context)) return
    val notification = builder(context)
      .setContentTitle(if (success) "Restore complete" else "Restore failed")
      .setContentText(message)
      .setStyle(NotificationCompat.BigTextStyle().bigText(message))
      .setAutoCancel(true)
      .setOngoing(false)
      .build()
    post(context, notification)
  }
}
