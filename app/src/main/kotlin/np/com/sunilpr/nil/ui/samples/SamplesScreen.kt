@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)

package np.com.sunilpr.nil.ui.samples

import np.com.sunilpr.nil.ui.reachableScroll
import np.com.sunilpr.nil.ui.ReachableTopBar
import android.app.Application
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.animateFloatAsState
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import np.com.sunilpr.nil.NilApp
import np.com.sunilpr.nil.R
import np.com.sunilpr.nil.data.Channel
import np.com.sunilpr.nil.data.Provider
import np.com.sunilpr.nil.data.SourceType
import np.com.sunilpr.nil.ui.ScrollingText
import np.com.sunilpr.nil.ui.settings.RoundIcon
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.net.URLEncoder

data class Sample(val name: String, val url: String, val drmType: String?, val drmLicense: String?)
data class SampleGroup(val name: String, val items: List<Sample>)

sealed interface SamplesState {
  data object Loading : SamplesState
  data class Ready(val groups: List<SampleGroup>) : SamplesState
  data object Failed : SamplesState
}

class SamplesViewModel(application: Application) : AndroidViewModel(application) {
  private val client = OkHttpClient()
  private val _state = MutableStateFlow<SamplesState>(SamplesState.Loading)
  val state = _state.asStateFlow()

  init { load() }

  fun load() {
    _state.value = SamplesState.Loading
    val url = getApplication<Application>().getString(R.string.samples_url)
    viewModelScope.launch {
      _state.value = try {
        val groups = withContext(Dispatchers.IO) {
          client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            parse(response.body.string())
          }
        }
        if (groups.isEmpty()) SamplesState.Failed else SamplesState.Ready(groups)
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        SamplesState.Failed
      }
    }
  }

  fun saveAsProvider(group: SampleGroup, onDone: (String) -> Unit) {
    val app = getApplication<Application>()
    viewModelScope.launch {
      val message = try {
        withContext(Dispatchers.IO) {
          val dir = File(app.filesDir, "samples").apply { mkdirs() }
          val file = File(dir, "${slug(group.name)}-${System.currentTimeMillis()}.m3u")
          file.writeText(playlist(group))
          val provider = Provider(name = group.name, sourceType = SourceType.FILE, source = Uri.fromFile(file).toString())
          val channels = group.items.map {
            Channel(
              providerId = 0,
              name = it.name,
              group = group.name,
              streamUrl = it.url,
              drmType = it.drmType,
              drmLicense = it.drmLicense,
            )
          }
          (app as NilApp).repository.save(provider, channels)
        }
        "Added \"${group.name}\" to your providers"
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        "Couldn't add this group"
      }
      onDone(message)
    }
  }

  private fun slug(name: String) =
    name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "group" }.take(40)

  private fun encode(value: String) = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

  private fun playlist(group: SampleGroup): String = buildString {
    val title = group.name.replace('"', '\'').replace('\n', ' ')
    append("#EXTM3U\n")
    group.items.forEach { sample ->
      append("#EXTINF:-1 group-title=\"").append(title).append("\",").append(sample.name.replace('\n', ' ').trim()).append('\n')
      append(sample.url.trim())
      val options = buildList {
        sample.drmType?.let { add("drmScheme=$it") }
        sample.drmLicense?.let { add("drmLicense=${encode(it)}") }
      }
      if (options.isNotEmpty()) append('|').append(options.joinToString("&"))
      append('\n')
    }
  }

  private fun parse(text: String): List<SampleGroup> {
    val array = JSONArray(text)
    val groups = mutableListOf<SampleGroup>()
    for (i in 0 until array.length()) {
      val group = array.optJSONObject(i) ?: continue
      val content = group.optJSONArray("content") ?: continue
      val items = mutableListOf<Sample>()
      for (j in 0 until content.length()) {
        val item = content.optJSONObject(j) ?: continue
        val link = item.optString("link")
        if (link.isBlank()) continue
        items += Sample(
          name = item.optString("name").ifBlank { link },
          url = link,
          drmType = item.optString("drmScheme").ifBlank { null },
          drmLicense = item.optString("drmLicense").ifBlank { null },
        )
      }
      if (items.isNotEmpty()) groups += SampleGroup(group.optString("name").ifBlank { "Samples" }, items)
    }
    return groups
  }
}

