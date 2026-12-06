package np.com.sunilpr.nil

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

/** What another app (or a link) asked Nil Player to do. */
sealed interface IncomingLink {
  /** Open the add-provider form, filled in. [file] is a playlist copied into the app's own storage. */
  data class Add(
    val url: String = "",
    val name: String = "",
    val logo: String = "",
    val file: String = "",
    val fileName: String = "",
  ) : IncomingLink

  data class Play(val url: String, val name: String, val category: String) : IncomingLink
  data class Problem(val text: String) : IncomingLink
}

/**
 * Entry points:
 *  - `nil://add?url=<playlist>&name=<name>&logo=<image url>`
 *  - `nil://play?url=<stream>&name=<name>&category=<category>`
 *  - an intent with action [ACTION_ADD] or [ACTION_PLAY] and the same values as string extras
 *  - an .m3u/.m3u8 file opened with, or shared to, the app (Telegram and file managers); a shared link adds a playlist
 */
object Incoming {
  const val ACTION_ADD = "np.com.sunilpr.nil.action.ADD"
  const val ACTION_PLAY = "np.com.sunilpr.nil.action.PLAY"

  val pending = MutableStateFlow<IncomingLink?>(null)

  private val streamSchemes = listOf("http://", "https://", "rtsp://", "rtmp://", "rtmps://")
  private val link = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)

  fun isStream(url: String) = streamSchemes.any { url.startsWith(it, ignoreCase = true) && url.length > it.length }
  fun isWeb(url: String) = url.startsWith("http://", true) || url.startsWith("https://", true)

  suspend fun parse(context: Context, intent: Intent?): IncomingLink? {
    intent ?: return null
    val data = intent.data
    fun value(key: String): String =
      (data?.takeIf { it.isHierarchical }?.getQueryParameter(key) ?: intent.getStringExtra(key)).orEmpty().trim()

    when {
      intent.action == ACTION_PLAY || (data?.scheme == "nil" && data.host.equals("play", true)) -> {
        val url = value("url")
        if (!isStream(url)) return IncomingLink.Problem("This link has no valid stream URL")
        return IncomingLink.Play(url, value("name"), value("category"))
      }
      intent.action == ACTION_ADD || data?.scheme == "nil" -> {
        var url = value("url")
        if (url.isEmpty() && data != null && data.scheme == "nil" && !data.host.equals("add", true)) {
          // VLC style: nil://host/path plays it over http or https, whichever answers, nil://rtsp://… keeps its scheme,
          // and nil://https://… is a playlist link to add.
          val rest = data.toString().removePrefix("nil://").trim().split(',', ' ', '\n', '\t').first()
          when {
            rest.isEmpty() -> Unit
            isWeb(rest) -> url = rest
            isStream(rest) -> return IncomingLink.Play(rest, "", "")
            else -> return IncomingLink.Play(withScheme(rest), "", "")
          }
        }
        if (!isWeb(url)) return IncomingLink.Problem("This link has no valid playlist URL")
        return IncomingLink.Add(url = url, name = value("name"), logo = value("logo").takeIf { isWeb(it) }.orEmpty())
      }
      intent.action == Intent.ACTION_VIEW && data != null -> {
        if (data.scheme == "content" || data.scheme == "file") return importFile(context, data)
        if (isWeb(data.toString())) return IncomingLink.Add(url = data.toString())
      }
      intent.action == Intent.ACTION_SEND -> {
        val stream: Uri? =
          if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
          else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_STREAM)
        if (stream != null) return importFile(context, stream)
        val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        val found = link.find(text)?.value?.trimEnd('.', ',', ')', ';')
        if (found != null) {
          return IncomingLink.Add(url = found, name = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty().trim())
        }
        return IncomingLink.Problem("Nothing to import was found in what was shared")
      }
    }
    return null
  }

  private val probe = okhttp3.OkHttpClient.Builder()
    .connectTimeout(4, java.util.concurrent.TimeUnit.SECONDS)
    .readTimeout(4, java.util.concurrent.TimeUnit.SECONDS)
    .build()

  /** A link without a scheme: tries http, then https, and uses the address that answered (after redirects). */
  private suspend fun withScheme(rest: String): String = withContext(Dispatchers.IO) {
    for (scheme in listOf("http", "https")) {
      try {
        val request = okhttp3.Request.Builder().url("$scheme://$rest").header("Range", "bytes=0-0").build()
        probe.newCall(request).execute().use { return@withContext it.request.url.toString() }
      } catch (_: Exception) {
      }
    }
    "http://$rest"
  }

  /** Copies the file into the app's storage (a shared link stops working soon) after checking it looks like a playlist. */
  private suspend fun importFile(context: Context, uri: Uri): IncomingLink = withContext(Dispatchers.IO) {
    try {
      val shown = displayName(context, uri)
      val directory = File(context.filesDir, "imports").apply { mkdirs() }
      var clean = shown.replace(Regex("[^A-Za-z0-9._-]"), "_").ifEmpty { "playlist" }
      if (!clean.endsWith(".m3u", true) && !clean.endsWith(".m3u8", true)) clean += ".m3u"
      val target = File(directory, "${System.currentTimeMillis()}-$clean")
      val input = context.contentResolver.openInputStream(uri) ?: return@withContext IncomingLink.Problem("Couldn't open the file")
      input.use { source -> target.outputStream().use { source.copyTo(it) } }
      val head = target.inputStream().use {
        val buffer = ByteArray(64 * 1024)
        String(buffer, 0, it.read(buffer).coerceAtLeast(0), Charsets.UTF_8)
      }
      if (!head.contains("#EXTM3U", true) && !head.contains("#EXTINF", true)) {
        target.delete()
        return@withContext IncomingLink.Problem("This file isn't an M3U playlist")
      }
      val title = shown.removeSuffix(".m3u8").removeSuffix(".M3U8").removeSuffix(".m3u").removeSuffix(".M3U").ifBlank { "Playlist" }
      IncomingLink.Add(name = title, file = Uri.fromFile(target).toString(), fileName = clean)
    } catch (_: Exception) {
      IncomingLink.Problem("Couldn't read the file")
    }
  }

  private fun displayName(context: Context, uri: Uri): String =
    runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
      }
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment.orEmpty().substringAfterLast('/')
}
