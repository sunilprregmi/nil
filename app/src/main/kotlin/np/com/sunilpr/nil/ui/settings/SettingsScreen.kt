@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui.settings

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import np.com.sunilpr.nil.NilApp
import np.com.sunilpr.nil.R
import np.com.sunilpr.nil.data.*
import np.com.sunilpr.nil.player.DeviceCapabilities
import np.com.sunilpr.nil.ui.ConfirmRemovePinDialog
import np.com.sunilpr.nil.ui.NewPinDialog
import np.com.sunilpr.nil.ui.PinDialog
import np.com.sunilpr.nil.ui.batteryUnrestricted
import np.com.sunilpr.nil.ui.notificationsAllowed
import np.com.sunilpr.nil.ui.rememberBackupFileExporter
import np.com.sunilpr.nil.ui.rememberBackupFileImporter
import np.com.sunilpr.nil.ui.rememberBackupSharer
import np.com.sunilpr.nil.ui.requestBatteryUnrestricted
import np.com.sunilpr.nil.ui.ReachableTopBar
import np.com.sunilpr.nil.ui.theme.colorSchemeFor

private enum class LockStep { NEW, CHECK_CHANGE, CHECK_REMOVE, REMOVE, CHECK_ADULT, CHECK_ERASE }

enum class SettingsSection(val title: String, val summary: String, @param:DrawableRes val icon: Int) {
  APPEARANCE("Look and feel", "Theme, home, screen", R.drawable.ic_brightness),
  PLAYBACK("Playback", "Video, audio, resume", R.drawable.ic_play),
  GESTURES("Controls", "Taps and swipes", R.drawable.ic_forward),
  PLAYLISTS("Playlists", "Channels and cache", R.drawable.ic_list),
  ADVANCED("Decoder", "Decoder and render", R.drawable.ic_decoder),
  PARENTAL("Privacy and security", "Adult content, history, erase data, lock", R.drawable.ic_lock),
  BACKUP("Backup", "Export and import", R.drawable.ic_paste),
  UPDATES("Background updates", "Notifications, battery", R.drawable.ic_refresh),
  ABOUT("About", "Version and policies", R.drawable.ic_info),
}

@Composable
fun SettingsScreen(bottomBar: @Composable () -> Unit, onOpen: (SettingsSection) -> Unit) {
  val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
  val clusters = listOf(
    listOf(SettingsSection.APPEARANCE, SettingsSection.PLAYBACK, SettingsSection.GESTURES, SettingsSection.PLAYLISTS),
    listOf(SettingsSection.ADVANCED, SettingsSection.UPDATES),
    listOf(SettingsSection.PARENTAL, SettingsSection.BACKUP, SettingsSection.ABOUT),
  )
  Scaffold(
    modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
    topBar = { ReachableTopBar("Settings", scroll, large = true) },
    bottomBar = bottomBar,
  ) { padding ->
    Column(
      Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      clusters.forEach { cluster ->
        GroupedColumn {
          cluster.forEach { section ->
            CompositionLocalProvider(LocalBadge provides section.ordinal) {
              ActionRow(section.icon, section.title, section.summary) { onOpen(section) }
            }
          }
        }
      }
    }
  }
}

