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
    for (raw in lines) {
      val line = raw.trim().removePrefix("﻿")
      when {
        line.isEmpty() -> Unit
        line.startsWith("#EXTINF", ignoreCase = true) -> {

          if (entry.hasInfo) entry = Entry()
          readInfo(line, entry)
        }
        line.startsWith("#EXTGRP:", ignoreCase = true) ->

          if (entry.hasInfo && entry.group == null) entry.group = line.substringAfter(':').trim().ifEmpty { null }
        line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> readVlcOption(line.substringAfter(':'), entry)
        line.startsWith("#KODIPROP:", ignoreCase = true) -> readKodiProperty(line.substringAfter(':'), entry)
        line.startsWith("#") -> Unit
        else -> {
          if (entry.hasInfo) toChannel(line, entry)?.let(result::add)
          entry = Entry()
        }
      }
    }
    return result
  }

  private fun readInfo(line: String, entry: Entry) {
    entry.hasInfo = true

    var quoted = false
    var comma = -1
    for (i in line.indices) {
      if (line[i] == '"') quoted = !quoted
      if (line[i] == ',' && !quoted) { comma = i; break }
    }
    val head = if (comma >= 0) line.substring(0, comma) else line
    val values = attribute.findAll(head).associate { it.groupValues[1].lowercase() to it.groupValues[2].trim() }
    val title = if (comma >= 0) line.substring(comma + 1).trim() else ""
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
