package np.com.sunilpr.nil

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pManager
import android.nfc.cardemulation.HostApduService
import android.nfc.tech.IsoDep
import android.os.Bundle
import android.os.Looper

private val AID = byteArrayOf(0xF0.toByte(), 0x4E, 0x49, 0x4C, 0x00, 0x01)
private val SELECT = byteArrayOf(0x00, 0xA4.toByte(), 0x04, 0x00, AID.size.toByte()) + AID
private val OK = byteArrayOf(0x90.toByte(), 0x00)

/** Receiver side: hands the Wi-Fi Direct name and passphrase to whoever taps. */
class HandshakeService : HostApduService() {
  override fun processCommandApdu(apdu: ByteArray, extras: Bundle?): ByteArray {
    val offer = Direct.offer
    return if (offer != null && apdu.size >= SELECT.size && apdu.copyOf(SELECT.size).contentEquals(SELECT)) offer.toByteArray() + OK
    else byteArrayOf(0x6A, 0x82.toByte())
  }
  override fun onDeactivated(reason: Int) = Unit
}

@SuppressLint("MissingPermission")
class Direct(context: Context) {
  companion object {
    @Volatile var offer: String? = null
    const val OWNER_IP = "192.168.49.1"

    fun read(tag: IsoDep): Pair<String, String>? = tag.use {
      it.connect()
      val reply = it.transceive(SELECT)
      if (reply.size < 3 || !reply.takeLast(2).toByteArray().contentEquals(OK)) return null
      val parts = String(reply, 0, reply.size - 2).split('\n')
      if (parts.size == 2) parts[0] to parts[1] else null
    }
  }

  private val manager = context.getSystemService(WifiP2pManager::class.java)
  private val channel = manager.initialize(context, Looper.getMainLooper(), null)

  private fun config(name: String, pass: String) = WifiP2pConfig.Builder().setNetworkName(name).setPassphrase(pass).build()

  private fun result(done: (Boolean) -> Unit) = object : WifiP2pManager.ActionListener {
    override fun onSuccess() = done(true)
    override fun onFailure(reason: Int) = done(false)
  }

  fun host(done: (Boolean) -> Unit) {
    val random = java.security.SecureRandom()
    fun token(n: Int) = String(CharArray(n) { "abcdefghjkmnpqrstuvwxyz23456789"[random.nextInt(31)] })
    val name = "DIRECT-nl-${token(6)}"
    val pass = token(16)
    manager.createGroup(channel, config(name, pass), result { ok ->
      if (ok) offer = "$name\n$pass"
      done(ok)
    })
  }

  fun join(name: String, pass: String, done: (Boolean) -> Unit) = manager.connect(channel, config(name, pass), result(done))

  fun close() {
    offer = null
    manager.cancelConnect(channel, null)
    manager.removeGroup(channel, null)
    channel.close()
  }
}
