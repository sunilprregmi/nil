package np.com.sunilpr.nil.search

object FuzzySearch {
  private val separators = Regex("[^\\p{L}\\p{M}\\p{N}+]+")

  fun score(query: String, name: String): Int? {
    val text = name.lowercase()
    val words = text.split(separators).filter { it.isNotEmpty() }
    var total = 0
    for (token in query.lowercase().trim().split(Regex("\\s+"))) {
      if (token.isEmpty()) continue
      total += tokenScore(token, text, words) ?: return null
    }

    return total * 1000 - text.length.coerceAtMost(999)
  }

  private fun tokenScore(token: String, text: String, words: List<String>): Int? {
    val at = text.indexOf(token)
    if (at == 0) return 100
    if (words.any { it.startsWith(token) }) return 80
    if (at > 0) return 60
    val span = subsequenceSpan(token, text)
    if (span != null && span <= token.length * 3) return 40 - (span - token.length).coerceAtMost(30)
    if (token.length >= 4 && words.any { oneMistake(token, it) || oneMistake(token, it.take(token.length)) }) return 5
    return null
  }

  private fun subsequenceSpan(token: String, text: String): Int? {
    if (token.length < 2) return null
    var start = text.indexOf(token[0])
    var best: Int? = null
    while (start >= 0) {
      var pos = start
      var matched = 1
      while (matched < token.length) {
        pos = text.indexOf(token[matched], pos + 1)
        if (pos < 0) return best
        matched++
      }
      best = minOf(best ?: Int.MAX_VALUE, pos - start + 1)
      start = text.indexOf(token[0], start + 1)
    }
    return best
  }

  private fun oneMistake(a: String, b: String): Boolean {
    if (kotlin.math.abs(a.length - b.length) > 1) return false
    var i = 0
    while (i < a.length && i < b.length && a[i] == b[i]) i++
    if (i == a.length || i == b.length) return true
    return a.substring(i + 1) == b.substring(i + 1) ||
      a.substring(i + 1) == b.substring(i) ||
      a.substring(i) == b.substring(i + 1) ||
      (i + 1 < a.length && i + 1 < b.length && a[i] == b[i + 1] && a[i + 1] == b[i] &&
        a.substring(i + 2) == b.substring(i + 2))
  }
}
