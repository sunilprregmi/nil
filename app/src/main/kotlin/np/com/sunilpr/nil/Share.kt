package np.com.sunilpr.nil

import android.content.Context
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import org.json.JSONObject

object Share {
  const val PORT = 8765
  private const val MAX = 1_000_000

  /** nil://import link holding the gzipped backup JSON, small enough for a QR code. */
  fun pack(json: JSONObject): String {
    val out = ByteArrayOutputStream()
    GZIPOutputStream(out).use { it.write(json.toString().toByteArray()) }
    return "nil://import?d=" + Base64.encodeToString(out.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
  }

  fun unpack(data: String): ByteArray =
    GZIPInputStream(ByteArrayInputStream(Base64.decode(data, Base64.URL_SAFE))).use { input ->
      val out = ByteArrayOutputStream()
      val buffer = ByteArray(8192)
      while (true) {
        val n = input.read(buffer)
        if (n < 0) break
        out.write(buffer, 0, n)
        require(out.size() <= MAX)
      }
      out.toByteArray()
    }

  fun stash(context: Context, bytes: ByteArray): IncomingLink {
    val file = File(context.cacheDir, "received-${System.currentTimeMillis()}.json").apply { writeBytes(bytes) }
    return IncomingLink.Import(Uri.fromFile(file).toString())
  }

  fun localIp(): String? = NetworkInterface.getNetworkInterfaces().toList()
    .filter { it.isUp && !it.isLoopback }
    .flatMap { it.inetAddresses.toList() }
    .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }?.hostAddress

  fun send(ip: String, json: JSONObject) {
    val body = json.toString().toByteArray()
    Socket().use { socket ->
      socket.connect(InetSocketAddress(ip, PORT), 5000)
      socket.soTimeout = 5000
      socket.getOutputStream().apply {
        write("POST /import HTTP/1.1\r\nHost: $ip\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray())
        write(body)
        flush()
      }
      check(socket.getInputStream().bufferedReader().readLine()?.contains("200") == true)
    }
  }

  fun receive(context: Context, socket: Socket) = socket.use {
    it.soTimeout = 5000
    val input = it.getInputStream().buffered()
    fun line(): String {
      val text = StringBuilder()
      while (true) {
        val c = input.read()
        if (c < 0 || c == '\n'.code || text.length > 4096) break
        if (c != '\r'.code) text.append(c.toChar())
      }
      return text.toString()
    }
    if (!line().startsWith("POST /import ")) return@use
    var length = 0
    while (true) {
      val header = line()
      if (header.isEmpty()) break
      if (header.startsWith("Content-Length:", true)) length = header.substringAfter(':').trim().toInt()
    }
    require(length in 1..MAX)
    val body = ByteArray(length)
    java.io.DataInputStream(input).readFully(body)
    Incoming.pending.value = stash(context, body)
    it.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
  }
}
