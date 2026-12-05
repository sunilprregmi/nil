package np.com.sunilpr.nil

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data object Home : NavKey
@Serializable data class EditProvider(val id: Long = 0) : NavKey
@Serializable data class Channels(val providerId: Long) : NavKey
@Serializable data class Player(val channelId: Long) : NavKey
@Serializable data object Search : NavKey
@Serializable data object Settings : NavKey
@Serializable data object Samples : NavKey
@Serializable data object SingleStream : NavKey
@Serializable data class SamplePlayer(val name: String, val url: String, val drmType: String? = null, val drmLicense: String? = null, val headers: Map<String, String> = emptyMap()) : NavKey
