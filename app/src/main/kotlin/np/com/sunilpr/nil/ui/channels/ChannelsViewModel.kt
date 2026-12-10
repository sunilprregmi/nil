@file:OptIn(ExperimentalCoroutinesApi::class)

package np.com.sunilpr.nil.ui.channels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.filter
import androidx.paging.insertSeparators
import androidx.paging.map
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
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
import np.com.sunilpr.nil.data.AdultFilter
import np.com.sunilpr.nil.data.ParentalLock
import np.com.sunilpr.nil.data.PlaylistLoader
import np.com.sunilpr.nil.data.Provider
import np.com.sunilpr.nil.data.channelSortByGroup
import np.com.sunilpr.nil.data.hiddenGroups
import np.com.sunilpr.nil.data.listOptions
import np.com.sunilpr.nil.data.lockState
import np.com.sunilpr.nil.data.mergeDuplicates
import np.com.sunilpr.nil.data.playbackOptions
import np.com.sunilpr.nil.data.restrictedGroups

private data class Params(val filters: Filters, val merged: Boolean, val hide: Set<String>, val noUrl: Boolean, val showAdult: Boolean, val byGroup: Boolean)

sealed interface ChannelRow {
  val key: String
  data class Header(val group: String) : ChannelRow {
    override val key: String get() = "h:$group"
  }
  data class Item(val channel: Channel) : ChannelRow {
    override val key: String get() = "c:${channel.id}"
  }
}

data class Filters(val group: String? = null, val search: String = "", val favouritesOnly: Boolean = false, val recentOnly: Boolean = false)

class ChannelsViewModel(application: Application, private val providerId: Long) : AndroidViewModel(application) {
  private val repository = (application as NilApp).repository

  private val _filters = MutableStateFlow(Filters())
  val filters = _filters.asStateFlow()
  private val merge = application.mergeDuplicates()
  private val restricted = application.restrictedGroups()
  private val hideNoUrl = application.listOptions().map { it.hideNoUrl to it.showAdult }.distinctUntilChanged()
  private val sortByGroup = application.channelSortByGroup()
  val rows: Flow<PagingData<ChannelRow>> = combine(_filters, merge, restricted, hideNoUrl, sortByGroup) { filters, merged, hide, flags, byGroup ->
    Params(filters, merged, hide, flags.first, flags.second, byGroup)
  }
    .distinctUntilChanged()
    .flatMapLatest { q ->
      val f = q.filters
      val sorted = q.byGroup && !f.recentOnly
      val pages = if (f.recentOnly) repository.recentPages(providerId, f.search.trim())
      else repository.channelPages(providerId, f.group, f.search.trim(), f.favouritesOnly, q.merged, sorted)
      val headers = sorted && f.group == null
      pages.map { data ->
        val visible = if (q.hide.isEmpty() && !q.noUrl && q.showAdult) data
        else data.filter { c -> (!q.noUrl || c.streamUrl.isNotBlank()) && (q.showAdult || !AdultFilter.isAdult(c.group, c.name)) && ParentalLock.key(providerId, c.group) !in q.hide }
        val items = visible.map<Channel, ChannelRow> { ChannelRow.Item(it) }
        if (headers) {
          items.insertSeparators<ChannelRow, ChannelRow> { before, after ->
            val next = (after as? ChannelRow.Item)?.channel
            val previous = (before as? ChannelRow.Item)?.channel
            if (next != null && next.group != previous?.group) ChannelRow.Header(next.group) else null
          }
        } else items
      }
    }
    .cachedIn(viewModelScope)

  val allGroups = combine(repository.observeGroups(providerId), merge) { groups, merged ->
    if (merged) groups.filterNot { it.equals("All", ignoreCase = true) } else groups
  }

  val groups = combine(allGroups, application.hiddenGroups(), application.listOptions().map { it.showAdult }.distinctUntilChanged()) { groups, hidden, showAdult ->
    groups.filterNot { ParentalLock.key(providerId, it) in hidden || (!showAdult && AdultFilter.isAdultText(it)) }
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
