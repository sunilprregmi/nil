package np.com.sunilpr.nil.data

import android.util.Base64
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.random.Random

/**
 * Splits a backup into text pieces that each fit in one QR code (most backups need just one), and puts them back together.
 * A piece looks like `NIL1:<session>:<number>/<total>:<data>`; the data is gzip + base64url.
 */
object QrCodec {
  private const val PREFIX = "NIL1"
  private const val CHUNK = 2400
  private const val MAX_BYTES = 8 * 1024 * 1024

  fun encode(json: String): List<String> {
    val packed = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(json.toByteArray()) } }.toByteArray()
    val text = Base64.encodeToString(packed, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    val session = Random.nextInt(0x10000, 0xFFFFF).toString(16)
    val parts = text.chunked(CHUNK)
    return parts.mapIndexed { i, part -> "$PREFIX:$session:${i + 1}/${parts.size}:$part" }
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
      if (fields.size != 4 || fields[0] != PREFIX) return Scan.NotOurs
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
        val out = ByteArrayOutputStream()
        GZIPInputStream(ByteArrayInputStream(packed)).use { input ->
          val buffer = ByteArray(8192)
          while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            out.write(buffer, 0, read)
            if (out.size() > MAX_BYTES) return Scan.Broken
          }
        }
        Scan.Done(out.toString(Charsets.UTF_8.name()))
      } catch (_: Exception) {
        parts.clear()
        Scan.Broken
      }
    }
  }
}
