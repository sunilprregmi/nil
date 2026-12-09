package np.com.sunilpr.nil.data

import java.net.Authenticator
import java.net.InetSocketAddress
import java.net.PasswordAuthentication
import java.net.Proxy
import java.util.concurrent.ConcurrentHashMap
import okhttp3.Credentials
import okhttp3.OkHttpClient

enum class ProxyType(val label: String) { NONE("None"), HTTP("HTTP"), SOCKS("SOCKS5") }

data class ProxyConfig(val type: ProxyType, val host: String, val port: Int, val user: String?, val pass: String?)

fun Provider.proxyConfig(): ProxyConfig? {
  val host = proxyHost?.trim().orEmpty()
  if (proxyType == ProxyType.NONE || host.isEmpty() || proxyPort !in 1..65535) return null
  return ProxyConfig(proxyType, host, proxyPort, proxyUser?.takeIf { it.isNotEmpty() }, proxyPass?.takeIf { it.isNotEmpty() })
}

object Proxies {
  private val socksLogins = ConcurrentHashMap<Int, PasswordAuthentication>()

  private val authenticator = object : Authenticator() {
    override fun getPasswordAuthentication(): PasswordAuthentication? = socksLogins[requestingPort]
  }

  @Volatile private var installed = false

  private fun installAuthenticator() {
    if (installed) return
    synchronized(this) {
      if (installed) return
      Authenticator.setDefault(authenticator)
      installed = true
    }
  }

  fun apply(builder: OkHttpClient.Builder, config: ProxyConfig?): OkHttpClient.Builder {
    if (config == null) return builder
    val address = InetSocketAddress.createUnresolved(config.host, config.port)
    when (config.type) {
      ProxyType.NONE -> Unit
      ProxyType.HTTP -> {
        builder.proxy(Proxy(Proxy.Type.HTTP, address))
        val user = config.user
        if (user != null) {
          val credential = Credentials.basic(user, config.pass.orEmpty())
          builder.proxyAuthenticator { _, response ->
            if (response.request.header("Proxy-Authorization") != null) null
            else response.request.newBuilder().header("Proxy-Authorization", credential).build()
          }
        }
      }
      ProxyType.SOCKS -> {
        builder.proxy(Proxy(Proxy.Type.SOCKS, address))
        val user = config.user
        if (user != null) {
          installAuthenticator()
          socksLogins[config.port] = PasswordAuthentication(user, config.pass.orEmpty().toCharArray())
        }
      }
    }
    return builder
  }
}
