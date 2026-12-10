package np.com.sunilpr.nil.player

import android.content.Context

object ResumeStore {
  private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("resume", Context.MODE_PRIVATE)

  fun get(context: Context, url: String): Long = prefs(context).getLong(url, 0L)

  fun put(context: Context, url: String, position: Long, duration: Long) {
    val edit = prefs(context).edit()
    if (duration > 0 && position > duration - 15_000L) edit.remove(url) else edit.putLong(url, position)
    edit.apply()
  }

  fun clearAll(context: Context) {
    prefs(context).edit().clear().apply()
  }

  fun remove(context: Context, url: String) {
    prefs(context).edit().remove(url).apply()
  }
}
