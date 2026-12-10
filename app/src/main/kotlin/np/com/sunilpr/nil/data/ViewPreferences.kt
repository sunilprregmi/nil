package np.com.sunilpr.nil.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("settings")
private val gridKey = booleanPreferencesKey("home_grid")
private val mergeKey = booleanPreferencesKey("merge_duplicates")

fun Context.homeGrid() = dataStore.data.map { it[gridKey] ?: true }

suspend fun Context.setHomeGrid(grid: Boolean) {
  dataStore.edit { it[gridKey] = grid }
}

fun Context.mergeDuplicates() = dataStore.data.map { it[mergeKey] ?: true }

suspend fun Context.setMergeDuplicates(merge: Boolean) {
  dataStore.edit { it[mergeKey] = merge }
}

private val channelGridKey = booleanPreferencesKey("channels_grid")

fun Context.channelGrid() = dataStore.data.map { it[channelGridKey] ?: false }

suspend fun Context.setChannelGrid(grid: Boolean) {
  dataStore.edit { it[channelGridKey] = grid }
}

private val channelSortKey = booleanPreferencesKey("channels_sort_group")

fun Context.channelSortByGroup() = dataStore.data.map { it[channelSortKey] ?: false }

suspend fun Context.setChannelSortByGroup(byGroup: Boolean) {
  dataStore.edit { it[channelSortKey] = byGroup }
}

private val recentSearchesKey = stringPreferencesKey("recent_searches")

fun Context.recentSearches() = dataStore.data.map { prefs ->
  prefs[recentSearchesKey].orEmpty().split('\n').filter { it.isNotBlank() }
}

suspend fun Context.addRecentSearch(query: String) {
  val clean = query.trim().replace('\n', ' ')
  if (clean.length < 2) return
  dataStore.edit { prefs ->
    val others = prefs[recentSearchesKey].orEmpty().split('\n').filter { it.isNotBlank() && !it.equals(clean, ignoreCase = true) }
    prefs[recentSearchesKey] = (listOf(clean) + others).take(10).joinToString("\n")
  }
}

suspend fun Context.clearRecentSearches() {
  dataStore.edit { it.remove(recentSearchesKey) }
}

private val tunnelingKey = booleanPreferencesKey("tunneled_playback")

fun Context.tunneledPlayback() = dataStore.data.map { it[tunnelingKey] ?: false }

suspend fun Context.setTunneledPlayback(enabled: Boolean) {
  dataStore.edit { it[tunnelingKey] = enabled }
}

private val phoneDolbyKey = booleanPreferencesKey("phone_dolby_decoder")

fun Context.phoneDolbyDecoder() = dataStore.data.map { it[phoneDolbyKey] ?: false }

suspend fun Context.setPhoneDolbyDecoder(enabled: Boolean) {
  dataStore.edit { it[phoneDolbyKey] = enabled }
}

private val themeKey = stringPreferencesKey("theme")
private val aspectKey = stringPreferencesKey("aspect_ratio")
private val startPageKey = stringPreferencesKey("start_page")
private val lastProviderKey = longPreferencesKey("last_provider")

fun Context.themeMode() = dataStore.data.map { prefs ->
  ThemeMode.entries.firstOrNull { it.name == prefs[themeKey] } ?: ThemeMode.SYSTEM
}

suspend fun Context.setThemeMode(mode: ThemeMode) {
  dataStore.edit { it[themeKey] = mode.name }
}

fun Context.aspectMode() = dataStore.data.map { prefs ->
  AspectMode.entries.firstOrNull { it.name == prefs[aspectKey] } ?: AspectMode.RATIO_16_9
}

suspend fun Context.setAspectMode(mode: AspectMode) {
  dataStore.edit { it[aspectKey] = mode.name }
}

fun Context.startPage() = dataStore.data.map { prefs ->
  StartPage.entries.firstOrNull { it.name == prefs[startPageKey] } ?: StartPage.HOME
}

