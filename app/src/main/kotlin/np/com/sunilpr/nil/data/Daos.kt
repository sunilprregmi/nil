package np.com.sunilpr.nil.data

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProviderDao {
    @Query("SELECT * FROM providers ORDER BY isFavourite DESC, name COLLATE NOCASE")
    fun observeAll(): Flow<List<Provider>>

    @Query("SELECT * FROM providers ORDER BY id")
    suspend fun all(): List<Provider>

    @Query("SELECT * FROM providers WHERE id = :id")
    suspend fun get(id: Long): Provider?

    @Query("UPDATE providers SET isFavourite = :favourite WHERE id = :id")
    suspend fun setFavourite(id: Long, favourite: Boolean)

    @Insert
    suspend fun insert(provider: Provider): Long

    @Update
    suspend fun update(provider: Provider)

    @Delete
    suspend fun delete(provider: Provider)
}

@Dao
interface ChannelDao {
    @Query(
        """SELECT * FROM channels WHERE providerId = :providerId
        AND (:group IS NULL OR `group` = :group)
        AND name LIKE '%' || :search || '%' ESCAPE '\'
        AND (:favouritesOnly = 0 OR isFavourite = 1)
        AND (:merge = 0 OR id IN (
            SELECT MIN(id) FROM channels
            WHERE providerId = :providerId AND (:group IS NULL OR `group` = :group)
            GROUP BY name, streamUrl
        ))
        ORDER BY CASE WHEN :byGroup = 1 THEN `group` ELSE '' END, id"""
    )
    fun page(providerId: Long, group: String?, search: String, favouritesOnly: Boolean, merge: Boolean, byGroup: Boolean): PagingSource<Int, Channel>

    @Query(
        """SELECT c.* FROM channels c
        JOIN recents r ON r.providerId = c.providerId AND r.name = c.name AND r.streamUrl = c.streamUrl
        WHERE c.providerId = :providerId
        AND c.name LIKE '%' || :search || '%' ESCAPE '\'
        AND c.id IN (SELECT MIN(id) FROM channels WHERE providerId = :providerId GROUP BY name, streamUrl)
        ORDER BY r.playedAt DESC"""
    )
    fun recentPage(providerId: Long, search: String): PagingSource<Int, Channel>

    @Query(
        """SELECT c.id, c.providerId, c.name, c.logoUrl, c.streamUrl, c.isFavourite, c.`group` FROM channels c
        JOIN recents r ON r.providerId = c.providerId AND r.name = c.name AND r.streamUrl = c.streamUrl
        WHERE c.providerId = :providerId
        AND c.id IN (SELECT MIN(id) FROM channels WHERE providerId = :providerId GROUP BY name, streamUrl)
        ORDER BY r.playedAt DESC"""
    )
    fun observeRecentChannels(providerId: Long): Flow<List<ChannelHit>>

    @Query(
        """SELECT c.id, c.providerId, c.name, c.logoUrl, c.streamUrl, c.isFavourite, c.`group` FROM channels c
        JOIN recents r ON r.providerId = c.providerId AND r.name = c.name AND r.streamUrl = c.streamUrl
        WHERE c.id IN (SELECT MIN(id) FROM channels GROUP BY providerId, name, streamUrl)
        ORDER BY r.playedAt DESC LIMIT :limit"""
    )
    fun observeRecentAll(limit: Int): Flow<List<ChannelHit>>

    @Query("SELECT id, providerId, name, logoUrl, streamUrl, isFavourite, `group` FROM channels WHERE isFavourite = 1 ORDER BY name COLLATE NOCASE LIMIT :limit")
    fun observeFavouriteHits(limit: Int): Flow<List<ChannelHit>>

    @Query("SELECT EXISTS(SELECT 1 FROM recents WHERE providerId = :providerId)")
    fun observeHasRecents(providerId: Long): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecent(recent: Recent)

    @Query(
        """DELETE FROM recents WHERE providerId = :providerId AND playedAt NOT IN
        (SELECT playedAt FROM recents WHERE providerId = :providerId ORDER BY playedAt DESC LIMIT :keep)"""
    )
    suspend fun trimRecents(providerId: Long, keep: Int)

    @Query("DELETE FROM recents")
    suspend fun clearRecents()

    @Query("SELECT DISTINCT `group` FROM channels WHERE providerId = :providerId ORDER BY `group`")
    fun observeGroups(providerId: Long): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM channels WHERE providerId = :providerId AND isFavourite = 1)")
    fun observeHasFavourites(providerId: Long): Flow<Boolean>

    @Query("SELECT id, providerId, name, logoUrl, streamUrl, isFavourite, `group` FROM channels ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<ChannelHit>>

    @Query(
        """SELECT id, providerId, name, logoUrl, streamUrl, isFavourite, `group` FROM channels
        WHERE providerId = :providerId AND (:group IS NULL OR `group` = :group) ORDER BY id"""
    )
    fun observeProviderChannels(providerId: Long, group: String?): Flow<List<ChannelHit>>

    @Query(
        """SELECT providerId,
        CASE WHEN :merge THEN COUNT(DISTINCT name || '\n' || streamUrl) ELSE COUNT(*) END AS total
        FROM channels GROUP BY providerId"""
    )
    fun observeCounts(merge: Boolean): Flow<List<ProviderCount>>

    @Query("SELECT * FROM channels WHERE id = :id")
    suspend fun get(id: Long): Channel?

    @Query(
        """SELECT id FROM channels WHERE providerId = :providerId AND `group` = :group
        ORDER BY (id <= :id), id LIMIT 1"""
    )
    suspend fun nextId(providerId: Long, group: String, id: Long): Long?

    @Query(
        """SELECT id FROM channels WHERE providerId = :providerId AND `group` = :group
        ORDER BY (id >= :id), id DESC LIMIT 1"""
    )
    suspend fun previousId(providerId: Long, group: String, id: Long): Long?

    @Query("SELECT DISTINCT name, streamUrl FROM channels WHERE providerId = :providerId AND isFavourite = 1")
    suspend fun favourites(providerId: Long): List<FavouriteRef>

    @Query("SELECT streamUrl FROM channels WHERE providerId = :providerId AND isFavourite = 1")
    suspend fun favouriteUrls(providerId: Long): List<String>

    @Query("UPDATE channels SET isFavourite = :favourite WHERE providerId = :providerId AND name = :name AND streamUrl = :streamUrl")
    suspend fun setFavourite(providerId: Long, name: String, streamUrl: String, favourite: Boolean)

    @Query("DELETE FROM channels WHERE providerId = :providerId")
    suspend fun deleteForProvider(providerId: Long)

    @Insert
    suspend fun insertAll(channels: List<Channel>)
}
