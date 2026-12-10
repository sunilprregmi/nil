package np.com.sunilpr.nil.data

object AdultFilter {
  private val words = Regex(
    "(?<![a-z0-9])(?:porn\\w*|xxx+|x-rated|nsfw|erotic\\w*|hentai|sex|sexy|milf|playboy|hustler|brazzers|dorcel|adults?|18\\s*\\+|21\\s*\\+)(?![a-z0-9])",
    RegexOption.IGNORE_CASE,
  )
  private val allowed = Regex("adult\\s+swim", RegexOption.IGNORE_CASE)

  fun isAdultText(text: String): Boolean {
    if (text.isBlank()) return false
    return words.containsMatchIn(allowed.replace(text, " "))
  }

  fun isAdult(group: String, name: String): Boolean = isAdultText(group) || isAdultText(name)
}
