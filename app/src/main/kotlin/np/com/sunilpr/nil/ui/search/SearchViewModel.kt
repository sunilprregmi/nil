package np.com.sunilpr.nil.ui.search

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import np.com.sunilpr.nil.NilApp
import np.com.sunilpr.nil.data.ChannelHit
import np.com.sunilpr.nil.data.ParentalLock
import np.com.sunilpr.nil.data.listOptions
import np.com.sunilpr.nil.data.mergeDuplicates
import np.com.sunilpr.nil.data.restrictedGroups
import np.com.sunilpr.nil.search.FuzzySearch

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SearchViewModel(application: Application) : AndroidViewModel(application) {
  private val repository = (application as NilApp).repository
  private val seed = System.nanoTime()
  private val _query = MutableStateFlow("")
  val query = _query.asStateFlow()

  private val all = combine(repository.observeAllChannels(), application.mergeDuplicates(), application.restrictedGroups(), application.listOptions().map { it.hideNoUrl }) { channels, merge, hide, noUrl ->
    val playable = if (noUrl) channels.filter { it.streamUrl.isNotBlank() } else channels
    val visible = if (hide.isEmpty()) playable else playable.filter { ParentalLock.key(it.providerId, it.group) !in hide }
    if (merge) visible.distinctBy { it.name.trim().lowercase() to it.streamUrl.trim() } else visible
  }

  val results = combine(all, _query) { channels, query -> channels to query.trim() }

    .mapLatest { (channels, query) -> if (query.isEmpty()) channels.shuffled(kotlin.random.Random(seed)).take(20) else rank(channels, query) }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  private suspend fun rank(channels: List<ChannelHit>, query: String): List<ChannelHit> {
    val scored = ArrayList<Pair<ChannelHit, Int>>()
    channels.forEachIndexed { index, channel ->
      if (index % 500 == 0) currentCoroutineContext().ensureActive()
      FuzzySearch.score(query, channel.name)?.let { scored += channel to it }
    }
    return scored.sortedByDescending { it.second }.map { it.first }
  }

  fun setQuery(value: String) { _query.value = value }

  fun toggleFavourite(channel: ChannelHit) {
    viewModelScope.launch { repository.setFavourite(channel, !channel.isFavourite) }
  }
}
