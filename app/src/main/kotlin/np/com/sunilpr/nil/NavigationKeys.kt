package np.com.sunilpr.nil

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data object Home : NavKey
@Serializable data class EditProvider(
  val id: Long = 0,
  val url: String = "",
  val name: String = "",
  val logo: String = "",
  val file: String = "",
  val fileName: String = "",
) : NavKey
@Serializable data class Channels(val providerId: Long) : NavKey
@Serializable data class Player(val channelId: Long, val server: Int = 0) : NavKey
@Serializable data object Search : NavKey
@Serializable data object Settings : NavKey
@Serializable data class SettingsPage(val section: String) : NavKey
@Serializable data class InfoScreen(val page: String) : NavKey
@Serializable data object Samples : NavKey
@Serializable data object SingleStream : NavKey
@Serializable data class SamplePlayer(val name: String, val url: String, val drmType: String? = null, val drmLicense: String? = null, val headers: Map<String, String> = emptyMap(), val group: String = "Samples", val proxyType: String? = null, val proxyHost: String? = null, val proxyPort: Int = 0, val proxyUser: String? = null, val proxyPass: String? = null, val drmHeaders: Map<String, String> = emptyMap()) : NavKey
