package np.com.sunilpr.nil

import np.com.sunilpr.nil.search.FuzzySearch
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FuzzySearchTest {
  @Test fun matchesParts() {
    assertNotNull(FuzzySearch.score("sport", "Star Sports 1"))
    assertNotNull(FuzzySearch.score("sports star", "Star Sports 1"))
    assertNotNull(FuzzySearch.score("sprt", "Star Sports 1"))
  }

  @Test fun forgivesOneMistake() {
    assertNotNull(FuzzySearch.score("sprots", "Star Sports 1"))
    assertNotNull(FuzzySearch.score("kantipor", "Kantipur HD"))
  }

  @Test fun rejectsUnrelated() {
    assertNull(FuzzySearch.score("music", "Star Sports 1"))
    assertNull(FuzzySearch.score("star news", "Star Sports 1"))
  }

  @Test fun ranksBetterMatchesFirst() {
    assertTrue(FuzzySearch.score("news", "News 24")!! > FuzzySearch.score("news", "ABC News")!!)
  }
}
