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
  val altUrls: List<String> = emptyList(),
)

object M3uParser {
  private val attribute = Regex("""([A-Za-z0-9_-]+)="([^"]*)"""")
  private val mediaKinds = setOf("m3u8", "mpd", "ts", "mp4")
  private val hexKeys = Regex("[0-9a-fA-F]{32}:[0-9a-fA-F]{32}(,[0-9a-fA-F]{32}:[0-9a-fA-F]{32})*")
  private val openName = Regex("""(tvg-name=)(?!")""")
  private val unclosed = Regex("""(="[^"]*?)\s+([A-Za-z-]+=")""")
  private val schemes = listOf("http://", "https://", "rtsp://", "rtmp://", "rtmps://", "udp://")

  private class Entry {
    var hasInfo = false
    var name = ""
    var logo: String? = null
    var group: String? = null
    val headers = linkedMapOf<String, String>()
    var drmType: String? = null
    var drmLicense: String? = null
    val drmHeaders = linkedMapOf<String, String>()
    val inactive = mutableListOf<String>()
  }

  private val decoration = Regex("""^([*=~_-])\1{2,}.*""")

  fun parse(text: String): List<ParsedChannel> = parse(text.lineSequence())

  fun parse(lines: Sequence<String>): List<ParsedChannel> {
    val result = mutableListOf<ParsedChannel>()
    var entry = Entry()

    var pending: StringBuilder? = null
    var last = -1
    var bare = -1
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
      if (decoration.matches(line)) {
        last = -1
        continue
      }
      val disabled = if (line.startsWith("#")) line.trimStart('#').trim().takeIf(::isStreamLine)?.substringBefore('|')?.trim() else null
      if (last >= 0 && line.isNotEmpty()) {
        if (!entry.hasInfo && (disabled != null || isStreamLine(line))) {
          val channel = result[last]
          val server = if (disabled != null) "#$disabled" else line.substringBefore('|').trim()
          val known = channel.altUrls.ifEmpty { listOf(channel.streamUrl) }
          if (server !in known) result[last] = channel.copy(altUrls = known + server)
          continue
        }
        last = -1
      }
      // a commented-out channel must not pass its properties on to the next one
      if (!entry.hasInfo && line.startsWith("#") && !line.startsWith("#EXTINF", ignoreCase = true) && line.contains("#EXTINF", ignoreCase = true)) {
        entry = Entry()
        continue
      }
      if (disabled != null) {
        if (entry.hasInfo) entry.inactive.add(disabled)
        continue
      }
      when {
        line.isEmpty() -> Unit
        line.startsWith("#EXTINF", ignoreCase = true) -> {
          if (entry.hasInfo) {
            noUrl(entry)?.let(result::add)
            entry = Entry()
          }
          bare = -1
          readInfo(line, entry)
        }
        line.startsWith("#EXTGRP:", ignoreCase = true) ->

          if (entry.hasInfo && entry.group == null) entry.group = line.substringAfter(':').trim().ifEmpty { null }
        line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> readVlcOption(line.substringAfter(':'), entry)
        line.startsWith("#EXTHTTP:", ignoreCase = true) -> readHttpJson(line.substringAfter(':'), entry)
        line.startsWith("#KODIPROP:", ignoreCase = true) -> readKodiProperty(line.substringAfter(':'), entry)
        line.startsWith("#") -> Unit
        else -> {
          if (!isStreamLine(line) && !entry.hasInfo && line.contains("\",")) {
            entry.hasInfo = true
            entry.name = cleanName(line.substringAfterLast("\",").trim())
          } else if (entry.hasInfo) {
            val channel = if (isStreamLine(line)) toChannel(line, entry) else noUrl(entry)
            channel?.let {
              result.add(if (it.streamUrl.isNotEmpty()) withInactive(it, entry.inactive) else it)
              if (it.streamUrl.isNotEmpty()) {
                last = result.lastIndex
                val plain = entry.headers.isEmpty() && entry.drmType == null && entry.drmLicense == null && entry.inactive.isEmpty()
                bare = if (plain && kind(it.streamUrl) !in mediaKinds) last else -1
              }
            }
            entry = Entry()
          } else if (bare >= 0 && isStreamLine(line) && (entry.headers.isNotEmpty() || entry.drmLicense != null)) {
            // placeholder link right after #EXTINF, the real options and stream follow it
            val channel = result[bare]
            entry.name = channel.name
            entry.logo = channel.logoUrl
            entry.group = channel.group
            toChannel(line, entry)?.let { result[bare] = it }
            last = bare
            bare = -1
            entry = Entry()
          }
        }
      }
    }
    if (entry.hasInfo) noUrl(entry)?.let(result::add)
    return result.filter { it.streamUrl.isNotEmpty() }
  }