@Composable
fun SamplesScreen(onPlay: (Sample) -> Unit, bottomBar: @Composable () -> Unit) {
  val application = LocalContext.current.applicationContext as Application
  val viewModel = viewModel { SamplesViewModel(application) }
  val state by viewModel.state.collectAsStateWithLifecycle()
  var open by rememberSaveable { mutableStateOf<String?>(null) }

  val scroll = androidx.compose.material3.TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
  Scaffold(
    modifier = Modifier.reachableScroll(scroll),
    topBar = { ReachableTopBar("Samples", scroll, large = false) },
    bottomBar = bottomBar,
  ) { padding ->
    Column(Modifier.fillMaxSize().padding(padding)) {
      Box(Modifier.fillMaxWidth().weight(1f)) {
        when (val current = state) {
          SamplesState.Loading -> ContainedLoadingIndicator(Modifier.align(Alignment.Center))
          SamplesState.Failed -> Column(
            Modifier.align(Alignment.Center).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            Text("Couldn't load the samples. Check your connection.", style = MaterialTheme.typography.bodyLarge)
            Button(onClick = viewModel::load, shapes = ButtonDefaults.shapes()) { Text("Retry") }
          }
          is SamplesState.Ready -> {
            val shown = remember(current.groups) { current.groups.map { it to it.items } }
            if (shown.isEmpty()) {
              Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) { Text("No matches") }
            } else {
              LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                itemsIndexed(shown) { _, (group, streams) ->
                  GroupCard(
                    group = group,
                    streams = streams,
                    expanded = open == group.name,
                    onToggle = { open = if (open == group.name) null else group.name },
                    onPlay = onPlay,
                    onSave = {
                      viewModel.saveAsProvider(group) { message ->
                        Toast.makeText(application, message, Toast.LENGTH_LONG).show()
                      }
                    },
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun GroupCard(
  group: SampleGroup,
  streams: List<Sample>,
  expanded: Boolean,
  onToggle: () -> Unit,
  onPlay: (Sample) -> Unit,
  onSave: () -> Unit,
) {
  var menu by remember(group.name) { mutableStateOf(false) }
  val angle by animateFloatAsState(if (expanded) 180f else 0f, label = "expand")
  Box {
    Surface(
      shape = RoundedCornerShape(28.dp),
      color = MaterialTheme.colorScheme.surfaceContainer,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column {
        Row(
          Modifier
            .fillMaxWidth()
            .combinedClickable(
              onClick = onToggle,
              onLongClickLabel = "Add to providers",
              onLongClick = { menu = true },
            )
            .padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          RoundIcon(R.drawable.ic_samples, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
          Column(Modifier.weight(1f)) {
            ScrollingText(group.name, style = MaterialTheme.typography.titleMedium)
            Text(
              if (streams.size == 1) "1 stream" else "${streams.size} streams",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Icon(
            painterResource(R.drawable.ic_expand),
            if (expanded) "Collapse" else "Expand",
            Modifier.rotate(angle),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        AnimatedVisibility(visible = expanded) {
          Column(Modifier.padding(bottom = 8.dp)) {
            streams.forEach { sample -> StreamRow(sample) { onPlay(sample) } }
          }
        }
      }
    }
    DropdownMenuPopup(expanded = menu, onDismissRequest = { menu = false }) {
      DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
        DropdownMenuItem(
          text = { Text("Add to providers") },
          onClick = { menu = false; onSave() },
          shape = MenuDefaults.itemShape(0, 1).shape,
          leadingIcon = { Icon(painterResource(R.drawable.ic_add), null) },
        )
      }
    }
  }
}

@Composable
private fun StreamRow(sample: Sample, onClick: () -> Unit) {
  Row(
    Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(start = 24.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Icon(painterResource(R.drawable.ic_play), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
    ScrollingText(sample.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    sample.drmType?.let { ProtectedChip(drmLabel(it)) }
  }
}

@Composable
private fun ProtectedChip(label: String) {
  Surface(
    shape = CircleShape,
    color = MaterialTheme.colorScheme.tertiaryContainer,
    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
  ) {
    Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
  }
}

private fun drmLabel(type: String): String = when (type.lowercase()) {
  "widevine" -> "Widevine"
  "clearkey" -> "ClearKey"
  "playready" -> "PlayReady"
  else -> type.replaceFirstChar { it.uppercase() }
}
