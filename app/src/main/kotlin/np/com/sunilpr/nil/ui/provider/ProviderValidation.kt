package np.com.sunilpr.nil.ui.provider

import java.net.URI
import np.com.sunilpr.nil.data.SourceType

data class ProviderErrors(val name: String?, val source: String?, val proxy: String? = null) {
  val isValid get() = name == null && source == null && proxy == null
}

fun validateProvider(
  name: String,
  type: SourceType,
  url: String,
  fileUri: String,
  fileName: String,
  proxyType: np.com.sunilpr.nil.data.ProxyType = np.com.sunilpr.nil.data.ProxyType.NONE,
  proxyHost: String = "",
  proxyPort: String = "",
) =
  ProviderErrors(
    proxy = when {
      proxyType == np.com.sunilpr.nil.data.ProxyType.NONE -> null
      proxyHost.isBlank() || proxyHost.any { it.isWhitespace() } -> "Enter the proxy address"
      proxyPort.toIntOrNull()?.let { it in 1..65535 } != true -> "Enter a port from 1 to 65535"
      else -> null
    },
    name = if (name.isBlank()) "Enter a name" else null,
    source = when (type) {
      SourceType.URL -> if (isWebUrl(url.trim())) null else "Enter a valid http or https URL"
      SourceType.FILE -> when {
        fileUri.isEmpty() -> "Choose a file"
        !fileName.endsWith(".m3u", true) && !fileName.endsWith(".m3u8", true) -> "Choose a .m3u or .m3u8 file"
        else -> null
      }
    },
  )

private fun isWebUrl(url: String): Boolean {
  val uri = runCatching { URI(url) }.getOrNull() ?: return false
  return uri.scheme?.lowercase() in listOf("http", "https") && !uri.rawAuthority.isNullOrEmpty()
}
