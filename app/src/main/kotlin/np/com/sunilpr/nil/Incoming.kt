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

sealed interface IncomingLink {
  data class Add(
    val url: String = "",
    val name: String = "",
    val logo: String = "",
    val file: String = "",
    val fileName: String = "",
  ) : IncomingLink

  data class Play(
    val url: String,
    val name: String,
    val category: String,
    val drmType: String? = null,
    val drmLicense: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val drmHeaders: Map<String, String> = emptyMap(),
  ) : IncomingLink
  data class Import(val file: String) : IncomingLink
  data class Shortcut(val target: String) : IncomingLink
  data class Problem(val text: String) : IncomingLink
}

object Incoming {
  const val ACTION_ADD = "np.com.sunilpr.nil.action.ADD"
  const val ACTION_PLAY = "np.com.sunilpr.nil.action.PLAY"
  const val ACTION_SHORTCUT = "np.com.sunilpr.nil.action.SHORTCUT"

  val pending = MutableStateFlow<IncomingLink?>(null)

  private val drmTypes = setOf("widevine", "playready", "clearkey")
  private val drmAliases = mapOf(
    "org.w3.clearkey" to "clearkey",
    "com.widevine.alpha" to "widevine",
    "com.microsoft.playready" to "playready",
    "com.microsoft.playready.recommendation" to "playready",
    "playready30" to "playready",
  )
  private val headerKeys = listOf("userAgent" to "User-Agent", "referer" to "Referer", "origin" to "Origin", "cookie" to "Cookie")
  private val headerName = Regex("[A-Za-z0-9-]+")
  private fun isHeaderValue(text: String) = text.isNotEmpty() && text.all { it in ' '..'~' }

  private val streamSchemes = listOf("http://", "https://", "rtsp://", "rtmp://", "rtmps://", "udp://")
  private val link = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)

  fun isStream(url: String) = streamSchemes.any { url.startsWith(it, ignoreCase = true) && url.length > it.length }
  fun isWeb(url: String) = url.startsWith("http://", true) || url.startsWith("https://", true)

  suspend fun parse(context: Context, intent: Intent?): IncomingLink? {
    intent ?: return null
    val data = intent.data
    fun value(key: String): String =
      (data?.takeIf { it.isHierarchical }?.getQueryParameter(key) ?: intent.getStringExtra(key)).orEmpty().trim()

    when {
      intent.action == ACTION_SHORTCUT -> return IncomingLink.Shortcut(intent.getStringExtra("target").orEmpty())
      intent.action == ACTION_PLAY || (data?.scheme == "nil" && data.host.equals("play", true)) -> {
        val url = value("url")
        if (!isStream(url)) return IncomingLink.Problem("This link has no valid stream URL")
        val drm = value("drm").lowercase().let { drmAliases[it] ?: it }
        if (drm.isNotEmpty() && drm !in drmTypes) return IncomingLink.Problem("This link uses an unknown DRM type")
        val license = value("license")
        if (drm.isNotEmpty() && license.isEmpty()) return IncomingLink.Problem("This link has no DRM license")
        val headers = linkedMapOf<String, String>()
        for ((key, header) in headerKeys) value(key).takeIf(::isHeaderValue)?.let { headers[header] = it }
        val licenseHeaders = value("licenseHeaders").split('&').mapNotNull { pair ->
          val name = Uri.decode(pair.substringBefore('=')).trim()
          val text = Uri.decode(pair.substringAfter('=', "")).trim()
          if (name.matches(headerName) && isHeaderValue(text)) name to text else null
        }.toMap()
        return IncomingLink.Play(url, value("name"), value("category"), drm.ifEmpty { null }, license.takeIf { drm.isNotEmpty() }, headers, licenseHeaders)
      }
      data?.scheme == "nil" && data.host.equals("import", true) -> return runCatching { Share.stash(context, Share.unpack(value("d"))) }
        .getOrElse { IncomingLink.Problem("This share code is damaged") }
      intent.action == ACTION_ADD || data?.scheme == "nil" -> {
        var url = value("url")
        if (url.isEmpty() && data != null && data.scheme == "nil" && !data.host.equals("add", true)) {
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
        if (isWeb(data.toString())) return smart(data.toString(), "")
      }
      intent.action == Intent.ACTION_SEND -> {
        val stream: Uri? =
          if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
          else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_STREAM)
        if (stream != null) return importFile(context, stream)
        val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        val found = link.find(text)?.value?.trimEnd('.', ',', ')', ';')
        if (found != null) {
          return smart(found, intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty().trim())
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

  private suspend fun withScheme(rest: String): String = withContext(Dispatchers.IO) {
    for (scheme in listOf("http", "https")) {
      try {
        val request = okhttp3.Request.Builder().url("$scheme://$rest").header("Range", "bytes=0-0").build()
        probe.newCall(request).execute().use { return@withContext it.request.url.toString() }
      } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
      } catch (_: Exception) {
      }
    }
    "http://$rest"
  }

  // HLS/DASH/media plays directly; a channel list goes to Add provider (or opens it if already added).
  private suspend fun smart(url: String, name: String): IncomingLink = withContext(Dispatchers.IO) {
    val playlist = IncomingLink.Add(url = url, name = name)
    runCatching {
      probe.newCall(okhttp3.Request.Builder().url(url).build()).execute().use { response ->
        val type = response.header("Content-Type").orEmpty().lowercase()
        val media = (type.startsWith("video/") || type.startsWith("audio/")) && "mpegurl" !in type
        val head = if (media) "" else response.peekBody(256 * 1024).string()
        if (response.isSuccessful && (media || "#EXT-X-" in head || "<MPD" in head)) IncomingLink.Play(url, name, "") else playlist
      }
    }.getOrDefault(playlist)
  }

  private suspend fun importFile(context: Context, uri: Uri): IncomingLink = withContext(Dispatchers.IO) {
    try {
      val shown = displayName(context, uri)
      val directory = File(context.filesDir, "imports").apply { mkdirs() }
      val extension = shown.substringAfterLast('.', "").lowercase()
      if (extension.isNotEmpty() && extension !in setOf("m3u", "m3u8", "txt")) {
        return@withContext IncomingLink.Problem("Only M3U, M3U8 or TXT playlists can be opened")
      }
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
    } catch (e: kotlinx.coroutines.CancellationException) {
      throw e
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
