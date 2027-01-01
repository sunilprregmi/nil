package np.com.sunilpr.nil

import np.com.sunilpr.nil.m3u.M3uParser
import org.junit.Assert.assertEquals
import org.junit.Test

class M3uParserTest {
  @Test
  fun commentedDuplicateDoesNotShadowPlayableChannel() {
    val text = """
      #EXTM3U
      #EXTINF:-1 group-title="MOVIES",HBO Signature
      https://example.com/hbosignature.mpd

      #EXTINF:-1 group-title="MOVIES", HBO Signature
      #KODIPROP:inputstream.adaptive.license_type=com.widevine.alpha
      #https://example.com/other.mpd
    """.trimIndent()
    val channels = M3uParser.parse(text)
    assertEquals(1, channels.size)
    assertEquals("https://example.com/hbosignature.mpd", channels[0].streamUrl)
  }

  @Test
  fun channelWithNoPlayableLinkIsDropped() {
    val text = "#EXTM3U\n#EXTINF:-1,Lonely\n#https://example.com/x.m3u8\n"
    val channels = M3uParser.parse(text)
    assertEquals(0, channels.size)
  }

  @Test
  fun readsExthttpJsonAndKodiManifestHeaders() {
    val text = """
      #EXTM3U
      #EXTINF:-1,One
      #EXTHTTP:{"Cookie":"a=b","user-agent":"UA1","Referer":"https:\/\/site.example\/"}
      https://example.com/one.m3u8
      #EXTINF:-1,Two
      #KODIPROP:inputstream.adaptive.manifest_headers=Referer=https://m.example/&Origin=https://m.example
      #EXTVLCOPT:http-cookie=c=d
      https://example.com/two.mpd
    """.trimIndent()
    val channels = M3uParser.parse(text)
    assertEquals(mapOf("Cookie" to "a=b", "User-Agent" to "UA1", "Referer" to "https://site.example/"), channels[0].headers)
    assertEquals("https://m.example/", channels[1].headers["Referer"])
    assertEquals("https://m.example", channels[1].headers["Origin"])
    assertEquals("c=d", channels[1].headers["Cookie"])
  }

  @Test
  fun udpStreamsAreKept() {
    val text = "#EXTM3U\n#EXTINF:-1,Multicast\nudp://@239.1.1.1:1234\n"
    val channels = M3uParser.parse(text)
    assertEquals(1, channels.size)
    assertEquals("udp://@239.1.1.1:1234", channels[0].streamUrl)
  }

  @Test
  fun disabledPageLinkKeepsDashKeys() {
    val text = """
      #EXTINF:-1,One
      ##https://example.com/page
      #KODIPROP:inputstream.adaptive.license_type=clearkey
      #KODIPROP:inputstream.adaptive.license_key=aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa:bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb
      #KODIPROP:inputstream.adaptive.license_key=bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb:aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa
      https://example.com/one.mpd
    """.trimIndent()
    val channel = M3uParser.parse(text).single()
    assertEquals("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa:bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb,bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb:aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", channel.drmLicense)
  }

  @Test
  fun placeholderLinkIsReplacedByRealStream() {
    val text = """
      #EXTINF:-1,One
      https://example.com/page
      #KODIPROP:inputstream.adaptive.license_type=clearkey
      #KODIPROP:inputstream.adaptive.license_key=aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa:bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb
      https://example.com/one.mpd
    """.trimIndent()
    val channel = M3uParser.parse(text).single()
    assertEquals("https://example.com/one.mpd", channel.streamUrl)
    assertEquals("clearkey", channel.drmType)
  }

  @Test
  fun commentedChannelDoesNotLeakKeys() {
    val text = """
      #KODIPROP:inputstream.adaptive.license_key=aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa:bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb
      # disabled: #EXTINF:-1,Off
      #EXTINF:-1,On
      https://example.com/on.mpd
    """.trimIndent()
    assertEquals(null, M3uParser.parse(text).single().drmLicense)
  }

  @Test
  fun brokenQuotesStillGiveNameAndGroup() {
    val text = """
      #EXTINF:-1 tvg-logo="https://example.com/a.png group-title="Sports",One
      https://example.com/one.mpd
      #EXTINF:-1 tvg-name=Two HD" group-title="Docs",Two
      https://example.com/two.mpd
    """.trimIndent()
    val channels = M3uParser.parse(text)
    assertEquals(listOf("One", "Two"), channels.map { it.name })
    assertEquals(listOf("Sports", "Docs"), channels.map { it.group })
  }
}
