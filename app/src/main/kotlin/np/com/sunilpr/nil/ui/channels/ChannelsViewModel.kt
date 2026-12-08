@file:OptIn(ExperimentalCoroutinesApi::class)

package np.com.sunilpr.nil.ui.channels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.cachedIn
import androidx.paging.filter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import np.com.sunilpr.nil.NilApp
import np.com.sunilpr.nil.data.Channel
import np.com.sunilpr.nil.data.ParentalLock
import np.com.sunilpr.nil.data.PlaylistLoader
import np.com.sunilpr.nil.data.Provider
import np.com.sunilpr.nil.data.hiddenGroups
import np.com.sunilpr.nil.data.listOptions
import np.com.sunilpr.nil.data.lockState
import np.com.sunilpr.nil.data.mergeDuplicates
import np.com.sunilpr.nil.data.playbackOptions
import np.com.sunilpr.nil.data.restrictedGroups

private data class Quad(val filters: Filters, val merged: Boolean, val hide: Set<String>, val noUrl: Boolean)

data class Filters(val group: String? = null, val search: String = "", val favouritesOnly: Boolean = false, val recentOnly: Boolean = false)

class ChannelsViewModel(application: Application, private val providerId: Long) : AndroidViewModel(application) {
  private val repository = (application as NilApp).repository

  private val _filters = MutableStateFlow(Filters())
  val filters = _filters.asStateFlow()
  private val merge = application.mergeDuplicates()
  private val restricted = application.restrictedGroups()
  private val hideNoUrl = application.listOptions().map { it.hideNoUrl }.distinctUntilChanged()
  val channels = combine(_filters, merge, restricted, hideNoUrl) { filters, merged, hide, noUrl -> Quad(filters, merged, hide, noUrl) }
    .distinctUntilChanged()
    .flatMapLatest { q ->
      val f = q.filters
      val pages = if (f.recentOnly) repository.recentPages(providerId, f.search.trim())
      else repository.channelPages(providerId, f.group, f.search.trim(), f.favouritesOnly, q.merged)
      if (q.hide.isEmpty() && !q.noUrl) pages
      else pages.map { data ->
        data.filter { c -> (!q.noUrl || c.streamUrl.isNotBlank()) && ParentalLock.key(providerId, c.group) !in q.hide }
      }
    }
    .cachedIn(viewModelScope)

  val allGroups = combine(repository.observeGroups(providerId), merge) { groups, merged ->
    if (merged) groups.filterNot { it.equals("All", ignoreCase = true) } else groups
  }

  val groups = combine(allGroups, application.hiddenGroups()) { groups, hidden ->
    groups.filterNot { ParentalLock.key(providerId, it) in hidden }
  }

  val lockState = application.lockState()

  val hasFavourites = repository.observeHasFavourites(providerId)

  val hasRecents = combine(repository.observeHasRecents(providerId), application.playbackOptions()) { any, options ->
    any && options.keepRecent
  }.distinctUntilChanged()

  private val _provider = MutableStateFlow<Provider?>(null)
  val provider = _provider.asStateFlow()
  private val _refreshing = MutableStateFlow(false)
  val refreshing = _refreshing.asStateFlow()
  private val _error = MutableStateFlow<String?>(null)
  val error = _error.asStateFlow()

  init {
    viewModelScope.launch {
      _provider.value = repository.getProvider(providerId)
      if (!application.listOptions().first().playlistCache) refresh()
    }
  }

  fun setGroup(group: String?) = _filters.update { it.copy(group = group, favouritesOnly = false, recentOnly = false) }
  fun setSearch(search: String) = _filters.update { it.copy(search = search) }
  fun showFavourites() = _filters.update { it.copy(group = null, favouritesOnly = true, recentOnly = false) }
  fun showRecent() = _filters.update { it.copy(group = null, favouritesOnly = false, recentOnly = true) }
  fun errorShown() { _error.value = null }

  fun toggleFavourite(channel: Channel) {
    viewModelScope.launch { repository.setFavourite(channel, !channel.isFavourite) }
  }

  fun refresh() {
    val current = _provider.value ?: return
    if (_refreshing.value) return
    _refreshing.value = true
    viewModelScope.launch {
      try {
        repository.save(current, PlaylistLoader.load(getApplication<Application>(), current))
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _error.value = PlaylistLoader.errorMessage(e, current.sourceType)
      } finally {
        _refreshing.value = false
      }
    }
  }
}
