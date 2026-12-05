package np.com.sunilpr.nil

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
}
