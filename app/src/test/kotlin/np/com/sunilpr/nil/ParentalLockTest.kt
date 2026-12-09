package np.com.sunilpr.nil

import np.com.sunilpr.nil.data.ParentalLock
import np.com.sunilpr.nil.data.PinHash
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParentalLockTest {
  private val salt = "00112233445566778899aabbccddeeff"

  @Test fun newHashesUsePbkdf2AndMatchOnlyTheRightPin() {
    val stored = PinHash.create(salt, "1234")
    assertFalse(PinHash.isLegacy(stored))
    assertTrue(PinHash.matches(salt, "1234", stored))
    assertFalse(PinHash.matches(salt, "1235", stored))
  }

  @Test fun oldSha256PinsStillUnlock() {
    val stored = PinHash.legacy(salt, "4321")
    assertTrue(PinHash.isLegacy(stored))
    assertTrue(PinHash.matches(salt, "4321", stored))
    assertFalse(PinHash.matches(salt, "0000", stored))
  }

  @Test fun brokenStoredHashNeverMatches() {
    assertFalse(PinHash.matches(salt, "1234", "pbkdf2\$notanumber\$ff"))
  }

  @Test fun lockoutCountsDownAndRoundsUp() {
    assertEquals(10L, ParentalLock.secondsLeft(10_000L, 0L))
    assertEquals(1L, ParentalLock.secondsLeft(1L, 0L))
    assertEquals(0L, ParentalLock.secondsLeft(0L, 5L))
  }

  @Test fun movingTheClockBackCannotStretchTheWait() {
    assertEquals(30L, ParentalLock.secondsLeft(600_000L, 0L))
  }
}
