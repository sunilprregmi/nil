@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui.stream

import np.com.sunilpr.nil.ui.reachableScroll
import np.com.sunilpr.nil.ui.ReachableTopBar
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.net.URI
import np.com.sunilpr.nil.player.ClearKey
import np.com.sunilpr.nil.data.ProxyConfig
import np.com.sunilpr.nil.data.ProxyType
import androidx.compose.ui.text.input.PasswordVisualTransformation

data class StreamRequest(
  val url: String,
  val headers: Map<String, String>,
  val drmType: String?,
  val drmLicense: String?,
  val proxy: ProxyConfig? = null,
)

private enum class DrmChoice(val label: String, val type: String?) {
  NONE("None", null),
  WIDEVINE("Widevine", "widevine"),
  PLAYREADY("PlayReady", "playready"),
  CLEARKEY("ClearKey", "clearkey"),
}

private enum class AgentChoice(val label: String, val value: String?) {
  DEFAULT("Default", null),
  CHROME_ANDROID(
    "Chrome Android",
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
  ),
  CHROME_PC(
    "Chrome PC",
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
  ),
  IE_PC("IE PC", "Mozilla/5.0 (Windows NT 10.0; WOW64; Trident/7.0; rv:11.0) like Gecko"),
  FIREFOX_PC("Firefox PC", "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:133.0) Gecko/20100101 Firefox/133.0"),
  IPHONE(
    "iPhone",
    "Mozilla/5.0 (iPhone; CPU iPhone OS 17_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Mobile/15E148 Safari/604.1",
  ),
  NOKIA(
    "Nokia",
    "Mozilla/5.0 (Symbian/3; Series60/5.2 NokiaN8-00/012.002; Profile/MIDP-2.1 Configuration/CLDC-1.1) AppleWebKit/533.4 (KHTML, like Gecko) NokiaBrowser/7.3.0 Mobile Safari/533.4 3gpp-gba",
  ),
  CUSTOM("Custom", null),
}

