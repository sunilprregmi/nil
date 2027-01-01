package np.com.sunilpr.nil.data

import android.content.Context
import android.net.Uri
import java.io.IOException
import java.io.Reader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import np.com.sunilpr.nil.m3u.M3uParser
import okhttp3.OkHttpClient
import okhttp3.Request

class ImportException(message: String) : Exception(message)

object PlaylistLoader {
  private const val DEFAULT_AGENT = "Mozilla/5.0 (Linux; Android) NilPlayer"

  private val client = OkHttpClient.Builder()
    .connectTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
    .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
    .build()

  suspend fun load(context: Context, provider: Provider): List<Channel> = withContext(Dispatchers.IO) {
    fun parse(reader: Reader) = reader.buffered().useLines { M3uParser.parse(it) }
    val parsed = if (provider.sourceType == SourceType.FILE) {
      val stream = context.contentResolver.openInputStream(Uri.parse(provider.source)) ?: throw IOException()
      stream.use { parse(it.reader()) }
    } else {
      val agent = provider.userAgent?.trim()?.takeIf { provider.userAgentMode == UserAgentMode.CUSTOM && it.isNotEmpty() } ?: DEFAULT_AGENT
      val request = Request.Builder().url(provider.source).header("User-Agent", agent).build()
      val http = provider.proxyConfig()?.let { Proxies.apply(client.newBuilder(), it).build() } ?: client
      http.newCall(request).execute().use { response ->
        if (!response.isSuccessful) throw ImportException("Server returned error ${response.code}")
        parse(response.body.charStream())
      }
    }
    if (parsed.isEmpty()) throw ImportException("No channels found in this playlist")
    val custom = provider.userAgent?.trim()?.takeIf { provider.userAgentMode == UserAgentMode.CUSTOM && it.isNotEmpty() }
    parsed.map {
      val headers = when {
        custom != null -> it.headers.filterKeys { k -> !k.equals("user-agent", ignoreCase = true) } + ("User-Agent" to custom)
        provider.userAgentMode == UserAgentMode.DEFAULT -> it.headers.filterKeys { k -> !k.equals("user-agent", ignoreCase = true) }
        else -> it.headers
      }
      Channel(
        providerId = provider.id,
        name = it.name,
        logoUrl = it.logoUrl,
        group = it.group,
        streamUrl = it.streamUrl,
        headers = headers,
        drmType = it.drmType,
        drmLicense = it.drmLicense,
        drmHeaders = it.drmHeaders,
        altUrls = it.altUrls.joinToString("\n"),
      )
    }
  }

  fun errorMessage(error: Exception, type: SourceType): String = when (error) {
    is ImportException -> error.message.orEmpty()
    is SecurityException -> "No permission to read the file. Choose it again."
    is IOException ->
      if (type == SourceType.URL) "Couldn't download the playlist. Check the URL and your connection."
      else "Couldn't read the file. Choose it again."
    else -> "Couldn't import this playlist"
  }
}
