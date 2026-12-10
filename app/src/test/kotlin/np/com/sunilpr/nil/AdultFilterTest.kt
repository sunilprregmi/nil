package np.com.sunilpr.nil

import np.com.sunilpr.nil.data.AdultFilter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdultFilterTest {
  @Test fun flagsAdultGroupsAndNames() {
    assertTrue(AdultFilter.isAdult("XXX", "Some channel"))
    assertTrue(AdultFilter.isAdult("Movies", "Playboy TV"))
    assertTrue(AdultFilter.isAdult("Adults 18+", "Anything"))
    assertTrue(AdultFilter.isAdult("Entertainment", "Night Porn HD"))
    assertTrue(AdultFilter.isAdult("Adult", "x"))
  }

  @Test fun keepsOrdinaryChannels() {
    assertFalse(AdultFilter.isAdult("Sports", "Star Sports 1"))
    assertFalse(AdultFilter.isAdult("Kids", "Sussex News"))
    assertFalse(AdultFilter.isAdult("Entertainment", "Essex TV"))
    assertFalse(AdultFilter.isAdult("Cartoons", "Adult Swim"))
    assertFalse(AdultFilter.isAdult("Movies", "Max 2018 Classics"))
    assertFalse(AdultFilter.isAdult("", ""))
  }
}
