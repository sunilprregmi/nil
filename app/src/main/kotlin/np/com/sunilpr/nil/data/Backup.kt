package np.com.sunilpr.nil.data

import android.content.Context
import android.net.Uri
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class BackupResult(val restored: Int, val duplicates: Int, val failed: Int) {
  fun summary() = buildString {
    append("Added $restored")
    if (duplicates > 0) append(", skipped $duplicates already added")
    if (failed > 0) append(", $failed could not be loaded")
  }
}

sealed interface RestoreState {
  data object Idle : RestoreState
  data class Running(val done: Int, val total: Int) : RestoreState
  data class Finished(val message: String, val success: Boolean) : RestoreState
}

object Backup {
  private val restoreState = MutableStateFlow<RestoreState>(RestoreState.Idle)
  val state: StateFlow<RestoreState> get() = restoreState

  fun begin() { restoreState.value = RestoreState.Running(0, 0) }
  fun finish(message: String, success: Boolean) { restoreState.value = RestoreState.Finished(message, success) }
  fun clear() { restoreState.value = RestoreState.Idle }

  private const val PARALLEL_LOADS = 4
  private const val LOAD_TIMEOUT_MS = 45_000L

  val scope: CoroutineScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }

  fun sourceKey(source: String): String {
    val text = source.trim()
    val schemeEnd = text.indexOf("://")
    if (schemeEnd < 0) return text
    val hostStart = schemeEnd + 3
    val hostEnd = text.indexOfAny(charArrayOf('/', '?', '#'), hostStart).let { if (it < 0) text.length else it }
    val authority = text.substring(hostStart, hostEnd)
    val at = authority.lastIndexOf('@')
    return text.substring(0, hostStart).lowercase() +
      authority.substring(0, at + 1) + authority.substring(at + 1).lowercase() +
      text.substring(hostEnd)
  }

  suspend fun build(repository: ProviderRepository): Pair<JSONObject, Int> {
    val list = JSONArray()
    repository.allProviders().filter { it.sourceType == SourceType.URL }.forEach { p ->
      val favourites = JSONArray()
      repository.favourites(p.id).forEach { favourites.put(JSONObject().put("name", it.name).put("url", it.streamUrl)) }
      list.put(
        JSONObject()
          .put("name", p.name)
          .put("source", p.source)
          .put("logoType", p.logoType.name)
          .put("logoValue", p.logoValue ?: JSONObject.NULL)
          .put("updateMinutes", p.updateMinutes)
          .put("userAgentMode", p.userAgentMode.name)
          .put("userAgent", p.userAgent ?: JSONObject.NULL)
          .put("proxyType", p.proxyType.name)
          .put("proxyHost", p.proxyHost ?: JSONObject.NULL)
          .put("proxyPort", p.proxyPort)
          .put("proxyUser", p.proxyUser ?: JSONObject.NULL)
          .put("proxyPass", p.proxyPass ?: JSONObject.NULL)
          .put("isFavourite", p.isFavourite)
          .put("favourites", favourites),
      )
    }
    return JSONObject().put("version", 1).put("providers", list) to list.length()
  }

  suspend fun export(context: Context, repository: ProviderRepository, uri: Uri): Int = withContext(Dispatchers.IO) {
    val (json, count) = build(repository)
    val out = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException()
    out.use { it.write(json.toString(2).toByteArray()) }
    count
  }

  suspend fun restore(context: Context, repository: ProviderRepository, uri: Uri): BackupResult = withContext(Dispatchers.IO) {
    val text = context.contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() } ?: throw IOException()
    restoreText(context, repository, text)
  }

  // One restore at a time, so a repeated share sees what the previous one saved.
  private val restoreLock = Mutex()

  suspend fun restoreText(context: Context, repository: ProviderRepository, text: String): BackupResult =
    restoreLock.withLock { restoreLocked(context, repository, text) }

  private suspend fun restoreLocked(context: Context, repository: ProviderRepository, text: String): BackupResult = withContext(Dispatchers.IO) {
    val root = try { JSONObject(text) } catch (_: JSONException) { throw ImportException("This is not a Nil Player backup") }
    val list = root.optJSONArray("providers") ?: throw ImportException("This is not a Nil Player backup")

    val known = repository.allProviders().map { sourceKey(it.source) }.toMutableSet()
    var duplicates = 0
    var failed = 0
    val pending = ArrayList<Pair<JSONObject, Provider>>()
    for (i in 0 until list.length()) {
      val item = list.optJSONObject(i)
      val source = item?.optString("source").orEmpty()
      if (item == null || source.isBlank()) { failed++; continue }
      if (!known.add(sourceKey(source))) { duplicates++; continue }
      pending += item to Provider(
        name = item.optString("name").ifBlank { source },
        sourceType = SourceType.URL,
        source = source,
        logoType = LogoType.entries.firstOrNull { it.name == item.optString("logoType") } ?: LogoType.DEFAULT,
        logoValue = if (item.isNull("logoValue")) null else item.optString("logoValue"),
        isFavourite = item.optBoolean("isFavourite"),
        updateMinutes = item.optInt("updateMinutes"),
        userAgentMode = UserAgentMode.entries.firstOrNull { it.name == item.optString("userAgentMode") } ?: UserAgentMode.SOURCE,
        userAgent = if (item.isNull("userAgent")) null else item.optString("userAgent").ifBlank { null },
        proxyType = ProxyType.entries.firstOrNull { it.name == item.optString("proxyType") } ?: ProxyType.NONE,
        proxyHost = if (item.isNull("proxyHost")) null else item.optString("proxyHost").ifBlank { null },
        proxyPort = item.optInt("proxyPort"),
        proxyUser = if (item.isNull("proxyUser")) null else item.optString("proxyUser").ifBlank { null },
        proxyPass = if (item.isNull("proxyPass")) null else item.optString("proxyPass").ifBlank { null },
      )
    }

    val total = pending.size
    var finished = 0
    restoreState.value = RestoreState.Running(0, total)
    RestoreNotifier.progress(context, 0, total)
    val permits = Semaphore(PARALLEL_LOADS)
    val loaded = coroutineScope {
      pending.map { (_, provider) ->
        async {
          permits.withPermit {
            val result = try {
              withTimeout(LOAD_TIMEOUT_MS) { PlaylistLoader.load(context, provider) }
            } catch (_: TimeoutCancellationException) {
              null
            } catch (e: CancellationException) {
              throw e
            } catch (_: Exception) {
              null
            }
            val done = synchronized(permits) { ++finished }
            restoreState.value = RestoreState.Running(done, total)
            RestoreNotifier.progress(context, done, total)
            result
          }
        }
      }.awaitAll()
    }

    var restored = 0
    pending.forEachIndexed { index, (item, provider) ->
      val channels = loaded[index]
      if (channels == null) { failed++; return@forEachIndexed }
      try {
        val id = repository.save(provider, channels)
        val favourites = item.optJSONArray("favourites")
        if (favourites != null) {
          val refs = (0 until favourites.length()).mapNotNull { favourites.optJSONObject(it) }
            .map { FavouriteRef(it.optString("name"), it.optString("url")) }
          repository.restoreFavourites(id, refs)
        }
        UpdateWorker.schedule(context, id, provider.updateMinutes)
        restored++
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        failed++
      }
    }
    BackupResult(restored, duplicates, failed)
  }
}
