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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import np.com.sunilpr.nil.NilApp
import np.com.sunilpr.nil.data.AdultFilter
import np.com.sunilpr.nil.data.ChannelHit
import np.com.sunilpr.nil.data.ParentalLock
import np.com.sunilpr.nil.data.addRecentSearch
import np.com.sunilpr.nil.data.clearRecentSearches
import np.com.sunilpr.nil.data.listOptions
import np.com.sunilpr.nil.data.mergeDuplicates
import np.com.sunilpr.nil.data.playbackOptions
import np.com.sunilpr.nil.data.recentSearches
import np.com.sunilpr.nil.data.restrictedGroups
import np.com.sunilpr.nil.search.FuzzySearch

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SearchViewModel(application: Application) : AndroidViewModel(application) {
  private val repository = (application as NilApp).repository
  private val restricted = application.restrictedGroups()
  private val _query = MutableStateFlow("")
  val query = _query.asStateFlow()
  private val _provider = MutableStateFlow<Long?>(null)
  val provider = _provider.asStateFlow()

  private val showAdult = application.listOptions().map { it.showAdult }.distinctUntilChanged()

  private val all = combine(repository.observeAllChannels(), application.mergeDuplicates(), restricted, application.listOptions().map { it.hideNoUrl }, showAdult) { channels, merge, hide, noUrl, adult ->
    val allowed = if (adult) channels else channels.filterNot { AdultFilter.isAdult(it.group, it.name) }
    val playable = if (noUrl) allowed.filter { it.streamUrl.isNotBlank() } else allowed
    val visible = if (hide.isEmpty()) playable else playable.filter { ParentalLock.key(it.providerId, it.group) !in hide }
    if (merge) visible.distinctBy { it.name.trim().lowercase() to it.streamUrl.trim() } else visible
  }

  val results = combine(all, _query, _provider) { channels, query, provider -> Triple(channels, query.trim(), provider) }
    .mapLatest { (channels, query, provider) ->
      if (query.isEmpty()) emptyList<ChannelHit>()
      else rank(if (provider == null) channels else channels.filter { it.providerId == provider }, query)
    }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  val recentSearches = application.recentSearches()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList<String>())

  private val keepRecent = application.playbackOptions().map { it.keepRecent }.distinctUntilChanged()

  val continueWatching = combine(repository.observeRecentAll(40), keepRecent, restricted, showAdult) { list, keep, hide, adult ->
    if (!keep) emptyList<ChannelHit>()
    else list.filter { ParentalLock.key(it.providerId, it.group) !in hide && (adult || !AdultFilter.isAdult(it.group, it.name)) }.take(10)
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList<ChannelHit>())

  val favourites = combine(repository.observeFavouriteHits(80), restricted, showAdult) { list, hide, adult ->
    list
      .filter { ParentalLock.key(it.providerId, it.group) !in hide && (adult || !AdultFilter.isAdult(it.group, it.name)) }
      .distinctBy { it.name.trim().lowercase() to it.streamUrl.trim() }
      .take(30)
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList<ChannelHit>())

  private suspend fun rank(channels: List<ChannelHit>, query: String): List<ChannelHit> {
    val scored = ArrayList<Pair<ChannelHit, Int>>()
    channels.forEachIndexed { index, channel ->
      if (index % 500 == 0) currentCoroutineContext().ensureActive()
      FuzzySearch.score(query, channel.name)?.let { scored += channel to it }
    }
    return scored.sortedByDescending { it.second }.map { it.first }
  }

  fun setQuery(value: String) {
    _query.value = value
    if (value.isBlank()) _provider.value = null
  }

  fun setProvider(id: Long?) {
    _provider.value = id
  }

  fun commit() {
    val value = _query.value
    viewModelScope.launch { getApplication<Application>().addRecentSearch(value) }
  }

  fun clearRecentSearches() {
    viewModelScope.launch { getApplication<Application>().clearRecentSearches() }
  }

  fun toggleFavourite(channel: ChannelHit) {
    viewModelScope.launch { repository.setFavourite(channel, !channel.isFavourite) }
  }
}