suspend fun Context.setStartPage(page: StartPage) {
  dataStore.edit { it[startPageKey] = page.name }
}

fun Context.lastProvider() = dataStore.data.map { it[lastProviderKey] }

suspend fun Context.setLastProvider(id: Long) {
  dataStore.edit { it[lastProviderKey] = id }
}

enum class OrientationLock(val label: String) {
  NONE("Auto"),
  PORTRAIT("Portrait"),
  LANDSCAPE("Landscape"),
  REVERSE_PORTRAIT("Reverse portrait"),
  REVERSE_LANDSCAPE("Reverse landscape"),
}

private val orientationLockKey = stringPreferencesKey("player_orientation_lock")

private val oldAlwaysLandscapeKey = booleanPreferencesKey("always_landscape")

fun Context.orientationLock() = dataStore.data.map { prefs ->
  if (prefs[oldAlwaysLandscapeKey] == true) OrientationLock.LANDSCAPE
  else OrientationLock.entries.firstOrNull { it.name == prefs[orientationLockKey] } ?: OrientationLock.NONE
}

suspend fun Context.setOrientationLock(lock: OrientationLock) {
  dataStore.edit {
    it[orientationLockKey] = lock.name
    it.remove(oldAlwaysLandscapeKey)
  }
}

enum class DecoderMode(val label: String) { SW("App decoder"), HW("Prefer device decoders"), HW_PLUS("Device decoder only") }

private val decoderModeKey = stringPreferencesKey("decoder_mode")

fun Context.decoderMode() = dataStore.data.map { prefs ->
  DecoderMode.entries.firstOrNull { it.name == prefs[decoderModeKey] } ?: DecoderMode.HW
}

suspend fun Context.setDecoderMode(mode: DecoderMode) {
  dataStore.edit { it[decoderModeKey] = mode.name }
}

enum class BufferSize(val label: String, val seconds: Int) {
  DEFAULT("Default", 0),
  VERY_SMALL("Very small (3 s)", 3),
  SMALL("Small (10 s)", 10),
  MEDIUM("Medium (30 s)", 30),
  LARGE("Large (60 s)", 60),
  HUGE("Very large (120 s)", 120),
}

private val bufferSizeKey = stringPreferencesKey("buffer_size")

fun Context.bufferSize() = dataStore.data.map { prefs ->
  BufferSize.entries.firstOrNull { it.name == prefs[bufferSizeKey] } ?: BufferSize.DEFAULT
}

suspend fun Context.setBufferSize(size: BufferSize) {
  dataStore.edit { it[bufferSizeKey] = size.name }
}

private val ambientKey = booleanPreferencesKey("ambient_playback")

fun Context.ambientPlayback() = dataStore.data.map { it[ambientKey] ?: false }

suspend fun Context.setAmbientPlayback(enabled: Boolean) {
  dataStore.edit { it[ambientKey] = enabled }
}

private val boostKey = booleanPreferencesKey("volume_boost")

fun Context.volumeBoost() = dataStore.data.map { it[boostKey] ?: false }

suspend fun Context.setVolumeBoost(enabled: Boolean) {
  dataStore.edit { it[boostKey] = enabled }
}

private val askedNotificationsKey = booleanPreferencesKey("asked_notifications")
private val askedBatteryKey = booleanPreferencesKey("asked_battery")

fun Context.askedNotifications() = dataStore.data.map { it[askedNotificationsKey] ?: false }
fun Context.askedBattery() = dataStore.data.map { it[askedBatteryKey] ?: false }

suspend fun Context.setAskedNotifications() { dataStore.edit { it[askedNotificationsKey] = true } }
suspend fun Context.setAskedBattery() { dataStore.edit { it[askedBatteryKey] = true } }

private val backgroundAudioKey = booleanPreferencesKey("background_audio")

fun Context.backgroundAudio() = dataStore.data.map { it[backgroundAudioKey] ?: false }

suspend fun Context.setBackgroundAudio(enabled: Boolean) {
  dataStore.edit { it[backgroundAudioKey] = enabled }
}