  private fun withInactive(channel: ParsedChannel, inactive: List<String>): ParsedChannel {
    if (inactive.isEmpty()) return channel
    // keys belong to DASH, so a DASH stream keeps them whatever the disabled link looks like
    val keepKeys = kind(channel.streamUrl) == "mpd" || kind(inactive.first()) == kind(channel.streamUrl)
    return channel.copy(
      altUrls = inactive.map { "#$it" } + channel.streamUrl,
      drmType = channel.drmType.takeIf { keepKeys },
      drmLicense = channel.drmLicense.takeIf { keepKeys },
      drmHeaders = if (keepKeys) channel.drmHeaders else emptyMap(),
    )
  }

  private fun kind(url: String) = url.substringBefore('?').substringAfterLast('.').lowercase()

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

  private fun noUrl(entry: Entry): ParsedChannel? {
    if (entry.name.isBlank()) return null
    return ParsedChannel(entry.name, entry.logo, entry.group ?: "Ungrouped", "", entry.headers.toMap(), null, null, emptyMap())
  }

  private val trailingNumbers = Regex("""(\s*\(\d{1,3}\)){2,}\s*$""")

  private fun cleanName(name: String) = name.replace(trailingNumbers, "").trim().ifEmpty { name }

  private fun readInfo(line: String, entry: Entry) {
    entry.hasInfo = true

    var quoted = false
    var comma = -1
    val text = line.replace(openName, "$1\"").replace(unclosed, "$1\" $2")
    for (i in text.indices) {
      if (text[i] == '"') quoted = !quoted
      if (text[i] == ',' && !quoted) { comma = i; break }
    }
    if (comma < 0) comma = text.lastIndexOf(',')
    var head = if (comma >= 0) text.substring(0, comma) else text
    var title = if (comma >= 0) text.substring(comma + 1).trim() else ""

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
      "http-cookie" -> entry.headers["Cookie"] = value
    }
  }

  private val jsonPair = Regex(""""((?:[^"\\]|\\.)*)"\s*:\s*"((?:[^"\\]|\\.)*)"""")

  private fun readHttpJson(json: String, entry: Entry) {
    for (m in jsonPair.findAll(json)) {
      val key = unescape(m.groupValues[1])
      val value = unescape(m.groupValues[2]).trim()
      if (key.isNotEmpty() && value.isNotEmpty()) entry.headers[headerName(key)] = value
    }
  }

  private fun unescape(text: String) = text.replace("\\/", "/").replace("\\\"", "\"").replace("\\\\", "\\")

  private fun readKodiProperty(property: String, entry: Entry) {
    val value = property.substringAfter('=', "").trim()
    if (value.isEmpty()) return
    when (property.substringBefore('=').trim().lowercase()) {
      "inputstream.adaptive.stream_headers",
      "inputstream.adaptive.manifest_headers",
      "inputstream.adaptive.common_headers" -> readHeaders(value, entry.headers)
      "inputstream.adaptive.license_type" -> entry.drmType = drmName(value)
      "inputstream.adaptive.drm_legacy" -> {
        val scheme = value.substringBefore('|')
        entry.drmType = drmName(scheme)
        value.substringAfter('|', "").takeIf { it.isNotEmpty() }?.let { entry.drmLicense = it }
      }
      "inputstream.adaptive.license_key" -> {
        val parts = value.split('|')
        val previous = entry.drmLicense
        entry.drmLicense = if (previous != null && hexKeys.matches(previous) && hexKeys.matches(parts[0])) {
          "$previous,${parts[0]}"
        } else parts[0].ifEmpty { null }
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
      into[headerName(key)] = value
    }
  }

  private fun headerName(key: String) = when (key.trim().lowercase()) {
    "user-agent" -> "User-Agent"
    "referer", "referrer" -> "Referer"
    "origin" -> "Origin"
    "cookie" -> "Cookie"
    else -> key.trim()
  }

  private fun decode(value: String): String =
    try { URLDecoder.decode(value.replace("+", "%2B"), "UTF-8") }
    catch (_: IllegalArgumentException) { value }

  private fun toChannel(line: String, entry: Entry): ParsedChannel? {
    val url = line.substringBefore('|').trim()
    if (schemes.none { url.startsWith(it, ignoreCase = true) && url.length > it.length }) return null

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
