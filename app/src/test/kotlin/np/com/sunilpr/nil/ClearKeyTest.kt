package np.com.sunilpr.nil

import np.com.sunilpr.nil.player.ClearKey
import np.com.sunilpr.nil.player.StreamFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClearKeyTest {
  private fun json(license: String) = ClearKey.licenseJson(license)?.toString(Charsets.UTF_8)

  @Test fun convertsOnePair() {

    assertEquals(
      """{"keys":[{"kty":"oct","k":"AAECAwQFBgcICQoLDA0ODw","kid":"ABEiM0RVZneImaq7zN3u_w"}],"type":"temporary"}""",
      json("00112233445566778899aabbccddeeff:000102030405060708090a0b0c0d0e0f"),
    )
  }

  @Test fun supportsSeveralKeys() {
    val text = json("00112233445566778899aabbccddeeff:000102030405060708090a0b0c0d0e0f, ffeeddccbbaa99887766554433221100:0f0e0d0c0b0a09080706050403020100")!!
    assertEquals(2, Regex("\"kid\"").findAll(text).count())
  }

  @Test fun keepsJsonAsIs() {
    assertEquals("""{"keys":[]}""", json("""{"keys":[]}"""))
  }

  @Test fun rejectsBadInput() {
    assertNull(json(""))
    assertNull(json("nothex:nothex"))
    assertNull(json("0011:"))
    assertNull(json("001:0011"))
  }

  private val canonical =
    """{"keys":[{"kty":"oct","k":"AAECAwQFBgcICQoLDA0ODw","kid":"ABEiM0RVZneImaq7zN3u_w"}],"type":"temporary"}"""

  @Test fun normalisesW3cJsonWithPlainBase64() {
    assertEquals(
      canonical,
      json("""{"keys":[{"kty":"oct","k":"AAECAwQFBgcICQoLDA0ODw==","kid":"ABEiM0RVZneImaq7zN3u/w=="}],"type":"temporary"}"""),
    )
  }

  @Test fun normalisesJsonWithEscapedSlashesAndHexValues() {
    assertEquals(
      canonical,
      json("""{"keys":[{"kty":"oct","k":"AAECAwQFBgcICQoLDA0ODw==","kid":"ABEiM0RVZneImaq7zN3u\/w=="}]}"""),
    )
    assertEquals(
      canonical,
      json("""{"keys":[{"kty":"oct","k":"000102030405060708090a0b0c0d0e0f","kid":"00112233445566778899aabbccddeeff"}]}"""),
    )
  }

  @Test fun readsShortJsonMapAndList() {
    assertEquals(canonical, json("""{"00112233445566778899aabbccddeeff":"000102030405060708090a0b0c0d0e0f"}"""))
    assertEquals(canonical, json("""[{"kid":"00112233445566778899aabbccddeeff","k":"000102030405060708090a0b0c0d0e0f"}]"""))
  }

  @Test fun readsSeveralJsonKeys() {
    val text = json("""{"keys":[{"kty":"oct","k":"AAECAwQFBgcICQoLDA0ODw","kid":"ABEiM0RVZneImaq7zN3u_w"},{"kty":"oct","k":"AAECAwQFBgcICQoLDA0ODw","kid":"AAECAwQFBgcICQoLDA0ODw"}]}""")!!
    assertEquals(2, Regex("\"kid\"").findAll(text).count())
  }

  @Test fun rejectsBadJson() {
    assertNull(json("""{"keys":[{"kty":"oct","k":"!!","kid":"ABEiM0RVZneImaq7zN3u_w"}]}"""))
    assertNull(json("""{"notkeys":1}"""))
  }

  @Test fun readsPrettyPrintedW3cJson() {
    val text = json("""
      {
        "keys": [
          {
            "kty": "oct",
            "k": "FmY0xnWCPCNaSpRG-tUuTQ",
            "kid": "nrQFDeRLSAKTLifXUIPiZg"
          }
        ],
        "type": "temporary"
      }
    """)
    assertEquals(
      """{"keys":[{"kty":"oct","k":"FmY0xnWCPCNaSpRG-tUuTQ","kid":"nrQFDeRLSAKTLifXUIPiZg"}],"type":"temporary"}""",
      text,
    )
  }

  @Test fun detectsUrls() {
    assertTrue(ClearKey.isUrl("https://license.example/key"))
    assertTrue(!ClearKey.isUrl("0011:2233"))
  }
}

class StreamFormatTest {
  @Test fun guessesFormat() {
    assertEquals("application/x-mpegURL", StreamFactory.guessMimeType("http://e.com/a/index.m3u8?token=1"))
    assertEquals("application/dash+xml", StreamFactory.guessMimeType("https://e.com/live.mpd"))
    assertEquals("application/vnd.ms-sstr+xml", StreamFactory.guessMimeType("https://e.com/live.isml/Manifest"))
    assertNull(StreamFactory.guessMimeType("http://e.com/live/user/pass/123"))
    assertNull(StreamFactory.guessMimeType("rtsp://e.com/stream.m3u8"))
    assertNull(StreamFactory.guessMimeType("rtmp://e.com/live/stream"))
  }
}
