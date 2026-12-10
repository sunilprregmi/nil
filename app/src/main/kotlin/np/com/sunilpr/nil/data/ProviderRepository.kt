package np.com.sunilpr.nil.data

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.room.withTransaction

class ProviderRepository(private val db: AppDatabase) {
    private val providers = db.providerDao()
    private val channels = db.channelDao()

    companion object { const val MAX_RECENTS = 50 }

    fun observeProviders() = providers.observeAll()
    suspend fun allProviders() = providers.all()
    suspend fun favourites(providerId: Long) = channels.favourites(providerId)
    suspend fun restoreFavourites(providerId: Long, refs: List<FavouriteRef>) =
        refs.forEach { channels.setFavourite(providerId, it.name, it.streamUrl, true) }
    suspend fun getProvider(id: Long) = providers.get(id)
    suspend fun setProviderFavourite(provider: Provider, favourite: Boolean) = providers.setFavourite(provider.id, favourite)
    suspend fun deleteProvider(provider: Provider) = providers.delete(provider)

    suspend fun save(provider: Provider, newChannels: List<Channel>): Long = db.withTransaction {
        val id = if (provider.id == 0L) {
            providers.insert(provider)
        } else {
            providers.update(provider)
            provider.id
        }
        val favourites = channels.favouriteUrls(id).toSet()
        channels.deleteForProvider(id)
        channels.insertAll(newChannels.map {
            it.copy(id = 0, providerId = id, isFavourite = it.streamUrl in favourites)
        })
        id
    }

    suspend fun updateProvider(provider: Provider) = providers.update(provider)

    fun channelPages(providerId: Long, group: String?, search: String, favouritesOnly: Boolean, merge: Boolean, byGroup: Boolean = false) =
        Pager(PagingConfig(pageSize = 50)) {
            channels.page(providerId, group, search.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_"), favouritesOnly, merge, byGroup)
        }.flow

    fun recentPages(providerId: Long, search: String) =
        Pager(PagingConfig(pageSize = 50)) {
            channels.recentPage(providerId, search.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_"))
        }.flow
    fun observeRecentChannels(providerId: Long) = channels.observeRecentChannels(providerId)
    fun observeHasRecents(providerId: Long) = channels.observeHasRecents(providerId)
    fun observeRecentAll(limit: Int) = channels.observeRecentAll(limit)
    fun observeFavouriteHits(limit: Int) = channels.observeFavouriteHits(limit)
    suspend fun recordPlayed(channel: Channel) = db.withTransaction {
        channels.upsertRecent(Recent(channel.providerId, channel.name, channel.streamUrl, System.currentTimeMillis()))
        channels.trimRecents(channel.providerId, MAX_RECENTS)
    }
    suspend fun clearRecents() = channels.clearRecents()

    fun observeCounts(merge: Boolean) = channels.observeCounts(merge)
    fun observeGroups(providerId: Long) = channels.observeGroups(providerId)
    fun observeHasFavourites(providerId: Long) = channels.observeHasFavourites(providerId)
    fun observeProviderChannels(providerId: Long, group: String?) = channels.observeProviderChannels(providerId, group)
    fun observeAllChannels() = channels.observeAll()
    suspend fun setFavourite(hit: ChannelHit, favourite: Boolean) =
        channels.setFavourite(hit.providerId, hit.name, hit.streamUrl, favourite)
    suspend fun getChannel(id: Long) = channels.get(id)
    suspend fun nextChannelId(c: Channel) = channels.nextId(c.providerId, c.group, c.id)
    suspend fun previousChannelId(c: Channel) = channels.previousId(c.providerId, c.group, c.id)

    suspend fun setFavourite(channel: Channel, favourite: Boolean) =
        channels.setFavourite(channel.providerId, channel.name, channel.streamUrl, favourite)
}
