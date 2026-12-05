package np.com.sunilpr.nil

import np.com.sunilpr.nil.m3u.M3uParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uParserTest {
  private fun parse(vararg lines: String) = M3uParser.parse(lines.joinToString("\r\n"))

  @Test fun readsNameLogoAndGroup() {
    val c = parse("﻿#EXTM3U",
      """#EXTINF:-1 tvg-logo="https://e.com/a.png" group-title="News, World",One, Two""",
      "https://e.com/a.m3u8").single()
    assertEquals("One, Two", c.name)
    assertEquals("https://e.com/a.png", c.logoUrl)
    assertEquals("News, World", c.group)
  }

  @Test fun missingGroupIsUngrouped() {
    val c = parse("#EXTINF:-1,A", "https://e.com/a").single()
    assertEquals("Ungrouped", c.group)
    assertNull(c.logoUrl)
  }

  @Test fun readsAllHeaderStyles() {
    val list = parse(
      "#EXTINF:-1,A", "#EXTVLCOPT:http-user-agent=UA/1", "#EXTVLCOPT:http-referrer=https://r.com/",
      "https://e.com/a",
      "#KODIPROP:inputstream.adaptive.stream_headers=User-Agent=My%2F1.0&Referer=https%3A%2F%2Fr.com%2F",
      "#EXTINF:-1,B", "https://e.com/b",
      "#EXTINF:-1,C", "https://e.com/c|user-agent=a+b&Cookie=x=1")
    assertEquals(mapOf("User-Agent" to "UA/1", "Referer" to "https://r.com/"), list[0].headers)
    assertEquals(mapOf("User-Agent" to "My/1.0", "Referer" to "https://r.com/"), list[1].headers)
    assertEquals("https://e.com/c", list[2].streamUrl)
    assertEquals(mapOf("User-Agent" to "a+b", "Cookie" to "x=1"), list[2].headers)
  }

  @Test fun readsDrmAndResetsForNextChannel() {
    val list = parse(
      "#EXTINF:-1,A",
      "#KODIPROP:inputstream.adaptive.license_type=com.widevine.alpha",
      "#KODIPROP:inputstream.adaptive.license_key=https://l.com/wv|Origin=https%3A%2F%2Fo.com",
      "https://e.com/a.mpd",
      "#EXTINF:-1,B", "https://e.com/b")
    assertEquals("widevine", list[0].drmType)
    assertEquals("https://l.com/wv", list[0].drmLicense)
    assertEquals(mapOf("Origin" to "https://o.com"), list[0].drmHeaders)
    assertNull(list[1].drmType)
    assertNull(list[1].drmLicense)
    assertTrue(list[1].drmHeaders.isEmpty())
  }

  @Test fun skipsBrokenEntries() {
    val list = parse(
      "#EXTINF:-1,No url",
      "#EXTINF:-1,Bad url", "not a url",
      "https://e.com/no-info",
      "#EXTINF:-1,Good", "rtsp://e.com/live",
      "#EXTINF:-1,Cut off")
    assertEquals(listOf("Good"), list.map { it.name })
  }

  @Test fun junkGivesEmptyList() {
    assertTrue(parse("<html>", "</html>").isEmpty())
    assertTrue(M3uParser.parse("").isEmpty())
  }

  @Test fun readsExtGrpLine() {
    val c = parse("#EXTINF:-1,A", "#EXTGRP:Sports", "https://e.com/a").single()
    assertEquals("Sports", c.group)
  }

  @Test fun groupTitleBeatsExtGrp() {
    val c = parse("""#EXTINF:-1 group-title="News",A""", "#EXTGRP:Sports", "https://e.com/a").single()
    assertEquals("News", c.group)
  }

  @Test fun readsClearKeyJsonFromKodiProperties() {
    val json = """{"keys":[{"kty":"oct","k":"AAECAwQFBgcICQoLDA0ODw","kid":"ABEiM0RVZneImaq7zN3u_w"}],"type":"temporary"}"""
    val c = parse(
      "#EXTINF:-1,A",
      "#KODIPROP:inputstream.adaptive.license_type=clearkey",
      "#KODIPROP:inputstream.adaptive.license_key=$json",
      "https://e.com/a.mpd").single()
    assertEquals("clearkey", c.drmType)
    assertEquals(json, c.drmLicense)
  }

  @Test fun readsDrmLegacyProperty() {
    val c = parse(
      "#EXTINF:-1,A",
      "#KODIPROP:inputstream.adaptive.drm_legacy=org.w3.clearkey|00112233445566778899aabbccddeeff:000102030405060708090a0b0c0d0e0f",
      "https://e.com/a.mpd").single()
    assertEquals("clearkey", c.drmType)
    assertEquals("00112233445566778899aabbccddeeff:000102030405060708090a0b0c0d0e0f", c.drmLicense)
  }

  @Test fun readsTiviMateStyleDrmOptionsOnTheUrl() {
    val c = parse(
      "#EXTINF:-1,A",
      "https://e.com/a.mpd|User-Agent=UA&drmScheme=clearkey&drmLicense=00112233445566778899aabbccddeeff:000102030405060708090a0b0c0d0e0f").single()
    assertEquals("https://e.com/a.mpd", c.streamUrl)
    assertEquals("clearkey", c.drmType)
    assertEquals("00112233445566778899aabbccddeeff:000102030405060708090a0b0c0d0e0f", c.drmLicense)
    assertEquals(mapOf("User-Agent" to "UA"), c.headers)
  }

  @Test fun readsUrlEncodedJsonLicenceOnTheUrl() {
    val c = parse(
      "#EXTINF:-1,A",
      "https://e.com/a.mpd|drmScheme=clearkey&drmLicense=%7B%22keys%22%3A%5B%7B%22kty%22%3A%22oct%22%2C%22k%22%3A%22AAECAwQFBgcICQoLDA0ODw%3D%3D%22%2C%22kid%22%3A%22ABEiM0RVZneImaq7zN3u_w%3D%3D%22%7D%5D%7D").single()
    assertEquals("""{"keys":[{"kty":"oct","k":"AAECAwQFBgcICQoLDA0ODw==","kid":"ABEiM0RVZneImaq7zN3u_w=="}]}""", c.drmLicense)
  }
}
