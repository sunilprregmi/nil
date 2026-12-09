package np.com.sunilpr.nil.data

import android.util.Base64
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.InflaterInputStream
import kotlin.random.Random
import org.json.JSONArray
import org.json.JSONObject

object QrCodec {
  private const val LEGACY = "NIL1"
  private const val PREFIX = "NIL2"
  private const val CHUNK = 2400
  private const val MAX_BYTES = 8 * 1024 * 1024
  private val FIELDS = listOf(
    "name", "source", "logoType", "logoValue", "updateMinutes", "userAgentMode", "userAgent",
    "proxyType", "proxyHost", "proxyPort", "proxyUser", "proxyPass", "isFavourite",
  )

  fun encode(root: JSONObject): List<String> {
    val packed = ByteArrayOutputStream().also { out ->
      val deflater = Deflater(Deflater.BEST_COMPRESSION)
      DeflaterOutputStream(out, deflater).use { it.write(compact(root).toString().toByteArray()) }
      deflater.end()
    }.toByteArray()
    val text = Base64.encodeToString(packed, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    val session = Random.nextInt(0x10000, 0xFFFFF).toString(16)
    val parts = text.chunked(CHUNK)
    return parts.mapIndexed { i, part -> "$PREFIX:$session:${i + 1}/${parts.size}:$part" }
  }

  private fun compact(root: JSONObject): JSONArray {
    val rows = JSONArray()
    val list = root.optJSONArray("providers") ?: return rows
    for (i in 0 until list.length()) {
      val item = list.optJSONObject(i) ?: continue
      val row = JSONArray()
      FIELDS.forEach { row.put(item.opt(it) ?: JSONObject.NULL) }
      val favourites = JSONArray()
      val source = item.optJSONArray("favourites")
      if (source != null) {
        for (j in 0 until source.length()) {
          val fav = source.optJSONObject(j) ?: continue
          favourites.put(JSONArray().put(fav.optString("name")).put(fav.optString("url")))
        }
      }
      row.put(favourites)
      rows.put(row)
    }
    return rows
  }

  private fun expand(rows: JSONArray): String {
    val list = JSONArray()
    for (i in 0 until rows.length()) {
      val row = rows.optJSONArray(i) ?: continue
      val item = JSONObject()
      FIELDS.forEachIndexed { index, key -> item.put(key, if (row.isNull(index)) JSONObject.NULL else row.get(index)) }
      val favourites = JSONArray()
      val packed = row.optJSONArray(FIELDS.size)
      if (packed != null) {
        for (j in 0 until packed.length()) {
          val pair = packed.optJSONArray(j) ?: continue
          favourites.put(JSONObject().put("name", pair.optString(0)).put("url", pair.optString(1)))
        }
      }
      item.put("favourites", favourites)
      list.put(item)
    }
    return JSONObject().put("version", 1).put("providers", list).toString()
  }

  sealed interface Scan {
    data object NotOurs : Scan
    data class Progress(val have: Int, val total: Int) : Scan
    data class Done(val json: String) : Scan
    data object Broken : Scan
  }

  class Assembler {
    private var session = ""
    private var total = 0
    private val parts = HashMap<Int, String>()

    fun add(text: String): Scan {
      val fields = text.split(':', limit = 4)
      if (fields.size != 4 || (fields[0] != PREFIX && fields[0] != LEGACY)) return Scan.NotOurs
      val range = fields[2].split('/')
      val number = range.getOrNull(0)?.toIntOrNull()
      val count = range.getOrNull(1)?.toIntOrNull()
      if (number == null || count == null || count !in 1..500 || number !in 1..count) return Scan.NotOurs
      if (fields[1] != session || count != total) {
        session = fields[1]
        total = count
        parts.clear()
      }
      parts[number] = fields[3]
      if (parts.size < total) return Scan.Progress(parts.size, total)
      return try {
        val packed = Base64.decode((1..total).joinToString("") { parts.getValue(it) }, Base64.URL_SAFE or Base64.NO_WRAP)
        val raw = ByteArrayInputStream(packed)
        val stream = if (fields[0] == LEGACY) GZIPInputStream(raw) else InflaterInputStream(raw)
        val out = ByteArrayOutputStream()
        stream.use { input ->
          val buffer = ByteArray(8192)
          while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            out.write(buffer, 0, read)
            if (out.size() > MAX_BYTES) return Scan.Broken
          }
        }
        val text = out.toString(Charsets.UTF_8.name())
        Scan.Done(if (fields[0] == LEGACY) text else expand(JSONArray(text)))
      } catch (_: Exception) {
        parts.clear()
        Scan.Broken
      }
    }
  }
}
