package np.com.sunilpr.nil.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import np.com.sunilpr.nil.NilApp
import np.com.sunilpr.nil.R

class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    val id = inputData.getLong(KEY_ID, 0L)
    val repository = (applicationContext as NilApp).repository
    val provider = repository.getProvider(id) ?: return Result.success()
    return try {
      val channels = PlaylistLoader.load(applicationContext, provider)
      repository.save(provider, channels)
      notify(provider, "Updated ${provider.name}: found ${channels.size} channels", "Playlist updated")
      Result.success()
    } catch (e: IOException) {
      if (runAttemptCount < 3) Result.retry() else {
        notify(provider, "Couldn't update the playlist")
        Result.success()
      }
    } catch (e: SecurityException) {
      notify(provider, "No permission to read the file. Open the provider and choose it again.")
      Result.success()
    } catch (e: ImportException) {
      notify(provider, "Couldn't update: " + e.message.orEmpty())
      Result.success()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      notify(provider, "Couldn't update the playlist")
      Result.success()
    }
  }

  private fun notify(provider: Provider, text: String, title: String = provider.name) {
    val context = applicationContext
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(
      NotificationChannel(CHANNEL, "Playlist updates", NotificationManager.IMPORTANCE_LOW),
    )
    val notification = NotificationCompat.Builder(context, CHANNEL)
      .setSmallIcon(R.drawable.ic_refresh)
      .setContentTitle(title)
      .setContentText(text)
      .setAutoCancel(true)
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .build()
    try { NotificationManagerCompat.from(context).notify(provider.id.toInt(), notification) } catch (_: SecurityException) {}
  }

  companion object {
    private const val KEY_ID = "provider"
    private const val CHANNEL = "playlist_updates"

    const val MIN_MINUTES = 15

    private fun name(id: Long) = "provider-update-$id"

    fun schedule(context: Context, id: Long, minutes: Int) {
      val work = WorkManager.getInstance(context)
      if (minutes <= 0) {
        work.cancelUniqueWork(name(id))
        return
      }
      val request = PeriodicWorkRequestBuilder<UpdateWorker>(maxOf(minutes, MIN_MINUTES).toLong(), TimeUnit.MINUTES)
        .setInputData(workDataOf(KEY_ID to id))
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
        .build()
      work.enqueueUniquePeriodicWork(name(id), ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun cancel(context: Context, id: Long) = WorkManager.getInstance(context).cancelUniqueWork(name(id))
  }
}
