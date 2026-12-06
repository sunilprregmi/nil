package np.com.sunilpr.nil.m3u

import java.net.URLDecoder

data class ParsedChannel(
  val name: String,
  val logoUrl: String?,
  val group: String,
  val streamUrl: String,
  val headers: Map<String, String>,
  val drmType: String?,
  val drmLicense: String?,
  val drmHeaders: Map<String, String>,
)

object M3uParser {
  private val attribute = Regex("""([A-Za-z0-9_-]+)="([^"]*)"""")
  private val schemes = listOf("http://", "https://", "rtsp://", "rtmp://", "rtmps://")

  private class Entry {
    var hasInfo = false
    var name = ""
    var logo: String? = null
    var group: String? = null
    val headers = linkedMapOf<String, String>()
    var drmType: String? = null
    var drmLicense: String? = null
    val drmHeaders = linkedMapOf<String, String>()
  }

  fun parse(text: String): List<ParsedChannel> = parse(text.lineSequence())

  fun parse(lines: Sequence<String>): List<ParsedChannel> {
    val result = mutableListOf<ParsedChannel>()
    var entry = Entry()
    // A ClearKey JSON licence pasted on several lines: keep reading until its braces close.
    var pending: StringBuilder? = null
    for (raw in lines) {
      var line = raw.trim().removePrefix("\uFEFF")
      val open = pending
      if (open != null) {
        open.append(line)
        if (bracesOpen(open)) continue
        line = open.toString()
        pending = null
      } else if (line.startsWith("#KODIPROP:", ignoreCase = true) && bracesOpen(line)) {
        pending = StringBuilder(line)
        continue
      }
      when {
        line.isEmpty() -> Unit
        line.startsWith("#EXTINF", ignoreCase = true) -> {

          // Options listed before the #EXTINF line still belong to this channel, so only a finished entry is dropped.
          if (entry.hasInfo) {
            noUrl(entry)?.let(result::add)
            entry = Entry()
          }
          readInfo(line, entry)
        }
        line.startsWith("#EXTGRP:", ignoreCase = true) ->

          if (entry.hasInfo && entry.group == null) entry.group = line.substringAfter(':').trim().ifEmpty { null }
        line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> readVlcOption(line.substringAfter(':'), entry)
        line.startsWith("#KODIPROP:", ignoreCase = true) -> readKodiProperty(line.substringAfter(':'), entry)
        line.startsWith("#") -> Unit
        else -> {
          if (!isStreamLine(line) && !entry.hasInfo && line.contains("\",")) {
            // A broken entry that lost its #EXTINF start: keep what follows the last attribute as the name.
            entry.hasInfo = true
            entry.name = cleanName(line.substringAfterLast("\",").trim())
          } else if (entry.hasInfo) {
            val channel = if (isStreamLine(line)) toChannel(line, entry) else noUrl(entry)
            channel?.let(result::add)
            entry = Entry()
          }
        }
      }
    }
    if (entry.hasInfo) noUrl(entry)?.let(result::add)
    return result
  }

  private fun bracesOpen(text: CharSequence): Boolean {
    var depth = 0
    for (c in text) {
      if (c == '{') depth++ else if (c == '}') depth--
    }
    return depth > 0
  }

  private fun isStreamLine(line: String): Boolean {
    val url = line.substringBefore('|').trim()
    return schemes.any { url.startsWith(it, ignoreCase = true) && url.length > it.length }
  }

  /** A channel the playlist lists without any stream: kept (with an empty URL) so it can be shown and flagged. */
  private fun noUrl(entry: Entry): ParsedChannel? {
    if (entry.name.isBlank()) return null
    return ParsedChannel(entry.name, entry.logo, entry.group ?: "Ungrouped", "", entry.headers.toMap(), null, null, emptyMap())
  }

  private val trailingNumbers = Regex("""(\s*\(\d{1,3}\)){2,}\s*$""")

  /** Some generators append "(2) (2) (2) …" to names to keep them unique; drop that run. */
  private fun cleanName(name: String) = name.replace(trailingNumbers, "").trim().ifEmpty { name }

  private fun readInfo(line: String, entry: Entry) {
    entry.hasInfo = true

    var quoted = false
    var comma = -1
    for (i in line.indices) {
      if (line[i] == '"') quoted = !quoted
      if (line[i] == ',' && !quoted) { comma = i; break }
    }
    var head = if (comma >= 0) line.substring(0, comma) else line
    var title = if (comma >= 0) line.substring(comma + 1).trim() else ""
    // "…group-title="x",-1 tvg-id="",Name": a second attribute block before the real name.
    while (true) {
      var q = false
      var next = -1
      for (i in title.indices) {
        if (title[i] == '"') q = !q
        if (title[i] == ',' && !q) { next = i; break }
      }
      if (next < 0) break
      val lead = title.substring(0, next)
      if (lead.replace(attribute, "").trim().let { it.isNotEmpty() && !it.matches(Regex("-?\\d+")) }) break
      if (!attribute.containsMatchIn(lead) && lead.isBlank()) break
      head += " $lead"
      title = title.substring(next + 1).trim()
    }
    title = cleanName(title)
    val values = attribute.findAll(head).associate { it.groupValues[1].lowercase() to it.groupValues[2].trim() }
    values["http-user-agent"]?.takeIf { it.isNotEmpty() }?.let { entry.headers["User-Agent"] = it }
    (values["http-referrer"] ?: values["http-referer"])?.takeIf { it.isNotEmpty() }?.let { entry.headers["Referer"] = it }
    values["http-origin"]?.takeIf { it.isNotEmpty() }?.let { entry.headers["Origin"] = it }
    entry.name = title.ifEmpty { values["tvg-name"].orEmpty() }
    entry.logo = values["tvg-logo"]?.ifEmpty { null }
    entry.group = values["group-title"]?.ifEmpty { null }
  }

  private fun readVlcOption(option: String, entry: Entry) {
    val value = option.substringAfter('=', "").trim()
    if (value.isEmpty()) return
    when (option.substringBefore('=').trim().lowercase()) {
      "http-user-agent" -> entry.headers["User-Agent"] = value
      "http-referrer", "http-referer" -> entry.headers["Referer"] = value
      "http-origin" -> entry.headers["Origin"] = value
    }
  }

  private fun readKodiProperty(property: String, entry: Entry) {
    val value = property.substringAfter('=', "").trim()
    if (value.isEmpty()) return
    when (property.substringBefore('=').trim().lowercase()) {
      "inputstream.adaptive.stream_headers" -> readHeaders(value, entry.headers)
      "inputstream.adaptive.license_type" -> entry.drmType = drmName(value)
      "inputstream.adaptive.drm_legacy" -> {
        // drm_legacy=org.w3.clearkey|kid:key (or a licence URL, or the JSON licence)
        val scheme = value.substringBefore('|')
        entry.drmType = drmName(scheme)
        value.substringAfter('|', "").takeIf { it.isNotEmpty() }?.let { entry.drmLicense = it }
      }
      "inputstream.adaptive.license_key" -> {

        val parts = value.split('|')
        entry.drmLicense = parts[0].ifEmpty { null }
        parts.getOrNull(1)?.let { readHeaders(it, entry.drmHeaders) }
      }
    }
  }

  private fun drmName(value: String): String {
    val lower = value.lowercase()
    return listOf("widevine", "playready", "clearkey").firstOrNull { it in lower } ?: lower
  }

  private fun readHeaders(text: String, into: MutableMap<String, String>) {
    for (pair in text.split('&')) {
      val key = pair.substringBefore('=').trim()
      val value = decode(pair.substringAfter('=', "").trim())
      if (key.isEmpty() || value.isEmpty()) continue
      val name = when (key.lowercase()) {
        "user-agent" -> "User-Agent"
        "referer", "referrer" -> "Referer"
        "origin" -> "Origin"
        "cookie" -> "Cookie"
        else -> key
      }
      into[name] = value
    }
  }

  private fun decode(value: String): String =
    try { URLDecoder.decode(value.replace("+", "%2B"), "UTF-8") }
    catch (_: IllegalArgumentException) { value }

  private fun toChannel(line: String, entry: Entry): ParsedChannel? {
    val url = line.substringBefore('|').trim()
    if (schemes.none { url.startsWith(it, ignoreCase = true) && url.length > it.length }) return null
    // TiviMate style: url|drmScheme=clearkey&drmLicense=<kid:key, JSON or licence URL>, next to any header options.
    val options = linkedMapOf<String, String>()
    readHeaders(line.substringAfter('|', ""), options)
    var drmType = entry.drmType
    var drmLicense = entry.drmLicense
    options.entries.firstOrNull { it.key.equals("drmScheme", ignoreCase = true) }?.let { drmType = drmName(it.value) }
    options.entries.firstOrNull { it.key.equals("drmLicense", ignoreCase = true) }?.let { drmLicense = it.value }
    options.keys.removeAll { it.equals("drmScheme", ignoreCase = true) || it.equals("drmLicense", ignoreCase = true) }
    entry.headers.putAll(options)
    return ParsedChannel(
      name = entry.name.ifEmpty { url.substringBefore('?').trimEnd('/').substringAfterLast('/') },
      logoUrl = entry.logo,
      group = entry.group ?: "Ungrouped",
      streamUrl = url,
      headers = entry.headers.toMap(),
      drmType = drmType,
      drmLicense = drmLicense,
      drmHeaders = entry.drmHeaders.toMap(),
    )
  }
}