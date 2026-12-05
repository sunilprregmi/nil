package np.com.sunilpr.nil.player

import java.util.Base64

/**
 * Turns the ClearKey licence text from a playlist into the JSON that Android's ClearKey DRM wants.
 *
 * Accepted forms (as written by Kodi, TiviMate and similar apps):
 *  - `kid:key` in hex, several separated by commas, spaces or semicolons
 *  - the W3C JSON licence `{"keys":[{"kty":"oct","k":"…","kid":"…"}],"type":"temporary"}`, with the values in
 *    base64url, plain base64 (with + / =) or 32-digit hex
 *  - a short JSON map of hex ids to hex keys: `{"kid":"key"}`
 *  - a JSON list of `{"kid":"…","k":"…"}` objects
 */
object ClearKey {
  private val hexPattern = Regex("[0-9a-fA-F]+")
  private val separators = Regex("[,;\\s]+")
  private val keysMarker = Regex(""""keys"\s*:""")
  private val objectBlock = Regex("""\{[^{}]*\}""")
  private val member = Regex(""""([^"\\]+)"\s*:\s*"((?:[^"\\]|\\.)*)"""")
  private val notKeys = setOf("kty", "type", "alg", "use", "ext", "key_ops")

  fun isUrl(license: String) =
    license.startsWith("http://", ignoreCase = true) || license.startsWith("https://", ignoreCase = true)

  fun licenseJson(license: String): ByteArray? {
    val text = license.trim()
    if (text.startsWith("{") || text.startsWith("[")) return fromJson(text)
    val keys = text.split(separators).filter { it.isNotEmpty() }.map { pair ->
      val kid = hex(pair.substringBefore(':')) ?: return null
      val key = hex(pair.substringAfter(':', "")) ?: return null
      kid to key
    }
    return build(keys)
  }

  private fun build(keys: List<Pair<ByteArray, ByteArray>>): ByteArray? {
    if (keys.isEmpty()) return null
    val encoder = Base64.getUrlEncoder().withoutPadding()
    val entries = keys.joinToString(",") { (kid, key) ->
      """{"kty":"oct","k":"${encoder.encodeToString(key)}","kid":"${encoder.encodeToString(kid)}"}"""
    }
    return """{"keys":[$entries],"type":"temporary"}""".toByteArray()
  }

  private fun fromJson(text: String): ByteArray? {
    val marker = keysMarker.find(text)
    val scope = if (marker != null) text.substring(marker.range.last + 1) else text
    val blocks = objectBlock.findAll(scope).map { it.value }.toList()
    // A licence that names no keys at all is passed on untouched, so the DRM error is the real one.
    if (blocks.isEmpty()) return if (marker != null) text.toByteArray() else null
    val keys = mutableListOf<Pair<ByteArray, ByteArray>>()
    for (block in blocks) {
      val members = member.findAll(block).associate { it.groupValues[1] to unescape(it.groupValues[2]) }
      val kid = members["kid"]
      val key = members["k"]
      if (kid != null && key != null) {
        keys += (decodeId(kid) ?: return null) to (decodeId(key) ?: return null)
      } else {
        // {"<kid>":"<key>"} map
        for ((name, value) in members) {
          if (name.lowercase() in notKeys) continue
          keys += (decodeId(name) ?: return null) to (decodeId(value) ?: return null)
        }
      }
    }
    return build(keys)
  }

  private fun unescape(value: String) = value.replace("\\/", "/")

  /** 32 hex digits, or base64 in any of its spellings (url-safe or not, padded or not). */
  private fun decodeId(value: String): ByteArray? {
    val text = value.trim()
    if (text.length == 32) hex(text)?.let { return it }
    if (text.isEmpty()) return null
    return try {
      Base64.getUrlDecoder().decode(text.replace('+', '-').replace('/', '_').trimEnd('='))
    } catch (_: IllegalArgumentException) {
      null
    }
  }

  internal fun hex(text: String): ByteArray? {
    if (text.isEmpty() || text.length % 2 != 0 || !hexPattern.matches(text)) return null
    return ByteArray(text.length / 2) { text.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
  }
}
