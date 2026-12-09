package np.com.sunilpr.nil

import np.com.sunilpr.nil.data.ProxyType
import np.com.sunilpr.nil.data.SourceType
import np.com.sunilpr.nil.ui.provider.validateProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderValidationTest {
  private fun url(value: String) = validateProvider("A", SourceType.URL, value, "", "").isValid
  private fun file(name: String) = validateProvider("A", SourceType.FILE, "", "content://x", name).isValid

  @Test fun checksUrls() {
    assertTrue(url(" https://e.com/list.m3u "))
    assertTrue(url("http://192.168.1.2:8080/get?type=m3u"))
    assertFalse(url(""))
    assertFalse(url("e.com/list.m3u"))
    assertFalse(url("https://"))
  }

  @Test fun checksFilesAndName() {
    assertTrue(file("tv.M3U8"))
    assertFalse(file("tv.txt"))
    assertFalse(validateProvider(" ", SourceType.URL, "https://e.com", "", "").isValid)
  }

  @Test fun checksProxy() {
    fun proxy(type: ProxyType, host: String, port: String) =
      validateProvider("A", SourceType.URL, "https://e.com", "", "", type, host, port).isValid
    assertTrue(proxy(ProxyType.NONE, "", ""))
    assertTrue(proxy(ProxyType.HTTP, "10.0.0.2", "8080"))
    assertTrue(proxy(ProxyType.SOCKS, "proxy.example.com", "1080"))
    assertFalse(proxy(ProxyType.HTTP, "", "8080"))
    assertFalse(proxy(ProxyType.HTTP, "10.0.0.2", ""))
    assertFalse(proxy(ProxyType.HTTP, "10.0.0.2", "70000"))
    assertFalse(proxy(ProxyType.SOCKS, "bad host", "1080"))
  }
}