enum class Flag(val key: String, val default: Boolean) {
  AUTO_PIP("auto_pip", false),
  SKIP_SILENCE("skip_silence", false),
  VOLUME_GESTURE("volume_gesture", true),
  BRIGHTNESS_GESTURE("brightness_gesture", true),
  FRAME_RATE_CHECK("frame_rate_check", false),
  SHOW_URL("show_url", false),
  HIDE_IMAGE("hide_image", false),
  PLAYLIST_CACHE("playlist_cache", true),
  LOGO_CACHE("logo_cache", false),
  PROVIDER_LOGO_CACHE("provider_logo_cache", true),
  KEEP_RECENT("keep_recent", false),
  REMEMBER_AUDIO("remember_audio", true),
  SWIPE_CHANNELS("swipe_channels", true),
  HIDE_NO_URL("hide_no_url", true),
  DOUBLE_TAP_SEEK("double_tap_seek", true),
  HOLD_SPEED("hold_speed", true),
  EXTENDED_MENU("extended_channel_menu", false),
  SHOW_ADULT("show_adult_channels", false),
  DV7_AS_HDR10("dv7_as_hdr10", false),
}

enum class ResumeMode(val label: String) { ASK("Ask"), OFF("Off"), ON("On") }

data class PlaybackOptions(
  val autoPip: Boolean = false,
  val skipSilence: Boolean = false,
  val volumeGesture: Boolean = true,
  val brightnessGesture: Boolean = true,
  val frameRateCheck: Boolean = false,
  val resume: ResumeMode = ResumeMode.OFF,
  val skipSeconds: Int = 10,
  val keepRecent: Boolean = false,
  val rememberAudio: Boolean = true,
  val autoRetrySeconds: Int = 5,
  val swipeChannels: Boolean = true,
  val doubleTapSeek: Boolean = true,
  val holdSpeed: Boolean = true,
  val dv7AsHdr10: Boolean = false,
)

data class ListOptions(
  val showUrl: Boolean = false,
  val hideChannelImage: Boolean = false,
  val playlistCache: Boolean = true,
  val logoCache: Boolean = false,
  val providerLogoCache: Boolean = true,
  val hideNoUrl: Boolean = true,
  val extendedMenu: Boolean = false,
  val showAdult: Boolean = false,
)

private val resumeKey = stringPreferencesKey("resume_mode")
private val skipSecondsKey = intPreferencesKey("skip_seconds")
private val autoRetryKey = intPreferencesKey("auto_retry_seconds")

private fun Preferences.flag(flag: Flag) = this[booleanPreferencesKey(flag.key)] ?: flag.default

suspend fun Context.setFlag(flag: Flag, value: Boolean) {
  dataStore.edit { it[booleanPreferencesKey(flag.key)] = value }
}

suspend fun Context.setResumeMode(mode: ResumeMode) {
  dataStore.edit { it[resumeKey] = mode.name }
}

suspend fun Context.setSkipSeconds(seconds: Int) {
  dataStore.edit { it[skipSecondsKey] = seconds.coerceIn(1, 600) }
}

suspend fun Context.setAutoRetrySeconds(seconds: Int) {
  dataStore.edit { it[autoRetryKey] = seconds.coerceIn(0, 300) }
}

fun Context.playbackOptions() = dataStore.data.map { p ->
  PlaybackOptions(
    autoPip = p.flag(Flag.AUTO_PIP),
    skipSilence = p.flag(Flag.SKIP_SILENCE),
    volumeGesture = p.flag(Flag.VOLUME_GESTURE),
    brightnessGesture = p.flag(Flag.BRIGHTNESS_GESTURE),
    frameRateCheck = p.flag(Flag.FRAME_RATE_CHECK),
    resume = ResumeMode.entries.firstOrNull { it.name == p[resumeKey] } ?: ResumeMode.OFF,
    skipSeconds = p[skipSecondsKey] ?: 10,
    keepRecent = p.flag(Flag.KEEP_RECENT),
    rememberAudio = p.flag(Flag.REMEMBER_AUDIO),
    autoRetrySeconds = p[autoRetryKey] ?: 5,
    swipeChannels = p.flag(Flag.SWIPE_CHANNELS),
    doubleTapSeek = p.flag(Flag.DOUBLE_TAP_SEEK),
    holdSpeed = p.flag(Flag.HOLD_SPEED),
    dv7AsHdr10 = p.flag(Flag.DV7_AS_HDR10),
  )
}