@Composable
fun SettingsSectionScreen(name: String, onBack: () -> Unit, onInfo: (InfoPage) -> Unit) {
  val section = SettingsSection.entries.firstOrNull { it.name == name }
  if (section == null) {
    LaunchedEffect(Unit) { onBack() }
    return
  }
  val context = LocalContext.current.applicationContext
  val scope = rememberCoroutineScope()
  val theme by remember { context.themeMode() }.collectAsStateWithLifecycle(ThemeMode.SYSTEM)
  val channelGrid by remember { context.channelGrid() }.collectAsStateWithLifecycle(false)
  val start by remember { context.startPage() }.collectAsStateWithLifecycle(StartPage.HOME)
  val aspect by remember { context.aspectMode() }.collectAsStateWithLifecycle(AspectMode.RATIO_16_9)
  val orientation by remember { context.orientationLock() }.collectAsStateWithLifecycle(OrientationLock.NONE)
  val buffer by remember { context.bufferSize() }.collectAsStateWithLifecycle(BufferSize.DEFAULT)
  val ambient by remember { context.ambientPlayback() }.collectAsStateWithLifecycle(false)
  val background by remember { context.backgroundAudio() }.collectAsStateWithLifecycle(false)
  val boost by remember { context.volumeBoost() }.collectAsStateWithLifecycle(false)
  val tunneling by remember { context.tunneledPlayback() }.collectAsStateWithLifecycle(false)
  val phoneDolby by remember { context.phoneDolbyDecoder() }.collectAsStateWithLifecycle(false)
  val merge by remember { context.mergeDuplicates() }.collectAsStateWithLifecycle(true)
  val decoder by remember { context.decoderMode() }.collectAsStateWithLifecycle(DecoderMode.HW)
  val playback by remember { context.playbackOptions() }.collectAsStateWithLifecycle(PlaybackOptions())
  val lists by remember { context.listOptions() }.collectAsStateWithLifecycle(ListOptions())
  val exportBackup = rememberBackupFileExporter()
  val importBackup = rememberBackupFileImporter()
  val shareBackup = rememberBackupSharer()
  var sharing by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
  sharing?.let { np.com.sunilpr.nil.ui.ShareSheet(it) { sharing = null } }
  val amoled by remember { context.amoledBlack() }.collectAsStateWithLifecycle(false)
  val hideAdd by remember { context.hideHomeAddProvider() }.collectAsStateWithLifecycle(false)
  val immersive by remember { context.immersiveMode() }.collectAsStateWithLifecycle(false)
  val accent by remember { context.accentScheme() }.collectAsStateWithLifecycle(AccentScheme.MATERIAL_YOU)
  val reachable by remember { context.reachableMode() }.collectAsStateWithLifecycle(DeviceCapabilities.isOneUi)
  val lock by remember { context.lockState() }.collectAsStateWithLifecycle(LockState())
  val lockOpen by ParentalLock.unlocked.collectAsStateWithLifecycle()
  var lockStep by rememberSaveable { mutableStateOf<LockStep?>(null) }
  var confirmHistory by rememberSaveable { mutableStateOf(false) }
  var confirmErase by rememberSaveable { mutableStateOf(false) }
  val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

  var recheck by remember { mutableIntStateOf(0) }
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  DisposableEffect(lifecycle) {
    val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) recheck++ }
    lifecycle.addObserver(observer)
    onDispose { lifecycle.removeObserver(observer) }
  }
  val notifications = remember(recheck) { notificationsAllowed(context) }
  val unrestricted = remember(recheck) { batteryUnrestricted(context) }

  Scaffold(
    modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
    topBar = {
      ReachableTopBar(
        title = section.title,
        scroll = scroll,
        large = true,
        navigationIcon = { IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), "Back") } },
      )
    },
  ) { padding ->
    Column(
      Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(top = 4.dp, bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      CompositionLocalProvider(LocalBadge provides section.ordinal) {
      when (section) {
        SettingsSection.APPEARANCE -> {
          Group("Theme") {
            SegmentedRow(R.drawable.ic_brightness, "Theme", ThemeMode.entries, theme, { it.label }) { scope.launch { context.setThemeMode(it) } }
            AccentPicker(accent) { scope.launch { context.setAccentScheme(it) } }
            SwitchRow(R.drawable.ic_contrast, "Pure black", "For dark theme", amoled) { scope.launch { context.setAmoledBlack(it) } }
            var appIcon by remember { mutableStateOf(AppIcon.current(context)) }
            DialogRow(
              R.drawable.ic_palette, "App icon", AppIcon.entries, appIcon, { it.label },
              note = "Calendar and Gallery also change the app name. Your launcher may take a moment to update.",
            ) { AppIcon.apply(context, it); appIcon = it }
          }
          Group("Home") {
            DialogRow(R.drawable.ic_home, "Start page", StartPage.entries, start, { it.label }) { scope.launch { context.setStartPage(it) } }
            SegmentedRow(
              R.drawable.ic_grid, "Channel layout", listOf(true, false), channelGrid,
              { if (it) "Grid" else "List" },
            ) { scope.launch { context.setChannelGrid(it) } }
            SwitchRow(R.drawable.ic_add, "Hide add button", "Use launcher shortcut", hideAdd) { scope.launch { context.setHideHomeAddProvider(it) } }
            SwitchRow(R.drawable.ic_link, "Show URL", "Under providers and channels", lists.showUrl) { scope.launch { context.setFlag(Flag.SHOW_URL, it) } }
            SwitchRow(R.drawable.ic_image_off, "Hide images", "Text only", lists.hideChannelImage) { scope.launch { context.setFlag(Flag.HIDE_IMAGE, it) } }
          }
          Group("Screen") {
            SwitchRow(R.drawable.ic_fullscreen, "Immersive mode", "Hide system bars", immersive) { scope.launch { context.setImmersiveMode(it) } }
            SwitchRow(
              R.drawable.ic_reach,
              "Reachable layout",
              if (DeviceCapabilities.isOneUi) "Large header"
              else "Swipe down to pull the screen closer",
              reachable,
            ) { scope.launch { context.setReachableMode(it) } }
          }
        }

        SettingsSection.PLAYBACK -> {
          Group("Video") {
            DialogRow(R.drawable.ic_aspect, "Default aspect ratio", AspectMode.entries, aspect, { it.label }) {
              scope.launch { context.setAspectMode(it) }
            }
            DialogRow(R.drawable.ic_rotate, "Player screen orientation", OrientationLock.entries, orientation, { it.label }) {
              scope.launch { context.setOrientationLock(it) }
            }
            SwitchRow(R.drawable.ic_ambient, "Ambient mode", "Soft glow around video", ambient) { scope.launch { context.setAmbientPlayback(it) } }
            SwitchRow(R.drawable.ic_pip, "Auto PiP", "Minimize video when leaving", playback.autoPip) { scope.launch { context.setFlag(Flag.AUTO_PIP, it) } }
          }
          Group("Audio") {
            SwitchRow(R.drawable.ic_tracks, "Remember audio track", "Per channel", playback.rememberAudio) { on ->
              scope.launch { context.setFlag(Flag.REMEMBER_AUDIO, on) }
              if (!on) np.com.sunilpr.nil.player.AudioMemory.clear(context)
            }
            SwitchRow(R.drawable.ic_mute, "Skip silence", "Trim silent parts", playback.skipSilence) { scope.launch { context.setFlag(Flag.SKIP_SILENCE, it) } }
            SwitchRow(R.drawable.ic_bolt, "Volume boost", "Allow up to 125%", boost) { scope.launch { context.setVolumeBoost(it) } }
            SwitchRow(R.drawable.ic_headphones, "Background play", "Sound with screen off", background) { scope.launch { context.setBackgroundAudio(it) } }
          }
          Group("Subtitles") {
            ActionRow(R.drawable.ic_subtitles, "Subtitle style", "Opens Android caption settings") {
              try {
                context.startActivity(Intent(Settings.ACTION_CAPTIONING_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
              } catch (_: Exception) {
                Toast.makeText(context, "Caption settings are not available", Toast.LENGTH_SHORT).show()
              }
            }
          }
          Group("Behaviour") {
            DialogRow(R.drawable.ic_history, "Resume playback", ResumeMode.entries, playback.resume, { it.label }) { scope.launch { context.setResumeMode(it) } }
            AutoRetryRow(playback.autoRetrySeconds) { scope.launch { context.setAutoRetrySeconds(it) } }
            DialogRow(
              R.drawable.ic_buffer, "Buffer size", BufferSize.entries, buffer, { it.label },
              note = "Small starts faster. Large copes better with a weak connection.",
            ) { scope.launch { context.setBufferSize(it) } }
            SwitchRow(R.drawable.ic_timer, "Recent history", "Adds Recently Played", playback.keepRecent) { on ->
              scope.launch {
                context.setFlag(Flag.KEEP_RECENT, on)
                if (!on) (context as NilApp).repository.clearRecents()
              }
            }
          }
        }

        SettingsSection.GESTURES -> Group(null) {
          SwitchRow(R.drawable.ic_double_tap, "Double tap to seek", "Left or right side", playback.doubleTapSeek) { scope.launch { context.setFlag(Flag.DOUBLE_TAP_SEEK, it) } }
          SkipRow(playback.skipSeconds) { scope.launch { context.setSkipSeconds(it) } }
          SwitchRow(R.drawable.ic_speed, "Hold for 2× speed", "Touch and hold the video", playback.holdSpeed) { scope.launch { context.setFlag(Flag.HOLD_SPEED, it) } }
          SwitchRow(R.drawable.ic_swap, "Swipe to change channel", "Swipe sideways on video", playback.swipeChannels) { scope.launch { context.setFlag(Flag.SWIPE_CHANNELS, it) } }
          SwitchRow(R.drawable.ic_volume, "Volume gesture", "Swipe on the right side", playback.volumeGesture) { scope.launch { context.setFlag(Flag.VOLUME_GESTURE, it) } }
          SwitchRow(R.drawable.ic_sun, "Brightness gesture", "Swipe on the left side", playback.brightnessGesture) { scope.launch { context.setFlag(Flag.BRIGHTNESS_GESTURE, it) } }
        }

        SettingsSection.PLAYLISTS -> {
          Group("Channels") {
            SwitchRow(R.drawable.ic_merge, "Merge duplicates", "Show each channel once", merge) { scope.launch { context.setMergeDuplicates(it) } }
            SwitchRow(R.drawable.ic_hide, "Hide blank channels", "Skip empty entries", lists.hideNoUrl) { scope.launch { context.setFlag(Flag.HIDE_NO_URL, it) } }
            SwitchRow(R.drawable.ic_copy, "Extended channel menu", "Copy name, URL and headers", lists.extendedMenu) { scope.launch { context.setFlag(Flag.EXTENDED_MENU, it) } }
          }
          Group("Cache") {
            SwitchRow(R.drawable.ic_cache, "Playlist cache", "Skip reloading", lists.playlistCache) { scope.launch { context.setFlag(Flag.PLAYLIST_CACHE, it) } }
            SwitchRow(R.drawable.ic_image, "Provider logo cache", "Keep provider logos offline", lists.providerLogoCache) { scope.launch { context.setFlag(Flag.PROVIDER_LOGO_CACHE, it) } }
            SwitchRow(R.drawable.ic_image, "Channel logo cache", "Keep channel logos offline", lists.logoCache) { scope.launch { context.setFlag(Flag.LOGO_CACHE, it) } }
          }
        }

        SettingsSection.ADVANCED -> Group(null) {
          DialogRow(R.drawable.ic_decoder, "Select decoder", DecoderMode.entries, decoder, { it.label }) { scope.launch { context.setDecoderMode(it) } }
          val canTunnel = DeviceCapabilities.supportsTunneling
          SwitchRow(
            R.drawable.ic_tunnel, "Tunnel playback",
            if (canTunnel) "Smoother HDR and sync" else "Not supported on this device",
            tunneling && canTunnel,
          ) { if (canTunnel) scope.launch { context.setTunneledPlayback(it) } }
          SwitchRow(R.drawable.ic_contrast, "Dolby Vision profile 7", "Play dual-layer files as HDR10", playback.dv7AsHdr10) { scope.launch { context.setFlag(Flag.DV7_AS_HDR10, it) } }
          SwitchRow(R.drawable.ic_framerate, "Frame rate check", "Match screen to video", playback.frameRateCheck) { scope.launch { context.setFlag(Flag.FRAME_RATE_CHECK, it) } }
          if (DeviceCapabilities.dolbyAudioFormats.isNotEmpty()) {
            SwitchRow(R.drawable.ic_speaker, "Phone Dolby decoder", "For Dolby Atmos", phoneDolby) { scope.launch { context.setPhoneDolbyDecoder(it) } }
          }
        }

        SettingsSection.PARENTAL -> {
          Group("Content") {
            SwitchRow(
              R.drawable.ic_visibility_off, "Show adult channels",
              if (lists.showAdult) "Adult channels and groups are shown" else "Hidden from lists and search",
              lists.showAdult,
            ) { on ->
              when {
                !on -> scope.launch { context.setFlag(Flag.SHOW_ADULT, false) }
                lock.pinSet && !lockOpen -> lockStep = LockStep.CHECK_ADULT
                else -> scope.launch { context.setFlag(Flag.SHOW_ADULT, true) }
              }
            }
          }
          Group("Data") {
            ActionRow(R.drawable.ic_history, "Clear history", "Recently played, searches, resume points") { confirmHistory = true }
            ActionRow(R.drawable.ic_cache, "Clear app cache", "Images and temporary files") {
              scope.launch {
                val freed = clearAppCache(context)
                Toast.makeText(context, "Cache cleared (${formatBytes(freed)})", Toast.LENGTH_SHORT).show()
              }
            }
            ActionRow(R.drawable.ic_delete, "Erase all data", "Playlists, favourites, settings and PIN") {
              if (lock.pinSet && !lockOpen) lockStep = LockStep.CHECK_ERASE else confirmErase = true
            }
          }
          Group("Parental lock") {
            if (!lock.pinSet) {
              ActionRow(R.drawable.ic_pin, "Set a PIN", "Lock groups from a playlist") { lockStep = LockStep.NEW }
            } else {
              ActionRow(R.drawable.ic_edit, "Change PIN", null) { lockStep = LockStep.CHECK_CHANGE }
              ActionRow(R.drawable.ic_delete, "Remove PIN", "Unlock all groups") { lockStep = LockStep.CHECK_REMOVE }
              if (lockOpen) {
                ActionRow(R.drawable.ic_lock, "Lock now", "Hide locked groups") { ParentalLock.lockNow() }
              }
            }
          }
        }

        SettingsSection.BACKUP -> Group(null) {
          ActionRow(R.drawable.ic_export, "Export providers", "Save to a file") {
            exportBackup()
          }
          ActionRow(R.drawable.ic_share, "Share backup", "Send to any app") { shareBackup() }
          ActionRow(R.drawable.ic_qr, "Share via QR", "Up to 5 providers") { sharing = "QR" }
          ActionRow(R.drawable.ic_wifi, "Share via Wi-Fi", "Send or receive by IP") { sharing = "Wi-Fi" }
          ActionRow(R.drawable.ic_nfc, "Share via NFC", "Tap, then Wi-Fi Direct") { sharing = "NFC" }
          ActionRow(R.drawable.ic_import, "Import providers", "Load from a file") { importBackup() }
        }

        SettingsSection.UPDATES -> Group(null) {
          ActionRow(
            R.drawable.ic_bell, "Notifications",
            if (notifications) "Allowed" else "Off",
          ) {
            context.startActivity(
              Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
          }
          ActionRow(
            R.drawable.ic_battery, "Battery usage",
            if (unrestricted) "Unrestricted" else "Restricted",
          ) { requestBatteryUnrestricted(context) }
        }

        SettingsSection.ABOUT -> {
          val links = LocalUriHandler.current
          AboutHeader()
          CompositionLocalProvider(LocalBadge provides 3) {
            Group("Project") {
              ActionRow(R.drawable.ic_link, "Website and source code", null) { links.openUri(context.getString(R.string.project_url)) }
              ActionRow(R.drawable.ic_edit, "Report a problem", null) { links.openUri(context.getString(R.string.issues_url)) }
              ActionRow(R.drawable.ic_home, "Developer", null) { links.openUri(context.getString(R.string.developer_url)) }
            }
            Group("Policies and licences") {
              InfoPage.entries.forEach { page -> ActionRow(infoIcon(page), page.title, null) { onInfo(page) } }
            }
          }
        }
      }
      }
    }
  }
  when (lockStep) {
    LockStep.NEW -> NewPinDialog(onDismiss = { lockStep = null }, onDone = {})
    LockStep.CHECK_CHANGE -> PinDialog(
      title = "Change PIN",
      message = "Enter your current PIN.",
      confirmLabel = "Next",
      onDismiss = { if (lockStep == LockStep.CHECK_CHANGE) lockStep = null },
      onSubmit = { context.verifyPin(it) },
      onSuccess = { lockStep = LockStep.NEW },
    )
    LockStep.CHECK_REMOVE -> PinDialog(
      title = "Remove PIN",
      message = "Enter your current PIN.",
      confirmLabel = "Next",
      onDismiss = { if (lockStep == LockStep.CHECK_REMOVE) lockStep = null },
      onSubmit = { context.verifyPin(it) },
      onSuccess = { lockStep = LockStep.REMOVE },
    )
    LockStep.REMOVE -> ConfirmRemovePinDialog(onDismiss = { lockStep = null })
    LockStep.CHECK_ADULT -> PinDialog(
      title = "Show adult channels",
      message = "Enter your PIN to show adult channels.",
      confirmLabel = "Show",
      onDismiss = { if (lockStep == LockStep.CHECK_ADULT) lockStep = null },
      onSubmit = { context.verifyPin(it) },
      onSuccess = {
        lockStep = null
        scope.launch { context.setFlag(Flag.SHOW_ADULT, true) }
      },
    )
    LockStep.CHECK_ERASE -> PinDialog(
      title = "Erase all data",
      message = "Enter your PIN to continue.",
      confirmLabel = "Next",
      onDismiss = { if (lockStep == LockStep.CHECK_ERASE) lockStep = null },
      onSubmit = { context.verifyPin(it) },
      onSuccess = {
        lockStep = null
        confirmErase = true
      },
    )
    null -> Unit
  }
  if (confirmErase) {
    AlertDialog(
      onDismissRequest = { confirmErase = false },
      title = { Text("Erase all data?") },
      text = { Text("This permanently deletes all providers, channels, favourites, history, settings and your PIN, then closes the app. Export a backup first if you want to keep your providers.") },
      confirmButton = {
        TextButton(onClick = {
          confirmErase = false
          val manager = context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager
          if (!manager.clearApplicationUserData()) {
            Toast.makeText(context, "Could not erase data", Toast.LENGTH_SHORT).show()
          }
        }) { Text("Erase everything") }
      },
      dismissButton = { TextButton(onClick = { confirmErase = false }) { Text("Cancel") } },
    )
  }
  if (confirmHistory) {
    AlertDialog(
      onDismissRequest = { confirmHistory = false },
      title = { Text("Clear history?") },
      text = { Text("This removes Recently Played, recent searches and saved resume points. Favourites and playlists stay.") },
      confirmButton = {
        TextButton(onClick = {
          confirmHistory = false
          scope.launch {
            (context as NilApp).repository.clearRecents()
            context.clearRecentSearches()
            np.com.sunilpr.nil.player.ResumeStore.clearAll(context)
            Toast.makeText(context, "History cleared", Toast.LENGTH_SHORT).show()
          }
        }) { Text("Clear") }
      },
      dismissButton = { TextButton(onClick = { confirmHistory = false }) { Text("Cancel") } },
    )
  }
}

private val LocalBadge = compositionLocalOf { 0 }

@Composable
private fun IconBadge(@DrawableRes icon: Int) {
  val scheme = MaterialTheme.colorScheme
  val index = LocalBadge.current
  val (background, content) = when (index % 5) {
    0 -> scheme.primaryContainer to scheme.onPrimaryContainer
    1 -> scheme.tertiaryContainer to scheme.onTertiaryContainer
    2 -> scheme.secondaryContainer to scheme.onSecondaryContainer
    3 -> scheme.primary to scheme.onPrimary
    else -> scheme.tertiary to scheme.onTertiary
  }
  RoundIcon(icon, background, content)
}

@Composable
private fun Group(title: String?, content: @Composable () -> Unit) {
  Column(Modifier.padding(horizontal = 16.dp)) {
    if (title != null) {
      Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 8.dp),
      )
    }
    GroupedColumn(content = content)
  }
}

@Composable
private fun RowBase(
  @DrawableRes icon: Int,
  title: String,
  summary: String?,
  modifier: Modifier = Modifier,
  trailing: (@Composable () -> Unit)? = null,
) {
  Row(
    modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    IconBadge(icon)
    Column(Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.bodyLarge)
      if (summary != null) {
        Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
    trailing?.invoke()
  }
}

@Composable
private fun ActionRow(@DrawableRes icon: Int, title: String, summary: String?, onClick: () -> Unit) {
  RowBase(icon, title, summary, Modifier.clickable(onClick = onClick))
}

@Composable
private fun SwitchRow(@DrawableRes icon: Int, title: String, summary: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
  RowBase(
    icon, title, summary,
    Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
  ) { Switch(checked = checked, onCheckedChange = null) }
}

@Composable
private fun <T> SegmentedRow(
  @DrawableRes icon: Int,
  title: String,
  options: List<T>,
  selected: T,
  label: (T) -> String,
  onSelect: (T) -> Unit,
) {
  Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
      IconBadge(icon)
      Text(title, style = MaterialTheme.typography.bodyLarge)
    }
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
      options.forEachIndexed { i, option ->
        SegmentedButton(
          selected = option == selected,
          onClick = { onSelect(option) },
          shape = SegmentedButtonDefaults.itemShape(i, options.size),
        ) { Text(label(option)) }
      }
    }
  }
}

