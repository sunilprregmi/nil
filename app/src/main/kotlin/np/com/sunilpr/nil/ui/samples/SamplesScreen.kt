@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui.samples

import np.com.sunilpr.nil.ui.reachableScroll
import np.com.sunilpr.nil.ui.ReachableTopBar
import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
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
import np.com.sunilpr.nil.R
import np.com.sunilpr.nil.ui.ScrollingText
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray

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
    Box(Modifier.fillMaxSize().padding(padding)) {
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
        is SamplesState.Ready -> LazyColumn(
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(current.groups) { group ->
            val expanded = open == group.name
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer) {
              Column {
                ListItem(
                  supportingContent = { Text("${group.items.size} streams") },
                  leadingContent = { Icon(painterResource(R.drawable.ic_samples), null) },
                  colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                  modifier = Modifier.clickable { open = if (expanded) null else group.name },
                ) { ScrollingText(group.name, style = MaterialTheme.typography.titleMedium) }
                if (expanded) {
                  group.items.forEach { sample ->
                    ListItem(
                      supportingContent = sample.drmType?.let { { Text("Protected: $it") } },
                      leadingContent = { Icon(painterResource(R.drawable.ic_play), null) },
                      colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                      modifier = Modifier.clickable { onPlay(sample) },
                    ) { ScrollingText(sample.name) }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
