package np.com.sunilpr.nil.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class SourceType { URL, FILE }
enum class LogoType { DEFAULT, BUILTIN, URL }
enum class UserAgentMode { SOURCE, DEFAULT, CUSTOM }

@Entity(tableName = "providers")
data class Provider(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sourceType: SourceType,
    val source: String,
    val logoType: LogoType = LogoType.DEFAULT,
    val logoValue: String? = null,
    val isFavourite: Boolean = false,

    val updateMinutes: Int = 0,
    val userAgentMode: UserAgentMode = UserAgentMode.SOURCE,
    val userAgent: String? = null,
    val proxyType: ProxyType = ProxyType.NONE,
    val proxyHost: String? = null,
    val proxyPort: Int = 0,
    val proxyUser: String? = null,
    val proxyPass: String? = null,
)

@Entity(
    tableName = "channels",
    foreignKeys = [ForeignKey(
        entity = Provider::class,
        parentColumns = ["id"],
        childColumns = ["providerId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("providerId", "group")],
)
data class Channel(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val providerId: Long,
    val name: String,
    val logoUrl: String? = null,
    val group: String = "Ungrouped",
    val streamUrl: String,
    val headers: Map<String, String> = emptyMap(),
    val drmType: String? = null,
    val drmLicense: String? = null,
    val drmHeaders: Map<String, String> = emptyMap(),
    val isFavourite: Boolean = false,
    @ColumnInfo(defaultValue = "") val altUrls: String = "",
) {
    val servers: List<String> get() = altUrls.split('\n').filter { it.isNotBlank() }.ifEmpty { listOf(streamUrl) }

    fun onServer(index: Int): Channel {
        val url = servers.getOrNull(index) ?: return this
        if (url == streamUrl || url.startsWith("#")) return this
        val sameType = serverType(url) == serverType(streamUrl)
        return copy(
            streamUrl = url,
            drmType = drmType.takeIf { sameType },
            drmLicense = drmLicense.takeIf { sameType },
            drmHeaders = if (sameType) drmHeaders else emptyMap(),
        )
    }
}

fun serverType(url: String): String {
    val path = url.substringBefore('?').lowercase()
    return when {
        path.endsWith(".mpd") -> "DASH"
        path.endsWith(".m3u8") -> "HLS"
        else -> "Stream"
    }
}

@Entity(
    tableName = "recents",
    primaryKeys = ["providerId", "name", "streamUrl"],
    foreignKeys = [ForeignKey(
        entity = Provider::class,
        parentColumns = ["id"],
        childColumns = ["providerId"],
        onDelete = ForeignKey.CASCADE,
    )],
)
data class Recent(
    val providerId: Long,
    val name: String,
    val streamUrl: String,
    val playedAt: Long,
)

data class FavouriteRef(val name: String, val streamUrl: String)

data class ProviderCount(val providerId: Long, val total: Int)

data class ChannelHit(
    val id: Long,
    val providerId: Long,
    val name: String,
    val logoUrl: String?,
    val streamUrl: String,
    val isFavourite: Boolean,
    val group: String,
)
