package np.com.sunilpr.nil.ui.provider

import java.net.URI
import np.com.sunilpr.nil.data.SourceType

data class ProviderErrors(val name: String?, val source: String?) {
  val isValid get() = name == null && source == null
}

fun validateProvider(name: String, type: SourceType, url: String, fileUri: String, fileName: String) =
  ProviderErrors(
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
