package np.com.sunilpr.nil

import java.io.File
import np.com.sunilpr.nil.ui.settings.Credits
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fails when a library version in gradle/libs.versions.toml is not listed (or is out of date) in the in-app licence list. */
class CreditsTest {
  // Build tools and test libraries never ship inside the APK.
  private val notShipped = setOf(
    "ksp", "androidGradlePlugin", "androidxTest", "androidxTestExt", "androidxTestRunner",
    "androidxTestEspresso", "junit", "coroutines", "kotlin",
  )

  private fun catalog(): File =
    listOf(File("../gradle/libs.versions.toml"), File("gradle/libs.versions.toml")).first { it.exists() }

  @Test
  fun everyShippedLibraryVersionIsCredited() {
    val versions = catalog().readLines()
      .dropWhile { it.trim() != "[versions]" }.drop(1)
      .takeWhile { !it.trim().startsWith("[") }
      .mapNotNull { Regex("""^\s*(\w+)\s*=\s*"([^"]+)"""").find(it)?.destructured }
      .associate { (key, value) -> key to value }
    assertTrue("no versions found", versions.isNotEmpty())
    val listed = Credits.all.mapNotNull { it.version }
    versions.filterKeys { it !in notShipped }.forEach { (key, value) ->
      assertTrue("$key $value is missing from Credits.kt", listed.any { it.contains(value) })
    }
  }

  @Test
  fun everyCreditHasSourceAndLicence() {
    Credits.all.forEach {
      assertTrue(it.name, it.sourceUrl.startsWith("https://"))
      assertTrue(it.name, it.license.isNotBlank())
    }
  }
}