@Composable
private fun <T> DialogRow(
  @DrawableRes icon: Int,
  title: String,
  options: List<T>,
  selected: T,
  label: (T) -> String,
  note: String? = null,
  onSelect: (T) -> Unit,
) {
  var open by rememberSaveable { mutableStateOf(false) }
  RowBase(icon, title, label(selected), Modifier.clickable { open = true })
  if (open) {
    AlertDialog(
      onDismissRequest = { open = false },
      title = { Text(title) },
      text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
          note?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
          }
          options.forEach { option ->
            Row(
              Modifier
                .fillMaxWidth()
                .selectable(selected = option == selected, role = Role.RadioButton) { onSelect(option); open = false }
                .heightIn(min = 48.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              RadioButton(selected = option == selected, onClick = null)
              Text(label(option), style = MaterialTheme.typography.bodyLarge)
            }
          }
        }
      },
      confirmButton = {
        FilledTonalButton(onClick = { open = false }, shapes = ButtonDefaults.shapes()) { Text("Close") }
      },
    )
  }
}

@Composable
private fun SkipRow(seconds: Int, onSelect: (Int) -> Unit) {
  var open by rememberSaveable { mutableStateOf(false) }
  val presets = listOf(5, 10, 15, 20, 25, 30)
  RowBase(R.drawable.ic_rewind, "Fast forward and rewind", "$seconds seconds", Modifier.clickable { open = true })
  if (open) {
    var isCustom by rememberSaveable { mutableStateOf(seconds !in presets) }
    var custom by rememberSaveable { mutableStateOf(if (seconds in presets) "" else seconds.toString()) }
    AlertDialog(
      onDismissRequest = { open = false },
      title = { Text("Fast forward and rewind") },
      text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
          presets.forEach { value ->
            Row(
              Modifier.fillMaxWidth().selectable(selected = !isCustom && seconds == value, role = Role.RadioButton) { onSelect(value); open = false }.padding(vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              RadioButton(selected = !isCustom && seconds == value, onClick = null)
              Text("$value seconds")
            }
          }
          Row(
            Modifier.fillMaxWidth().selectable(selected = isCustom, role = Role.RadioButton) { isCustom = true }.padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            RadioButton(selected = isCustom, onClick = null)
            Text("Custom")
          }
          if (isCustom) {
            OutlinedTextField(
              value = custom,
              onValueChange = { custom = it.filter(Char::isDigit).take(3) },
              label = { Text("Seconds") },
              singleLine = true,
              keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      },
      confirmButton = {
        if (isCustom) {
          TextButton(onClick = { custom.toIntOrNull()?.takeIf { it in 1..600 }?.let { onSelect(it); open = false } }) { Text("Save") }
        }
      },
      dismissButton = { TextButton(onClick = { open = false }) { Text("Close") } },
    )
  }
}

@Composable
private fun AutoRetryRow(seconds: Int, onSelect: (Int) -> Unit) {
  var open by rememberSaveable { mutableStateOf(false) }
  val presets = listOf(0, 5, 10, 15, 20)
  fun name(value: Int) = if (value == 0) "Off" else "$value seconds"
  RowBase(R.drawable.ic_retry, "Auto retry", name(seconds), Modifier.clickable { open = true })
  if (open) {
    var isCustom by rememberSaveable { mutableStateOf(seconds !in presets) }
    var custom by rememberSaveable { mutableStateOf(if (seconds in presets) "" else seconds.toString()) }
    AlertDialog(
      onDismissRequest = { open = false },
      title = { Text("Auto retry") },
      text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
          Text(
            "When a channel stops because of a network problem, try again after this long.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(8.dp))
          presets.forEach { value ->
            Row(
              Modifier.fillMaxWidth().selectable(selected = !isCustom && seconds == value, role = Role.RadioButton) { onSelect(value); open = false }.padding(vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              RadioButton(selected = !isCustom && seconds == value, onClick = null)
              Text(name(value))
            }
          }
          Row(
            Modifier.fillMaxWidth().selectable(selected = isCustom, role = Role.RadioButton) { isCustom = true }.padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            RadioButton(selected = isCustom, onClick = null)
            Text("Custom")
          }
          if (isCustom) {
            OutlinedTextField(
              value = custom,
              onValueChange = { custom = it.filter(Char::isDigit).take(3) },
              label = { Text("Seconds (1 to 300)") },
              singleLine = true,
              keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      },
      confirmButton = {
        if (isCustom) {
          TextButton(onClick = { custom.toIntOrNull()?.takeIf { it in 1..300 }?.let { onSelect(it); open = false } }) { Text("Save") }
        }
      },
      dismissButton = { TextButton(onClick = { open = false }) { Text("Close") } },
    )
  }
}

@Composable
internal fun AccentPicker(selected: AccentScheme, onSelect: (AccentScheme) -> Unit) {
  val context = LocalContext.current
  val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
  Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
      IconBadge(R.drawable.ic_palette)
      Text("Colour scheme", style = MaterialTheme.typography.bodyLarge)
    }
    AccentScheme.entries.chunked(4).forEach { line ->
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        line.forEach { option ->
          val scheme = remember(option, dark) { colorSchemeFor(context, option, dark) }
          val isSelected = option == selected
          Column(
            Modifier
              .weight(1f)
              .clip(MaterialTheme.shapes.large)
              .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(option) }
              .padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Box(
              Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(scheme.primary)
                .border(if (isSelected) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              if (isSelected) Icon(painterResource(R.drawable.ic_check), null, tint = scheme.onPrimary)
            }
            Text(
              option.label,
              style = MaterialTheme.typography.labelSmall,
              maxLines = 1,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    }
  }
}

private fun infoIcon(page: InfoPage): Int = when (page) {
  InfoPage.DISCLAIMER -> R.drawable.ic_doc
  InfoPage.PRIVACY -> R.drawable.ic_shield
  InfoPage.LICENCE -> R.drawable.ic_scale
  InfoPage.LIBRARIES -> R.drawable.ic_code
}

private suspend fun clearAppCache(context: android.content.Context): Long = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
  val before = context.cacheDir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
  runCatching {
    val loader = coil3.SingletonImageLoader.get(context)
    loader.memoryCache?.clear()
    loader.diskCache?.clear()
  }
  context.cacheDir.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
  val after = context.cacheDir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
  (before - after).coerceAtLeast(0L)
}

private fun formatBytes(bytes: Long): String = when {
  bytes >= 1L shl 20 -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
  bytes >= 1L shl 10 -> "%d KB".format(bytes / 1024)
  else -> "$bytes B"
}