fun Context.listOptions() = dataStore.data.map { p ->
  ListOptions(
    showUrl = p.flag(Flag.SHOW_URL),
    hideChannelImage = p.flag(Flag.HIDE_IMAGE),
    playlistCache = p.flag(Flag.PLAYLIST_CACHE),
    logoCache = p.flag(Flag.LOGO_CACHE),
    providerLogoCache = p.flag(Flag.PROVIDER_LOGO_CACHE),
    hideNoUrl = p.flag(Flag.HIDE_NO_URL),
    extendedMenu = p.flag(Flag.EXTENDED_MENU),
    showAdult = p.flag(Flag.SHOW_ADULT),
  )
}

private val amoledKey = booleanPreferencesKey("amoled_black")
private val immersiveKey = booleanPreferencesKey("immersive_mode")
private val accentKey = stringPreferencesKey("accent_scheme")

fun Context.amoledBlack() = dataStore.data.map { it[amoledKey] ?: false }

suspend fun Context.setAmoledBlack(enabled: Boolean) {
  dataStore.edit { it[amoledKey] = enabled }
}

fun Context.immersiveMode() = dataStore.data.map { it[immersiveKey] ?: false }

suspend fun Context.setImmersiveMode(enabled: Boolean) {
  dataStore.edit { it[immersiveKey] = enabled }
}

private val reachableKey = booleanPreferencesKey("reachable_mode")

fun Context.reachableMode() = dataStore.data.map { it[reachableKey] ?: np.com.sunilpr.nil.player.DeviceCapabilities.isOneUi }

suspend fun Context.setReachableMode(enabled: Boolean) {
  dataStore.edit { it[reachableKey] = enabled }
}

private val hideAddProviderKey = booleanPreferencesKey("hide_home_add_provider")

fun Context.hideHomeAddProvider() = dataStore.data.map { it[hideAddProviderKey] ?: false }

suspend fun Context.setHideHomeAddProvider(enabled: Boolean) {
  dataStore.edit { it[hideAddProviderKey] = enabled }
}

fun Context.accentScheme() = dataStore.data.map { prefs ->
  AccentScheme.entries.firstOrNull { it.name == prefs[accentKey] } ?: AccentScheme.MATERIAL_YOU
}

suspend fun Context.setAccentScheme(scheme: AccentScheme) {
  dataStore.edit { it[accentKey] = scheme.name }
}

const val POLICY_VERSION = 1

private val policyVersionKey = intPreferencesKey("accepted_policy_version")

fun Context.acceptedPolicyVersion() = dataStore.data.map { it[policyVersionKey] ?: 0 }

suspend fun Context.setAcceptedPolicyVersion(version: Int) {
  dataStore.edit { it[policyVersionKey] = version }
}

private val hiddenProvidersKey = stringSetPreferencesKey("hidden_providers")

fun Context.hiddenProviders() = dataStore.data.map { prefs ->
  (prefs[hiddenProvidersKey] ?: emptySet()).mapNotNull { it.toLongOrNull() }.toSet()
}

suspend fun Context.setProviderHidden(id: Long, hidden: Boolean) {
  dataStore.edit { prefs ->
    val current = prefs[hiddenProvidersKey] ?: emptySet()
    val next = if (hidden) current + id.toString() else current - id.toString()
    if (next.isEmpty()) prefs.remove(hiddenProvidersKey) else prefs[hiddenProvidersKey] = next
  }
}