@Composable
fun StreamScreen(onPlay: (StreamRequest) -> Unit, bottomBar: @Composable () -> Unit) {
  var url by rememberSaveable { mutableStateOf("") }
  var cookie by rememberSaveable { mutableStateOf("") }
  var referer by rememberSaveable { mutableStateOf("") }
  var origin by rememberSaveable { mutableStateOf("") }
  var drm by rememberSaveable { mutableStateOf(DrmChoice.NONE) }
  var license by rememberSaveable { mutableStateOf("") }
  var agent by rememberSaveable { mutableStateOf(AgentChoice.DEFAULT) }
  var customAgent by rememberSaveable { mutableStateOf("") }
  var agentMenu by remember { mutableStateOf(false) }
  var showError by rememberSaveable { mutableStateOf(false) }
  var proxyType by rememberSaveable { mutableStateOf(ProxyType.NONE) }
  var proxyHost by rememberSaveable { mutableStateOf("") }
  var proxyPort by rememberSaveable { mutableStateOf("") }
  var proxyUser by rememberSaveable { mutableStateOf("") }
  var proxyPass by rememberSaveable { mutableStateOf("") }

  val valid = url.trim().let { it.startsWith("http://", true) || it.startsWith("https://", true) || it.startsWith("rtsp://", true) || it.startsWith("rtmp", true) || it.startsWith("udp://", true) }

  val proxyOk = proxyType == ProxyType.NONE || (proxyHost.isNotBlank() && proxyPort.toIntOrNull() in 1..65535)

  val licenseOk = drm != DrmChoice.CLEARKEY || license.isBlank() || ClearKey.isUrl(license.trim()) || ClearKey.licenseJson(license) != null

  val scroll = androidx.compose.material3.TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
  Scaffold(
    modifier = Modifier.reachableScroll(scroll),
    topBar = { ReachableTopBar("Stream", scroll, large = false) },
    bottomBar = bottomBar,
  ) { padding ->
    Column(
      Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      OutlinedTextField(
        value = url,
        onValueChange = { url = it; showError = false },
        label = { Text("Stream URL") },
        isError = showError && !valid,
        supportingText = if (showError && !valid) {
          { Text("Enter a full link, such as https://…") }
        } else null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(cookie, { cookie = it }, label = { Text("Cookie (optional)") }, modifier = Modifier.fillMaxWidth())
      OutlinedTextField(referer, { referer = it }, label = { Text("Referer (optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth())
      OutlinedTextField(origin, { origin = it }, label = { Text("Origin (optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth())

      Text("DRM", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
      SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        DrmChoice.entries.forEachIndexed { i, choice ->
          SegmentedButton(
            selected = drm == choice,
            onClick = { drm = choice },
            shape = SegmentedButtonDefaults.itemShape(i, DrmChoice.entries.size),
            label = { Text(choice.label, maxLines = 1) },
          )
        }
      }
      if (drm != DrmChoice.NONE) {
        OutlinedTextField(
          value = license,
          onValueChange = { license = it; showError = false },
          label = { Text(if (drm == DrmChoice.CLEARKEY) "Licence URL, kid:key or JSON keys" else "Licence URL") },
          isError = showError && !licenseOk,
          supportingText = if (showError && !licenseOk) {
            { Text("These keys are not valid. Use kid:key in hex or the JSON {\"keys\":[…]}.") }
          } else null,
          modifier = Modifier.fillMaxWidth(),
        )
      }

      Text("User agent", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
      ExposedDropdownMenuBox(expanded = agentMenu, onExpandedChange = { agentMenu = it }) {
        OutlinedTextField(
          value = agent.label,
          onValueChange = {},
          readOnly = true,
          trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = agentMenu) },
          modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = agentMenu, onDismissRequest = { agentMenu = false }) {
          AgentChoice.entries.forEach { choice ->
            DropdownMenuItem(text = { Text(choice.label) }, onClick = { agent = choice; agentMenu = false })
          }
        }
      }
      if (agent == AgentChoice.CUSTOM) {
        OutlinedTextField(customAgent, { customAgent = it }, label = { Text("Custom user agent") }, modifier = Modifier.fillMaxWidth())
      }

      Text("Proxy (optional)", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
      SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        ProxyType.entries.forEachIndexed { i, value ->
          SegmentedButton(
            selected = proxyType == value,
            onClick = { proxyType = value; showError = false },
            shape = SegmentedButtonDefaults.itemShape(i, ProxyType.entries.size),
          ) { Text(value.label, maxLines = 1) }
        }
      }
      if (proxyType != ProxyType.NONE) {
        val proxyError = showError && !proxyOk
        OutlinedTextField(
          value = proxyHost,
          onValueChange = { proxyHost = it.trim() },
          label = { Text("Address") },
          singleLine = true,
          isError = proxyError,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = proxyPort,
          onValueChange = { proxyPort = it.filter(Char::isDigit).take(5) },
          label = { Text("Port") },
          singleLine = true,
          isError = proxyError,
          supportingText = if (proxyError) { { Text("Enter the proxy address and a port from 1 to 65535") } } else null,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = proxyUser,
          onValueChange = { proxyUser = it.replace("\n", "") },
          label = { Text("Username (optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        if (proxyUser.isNotBlank()) {
          OutlinedTextField(
            value = proxyPass,
            onValueChange = { proxyPass = it },
            label = { Text("Password") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }

      Button(
        onClick = {
          if (!valid || !licenseOk || !proxyOk) {
            showError = true
          } else {
            val headers = linkedMapOf<String, String>()
            cookie.trim().takeIf { it.isNotEmpty() }?.let { headers["Cookie"] = it }
            referer.trim().takeIf { it.isNotEmpty() }?.let { headers["Referer"] = it }
            origin.trim().takeIf { it.isNotEmpty() }?.let { headers["Origin"] = it }
            val ua = if (agent == AgentChoice.CUSTOM) customAgent.trim().takeIf { it.isNotEmpty() } else agent.value
            ua?.let { headers["User-Agent"] = it }
            onPlay(
              StreamRequest(
                url.trim(),
                headers,
                drm.type,
                license.trim().takeIf { drm != DrmChoice.NONE && it.isNotEmpty() },
                if (proxyType == ProxyType.NONE) null else ProxyConfig(
                  proxyType,
                  proxyHost.trim(),
                  proxyPort.toInt(),
                  proxyUser.trim().takeIf { it.isNotEmpty() },
                  proxyPass.takeIf { proxyUser.isNotBlank() && it.isNotEmpty() },
                ),
              ),
            )
          }
        },
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.fillMaxWidth().height(56.dp),
      ) { Text("Play") }
    }
  }
}

internal fun streamFileName(url: String): String =
  android.net.Uri.parse(url).lastPathSegment?.substringBeforeLast('.')?.takeIf { it.isNotBlank() } ?: streamName(url)

internal fun streamName(url: String): String =
  try { URI(url).host?.removePrefix("www.") ?: "Stream" } catch (_: Exception) { "Stream" }
