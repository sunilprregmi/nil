package np.com.sunilpr.nil.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioMemoryTest {
  private fun track(language: String?, index: Int, channels: Int = 2, label: String? = null) =
    AudioChoice(language, label, channels, "audio/mp4a-latm", null, index)

  @Test fun findsTheSameLanguageAfterTracksMove() {
    assertEquals(0, matchAudio(track("hi", 1), listOf(track("hi", 0), track("ml", 1))))
  }

  @Test fun prefersTheSameLayoutWithinALanguage() {
    assertEquals(1, matchAudio(track("en", 0, channels = 6), listOf(track("en", 0), track("en", 1, channels = 6))))
  }

  @Test fun missingLanguageKeepsThePlayersChoice() {
    assertNull(matchAudio(track("ta", 0), listOf(track("hi", 0), track("ml", 1))))
  }

  @Test fun unnamedTracksMatchByPosition() {
    assertEquals(1, matchAudio(track(null, 1), listOf(track(null, 0), track(null, 1))))
  }
}
