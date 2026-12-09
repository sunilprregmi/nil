@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui.provider

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import np.com.sunilpr.nil.R
import np.com.sunilpr.nil.data.LogoType
import np.com.sunilpr.nil.data.Provider
import np.com.sunilpr.nil.data.ProxyType
import np.com.sunilpr.nil.data.SourceType
import np.com.sunilpr.nil.data.UpdateWorker
import np.com.sunilpr.nil.data.UserAgentMode

private val UPDATE_PRESETS = listOf(
  0 to "No update", 30 to "30 min", 60 to "1 hr", 180 to "3 hr", 360 to "6 hr", 720 to "12 hr", 1440 to "24 hr",
)

@Composable
fun AddProviderScreen(providerId: Long, onBack: () -> Unit, prefill: np.com.sunilpr.nil.EditProvider = np.com.sunilpr.nil.EditProvider()) {
  val application = LocalContext.current.applicationContext as Application
  val viewModel = viewModel { ProviderViewModel(application) }
  val state by viewModel.state.collectAsStateWithLifecycle()
  val saving = state == SaveState.Loading
  var logoType by rememberSaveable { mutableStateOf(if (prefill.logo.isNotEmpty()) LogoType.URL else LogoType.DEFAULT) }
  var builtIn by rememberSaveable { mutableStateOf("tv") }
  var logoUrl by rememberSaveable { mutableStateOf(prefill.logo) }
  var originalSource by rememberSaveable { mutableStateOf("") }
  var loaded by rememberSaveable { mutableStateOf(providerId == 0L) }
  var name by rememberSaveable { mutableStateOf(prefill.name) }
  var type by rememberSaveable { mutableStateOf(if (prefill.file.isNotEmpty()) SourceType.FILE else SourceType.URL) }
  var url by rememberSaveable { mutableStateOf(prefill.url) }
  var fileUri by rememberSaveable { mutableStateOf(prefill.file) }
  var fileName by rememberSaveable { mutableStateOf(prefill.fileName) }
  var submitted by rememberSaveable { mutableStateOf(false) }
  var updateMinutes by rememberSaveable { mutableIntStateOf(0) }
  var customUpdate by rememberSaveable { mutableStateOf(false) }
  var customText by rememberSaveable { mutableStateOf("") }
  var agentMode by rememberSaveable { mutableStateOf(UserAgentMode.SOURCE) }
  var agentText by rememberSaveable { mutableStateOf("") }
  var proxyType by rememberSaveable { mutableStateOf(ProxyType.NONE) }
  var proxyHost by rememberSaveable { mutableStateOf("") }
  var proxyPort by rememberSaveable { mutableStateOf("") }
  var proxyUser by rememberSaveable { mutableStateOf("") }
  var proxyPass by rememberSaveable { mutableStateOf("") }

  val context = LocalContext.current

  val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) {
      runCatching {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      fileUri = uri.toString()
      fileName = displayName(context, uri)
    }
  }

  LaunchedEffect(providerId) {
    if (!loaded) {
      viewModel.load(providerId)?.let {
        name = it.name
        type = it.sourceType
        originalSource = it.source
        if (it.sourceType == SourceType.URL) {
          url = it.source
        } else {
          fileUri = it.source
          fileName = displayName(context, Uri.parse(it.source))
        }
        updateMinutes = it.updateMinutes
        agentMode = it.userAgentMode
        agentText = it.userAgent.orEmpty()
        proxyType = it.proxyType
        proxyHost = it.proxyHost.orEmpty()
        proxyPort = if (it.proxyPort > 0) it.proxyPort.toString() else ""
        proxyUser = it.proxyUser.orEmpty()
        proxyPass = it.proxyPass.orEmpty()
        if (it.updateMinutes > 0 && it.updateMinutes !in UPDATE_PRESETS.map { p -> p.first }) {
          customUpdate = true
          customText = it.updateMinutes.toString()
        }
        logoType = it.logoType
        if (it.logoType == LogoType.BUILTIN) builtIn = it.logoValue ?: "tv"
        if (it.logoType == LogoType.URL) logoUrl = it.logoValue.orEmpty()
      }
      loaded = true
    }
  }
  LaunchedEffect(state) { if (state == SaveState.Done) onBack() }

  val source = if (type == SourceType.URL) url.trim() else fileUri
  val checked = validateProvider(name, type, url, fileUri, fileName, proxyType, proxyHost, proxyPort)

  val errors = if (source.isNotEmpty() && source == originalSource) checked.copy(source = null) else checked

  Scaffold(
    topBar = {
      MediumFlexibleTopAppBar(
        title = { Text(if (providerId == 0L) "Add provider" else "Edit provider") },
        navigationIcon = {
          IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), "Back") }
        },
      )
    },
    bottomBar = {
      Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
          Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          (state as? SaveState.Error)?.let { Text(it.message, color = MaterialTheme.colorScheme.error) }
          Button(
            onClick = {
              submitted = true
              if (!errors.isValid) {
              } else {
                val value = when (logoType) {
                  LogoType.DEFAULT -> null
                  LogoType.BUILTIN -> builtIn
                  LogoType.URL -> logoUrl.trim().ifEmpty { null }
                }
                viewModel.save(
                  Provider(
                    id = providerId,
                    name = name.trim(),
                    sourceType = type,
                    source = source,
                    logoType = if (value == null) LogoType.DEFAULT else logoType,
                    logoValue = value,
                    updateMinutes = updateMinutes,
                    userAgentMode = if (agentMode == UserAgentMode.CUSTOM && agentText.isBlank()) UserAgentMode.SOURCE else agentMode,
                    userAgent = agentText.trim().ifEmpty { null }.takeIf { agentMode == UserAgentMode.CUSTOM },
                    proxyType = proxyType,
                    proxyHost = proxyHost.trim().ifEmpty { null }.takeIf { proxyType != ProxyType.NONE },
                    proxyPort = if (proxyType == ProxyType.NONE) 0 else proxyPort.toIntOrNull() ?: 0,
                    proxyUser = proxyUser.trim().ifEmpty { null }.takeIf { proxyType != ProxyType.NONE },
                    proxyPass = proxyPass.ifEmpty { null }.takeIf { proxyType != ProxyType.NONE && proxyUser.isNotBlank() },
                  )
                )
              }
            },
            enabled = loaded && !saving,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
          ) {
            if (saving) {
              LoadingIndicator(Modifier.size(24.dp))
              Spacer(Modifier.width(12.dp))
            }
            Text(if (saving) "Importing…" else "Save")
          }
        }
      }
    },
  ) { padding ->
    Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
      Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        run {
          run {
            val nameError = errors.name.takeIf { submitted }
            OutlinedTextField(
              value = name,
              onValueChange = { name = it },
              label = { Text("Name") },
              singleLine = true,
              isError = nameError != null,
              supportingText = nameError?.let { { Text(it) } },
              modifier = Modifier.fillMaxWidth(),
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
              listOf(SourceType.URL to "M3U URL", SourceType.FILE to "M3U file").forEachIndexed { i, (value, label) ->
                SegmentedButton(
                  selected = type == value,
                  onClick = { type = value },
                  shape = SegmentedButtonDefaults.itemShape(i, 2),
                ) { Text(label) }
              }
            }
            val sourceError = errors.source.takeIf { submitted }
            if (type == SourceType.URL) {
              OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("Playlist URL") },
                singleLine = true,
                trailingIcon = {
                  IconButton(onClick = {
                    val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                    val text = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
                    if (!text.isNullOrBlank()) url = text.trim()
                  }) { Icon(painterResource(R.drawable.ic_paste), "Paste") }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                isError = sourceError != null,
                supportingText = sourceError?.let { { Text(it) } },
                modifier = Modifier.fillMaxWidth(),
              )
            } else {
              FilledTonalButton(
                onClick = { np.com.sunilpr.nil.data.ParentalLock.keepThroughNextStop(); picker.launch(arrayOf("*/*")) },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
              ) { Text(fileName.ifEmpty { "Choose file" }) }
              sourceError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
            UserAgentPicker(agentMode, agentText, { agentMode = it }, { agentText = it })
          }

          SectionTitle("Proxy")
          Text(
            "Send this provider's playlist download and channel streams through a proxy. Other providers are not affected.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            ProxyType.entries.forEachIndexed { i, value ->
              SegmentedButton(
                selected = proxyType == value,
                onClick = { proxyType = value },
                shape = SegmentedButtonDefaults.itemShape(i, ProxyType.entries.size),
              ) { Text(value.label, maxLines = 1) }
            }
          }
          if (proxyType != ProxyType.NONE) {
            val proxyError = errors.proxy.takeIf { submitted }
            OutlinedTextField(
              value = proxyHost,
              onValueChange = { proxyHost = it.trim() },
              label = { Text("Proxy address") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
              isError = proxyError != null,
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = proxyPort,
              onValueChange = { proxyPort = it.filter(Char::isDigit).take(5) },
              label = { Text("Port") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              isError = proxyError != null,
              supportingText = proxyError?.let { { Text(it) } },
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = proxyUser,
              onValueChange = { proxyUser = it.replace("\n", "") },
              label = { Text("Username (optional)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = proxyPass,
              onValueChange = { proxyPass = it.replace("\n", "") },
              label = { Text("Password (optional)") },
              singleLine = true,
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
              modifier = Modifier.fillMaxWidth(),
            )
          }

          SectionTitle("Logo")
          LogoPicker(
            type = logoType,
            builtIn = builtIn,
            url = logoUrl,
            onType = { logoType = it },
            onBuiltIn = { builtIn = it },
            onUrl = { logoUrl = it },
          )

          SectionTitle("Update")
          run {
            Text(
              "Download the playlist again in the background, so new channels appear without opening the provider. " +
                "Your favourites are kept.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer) {
              Column(Modifier.padding(vertical = 4.dp)) {
                UPDATE_PRESETS.forEach { (minutes, label) ->
                  UpdateOption(label, !customUpdate && updateMinutes == minutes) {
                    customUpdate = false
                    updateMinutes = minutes
                  }
                }
                UpdateOption("Custom", customUpdate) {
                  customUpdate = true
                  updateMinutes = customText.toIntOrNull()?.coerceAtLeast(UpdateWorker.MIN_MINUTES) ?: 0
                }
              }
            }
            if (customUpdate) {
              OutlinedTextField(
                value = customText,
                onValueChange = { text ->
                  customText = text.filter { it.isDigit() }.take(6)
                  updateMinutes = customText.toIntOrNull()?.coerceAtLeast(UpdateWorker.MIN_MINUTES) ?: 0
                },
                label = { Text("Minutes between updates") },
                supportingText = { Text("At least ${UpdateWorker.MIN_MINUTES} minutes. Android decides the exact time to save battery.") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SectionTitle(text: String) {
  Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun UserAgentPicker(
  mode: UserAgentMode,
  text: String,
  onMode: (UserAgentMode) -> Unit,
  onText: (String) -> Unit,
) {
  Text("User agent", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
  val options = listOf(UserAgentMode.SOURCE to "From source", UserAgentMode.DEFAULT to "Default", UserAgentMode.CUSTOM to "Custom")
  SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
    options.forEachIndexed { i, (value, label) ->
      SegmentedButton(
        selected = mode == value,
        onClick = { onMode(value) },
        shape = SegmentedButtonDefaults.itemShape(i, options.size),
      ) { Text(label, maxLines = 1) }
    }
  }
  Text(
    when (mode) {
      UserAgentMode.SOURCE -> "Use the user agent each channel asks for in the playlist."
      UserAgentMode.DEFAULT -> "Ignore the playlist's user agents and use the app's default."
      UserAgentMode.CUSTOM -> "Use your own user agent for the playlist download and every channel."
    },
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
  if (mode == UserAgentMode.CUSTOM) {
    OutlinedTextField(
      value = text,
      onValueChange = { onText(it.replace("\n", " ")) },
      label = { Text("Custom user agent") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
  }
}

@Composable
private fun UpdateOption(label: String, selected: Boolean, onClick: () -> Unit) {
  Row(
    Modifier
      .fillMaxWidth()
      .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
      .heightIn(min = 56.dp)
      .padding(horizontal = 16.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    RadioButton(selected = selected, onClick = null)
    Text(label, style = MaterialTheme.typography.bodyLarge)
  }
}

@Composable
private fun LogoPicker(
  type: LogoType,
  builtIn: String,
  url: String,
  onType: (LogoType) -> Unit,
  onBuiltIn: (String) -> Unit,
  onUrl: (String) -> Unit,
) {
  Box(Modifier.fillMaxWidth(), Alignment.Center) {
    ProviderLogo(
      type,
      when (type) {
        LogoType.DEFAULT -> null
        LogoType.BUILTIN -> builtIn
        LogoType.URL -> url.trim()
      },
      size = 96.dp,
    )
  }
  SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
    val options = listOf(LogoType.DEFAULT to "Default", LogoType.BUILTIN to "Icons", LogoType.URL to "Image URL")
    options.forEachIndexed { i, (value, label) ->
      SegmentedButton(
        selected = type == value,
        onClick = { onType(value) },
        shape = SegmentedButtonDefaults.itemShape(i, options.size),
      ) { Text(label) }
    }
  }
  when (type) {
    LogoType.DEFAULT -> Text(
      "The standard TV icon.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    LogoType.BUILTIN -> FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      builtInLogos.forEach { (key, icon) ->
        FilledIconToggleButton(checked = key == builtIn, onCheckedChange = { onBuiltIn(key) }) {
          Icon(painterResource(icon), key)
        }
      }
    }
    LogoType.URL -> OutlinedTextField(
      value = url,
      onValueChange = onUrl,
      label = { Text("Image URL") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
      modifier = Modifier.fillMaxWidth(),
    )
  }
}

private fun displayName(context: Context, uri: Uri): String =
  runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
      if (it.moveToFirst()) it.getString(0) else null
    }
  }.getOrNull() ?: uri.lastPathSegment.orEmpty()
