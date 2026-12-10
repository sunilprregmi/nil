@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package np.com.sunilpr.nil.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.toShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.launch
import np.com.sunilpr.nil.R
import np.com.sunilpr.nil.data.AccentScheme
import np.com.sunilpr.nil.data.POLICY_VERSION
import np.com.sunilpr.nil.data.ThemeMode
import np.com.sunilpr.nil.data.accentScheme
import np.com.sunilpr.nil.data.amoledBlack
import np.com.sunilpr.nil.data.setAccentScheme
import np.com.sunilpr.nil.data.setAcceptedPolicyVersion
import np.com.sunilpr.nil.data.setAmoledBlack
import np.com.sunilpr.nil.data.setAskedBattery
import np.com.sunilpr.nil.data.setAskedNotifications
import np.com.sunilpr.nil.data.setThemeMode
import np.com.sunilpr.nil.data.themeMode
import np.com.sunilpr.nil.ui.batteryUnrestricted
import np.com.sunilpr.nil.ui.notificationsAllowed
import np.com.sunilpr.nil.ui.rememberBackupFileImporter
import np.com.sunilpr.nil.ui.requestBatteryUnrestricted
import np.com.sunilpr.nil.ui.settings.AccentPicker
import np.com.sunilpr.nil.ui.settings.GroupedItem
import np.com.sunilpr.nil.ui.settings.HeroBadge
import np.com.sunilpr.nil.ui.settings.RoundIcon
import np.com.sunilpr.nil.ui.settings.InfoPage
import np.com.sunilpr.nil.ui.settings.InfoPageScreen

private enum class Step { WELCOME, POLICY, RESTORE, LOOK, ALLOW }

@Composable
fun OnboardingScreen() {
  val context = LocalContext.current.applicationContext
  val scope = rememberCoroutineScope()
  val steps = Step.entries
  var index by rememberSaveable { mutableIntStateOf(0) }
  var forward by remember { mutableStateOf(true) }
  var accepted by rememberSaveable { mutableStateOf(false) }
  var info by rememberSaveable { mutableStateOf<InfoPage?>(null) }
  val step = steps[index.coerceIn(0, steps.lastIndex)]

  var restoring by remember { mutableStateOf(false) }
  var restoreMessage by rememberSaveable { mutableStateOf<String?>(null) }
  val importBackup = rememberBackupFileImporter(onBusy = { restoring = it }, onDone = { restoreMessage = it })

  fun go(to: Int) {
    forward = to > index
    index = to
  }
  BackHandler(enabled = index > 0) { if (!restoring) go(index - 1) }

  Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
      StepDots(index, steps.size, Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp, bottom = 4.dp))
      AnimatedContent(
        targetState = index,
        modifier = Modifier.weight(1f).fillMaxWidth(),
        transitionSpec = {
          val direction = if (forward) 1 else -1
          (slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { it / 3 * direction } + fadeIn()) togetherWith
            (slideOutHorizontally(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { -it / 3 * direction } + fadeOut())
        },
        label = "setup step",
      ) { target ->
        when (steps[target.coerceIn(0, steps.lastIndex)]) {
          Step.WELCOME -> WelcomePage()
          Step.POLICY -> PolicyPage(accepted, { accepted = it }, { info = it })
          Step.RESTORE -> RestorePage(restoring, restoreMessage, importBackup)
          Step.LOOK -> LookPage()
          Step.ALLOW -> AllowPage()
        }
      }
      Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (index > 0) {
          TextButton(onClick = { go(index - 1) }, enabled = !restoring) { Text("Back") }
        }
        Spacer(Modifier.weight(1f))
        Button(
          onClick = {
            if (index < steps.lastIndex) {
              go(index + 1)
            } else {
              scope.launch {
                context.setAskedNotifications()
                context.setAskedBattery()
                context.setAcceptedPolicyVersion(POLICY_VERSION)
              }
            }
          },
          enabled = (step != Step.POLICY || accepted) && !restoring,
          shapes = ButtonDefaults.shapes(),
          modifier = Modifier.heightIn(min = 56.dp).widthIn(min = 128.dp),
        ) {
          Text(
            when (step) {
              Step.WELCOME -> "Start"
              Step.POLICY -> "Agree"
              Step.RESTORE -> if (restoreMessage == null) "Skip" else "Next"
              Step.LOOK -> "Next"
              Step.ALLOW -> "Done"
            },
            style = MaterialTheme.typography.titleMedium,
          )
        }
      }
    }
  }
  info?.let {
    androidx.compose.ui.window.Dialog(
      onDismissRequest = { info = null },
      properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
      Surface(Modifier.fillMaxSize()) { InfoPageScreen(it, onBack = { info = null }) }
    }
  }
}

@Composable
private fun StepDots(current: Int, count: Int, modifier: Modifier = Modifier) {
  Row(
    modifier.semantics { contentDescription = "Step ${current + 1} of $count" },
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    repeat(count) { i ->
      val width by animateDpAsState(
        targetValue = if (i == current) 32.dp else 10.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "dot width",
      )
      val color by animateColorAsState(
        if (i <= current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        label = "dot colour",
      )
      Box(Modifier.height(10.dp).width(width).clip(CircleShape).background(color))
    }
  }
}

@Composable
private fun WizardPage(
  @DrawableRes icon: Int,
  shape: Shape,
  title: String,
  subtitle: String?,
  content: @Composable ColumnScope.() -> Unit = {},
) {
  Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
      Modifier
        .widthIn(max = 560.dp)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      HeroBadge(icon, shape, Modifier.align(Alignment.CenterHorizontally).padding(vertical = 16.dp), size = 120.dp)
      Text(
        title,
        style = MaterialTheme.typography.headlineLarge,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
      )
      if (subtitle != null) {
        Text(
          subtitle,
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        )
      }
      Column(verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
    }
  }
}

@Composable
private fun WelcomePage() {
  WizardPage(R.drawable.ic_play, MaterialShapes.Cookie9Sided.toShape(), "Nil Player", "Play your own M3U playlists.\nFree, no ads, no accounts.")
}

@Composable
private fun WizardRow(
  @DrawableRes icon: Int,
  title: String,
  summary: String?,
  index: Int,
  count: Int,
  onClick: (() -> Unit)?,
  trailing: @Composable () -> Unit = {
    Icon(painterResource(R.drawable.ic_forward), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
  },
) {
  GroupedItem(index, count, Modifier.fillMaxWidth(), onClick = onClick) {
    Row(
      Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
      horizontalArrangement = Arrangement.spacedBy(16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      RoundIcon(icon, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
      Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (summary != null) {
          Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
      trailing()
    }
  }
}

@Composable
private fun PolicyPage(accepted: Boolean, onAccepted: (Boolean) -> Unit, onOpen: (InfoPage) -> Unit) {
  WizardPage(R.drawable.ic_lock, MaterialShapes.Clover4Leaf.toShape(), "Before you start", "Only add content you have the right to watch.") {
    val pages = listOf(
      Triple(R.drawable.ic_info, "Usage policy", InfoPage.DISCLAIMER),
      Triple(R.drawable.ic_lock, "Privacy policy", InfoPage.PRIVACY),
      Triple(R.drawable.ic_list, "Licence and libraries", InfoPage.LIBRARIES),
    )
    pages.forEachIndexed { i, (icon, title, page) -> WizardRow(icon, title, null, i, pages.size, { onOpen(page) }) }
    Spacer(Modifier.height(14.dp))
    Surface(
      shape = MaterialTheme.shapes.extraLarge,
      color = if (accepted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
      Row(
        Modifier
          .fillMaxWidth()
          .toggleable(value = accepted, role = Role.Checkbox, onValueChange = onAccepted)
          .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Checkbox(checked = accepted, onCheckedChange = null)
        Text("I agree to the policies", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
      }
    }
  }
}

@Composable
private fun RestorePage(restoring: Boolean, message: String?, onFile: () -> Unit) {
  WizardPage(R.drawable.ic_paste, MaterialShapes.Sunny.toShape(), "Bring your providers", "Restore a backup file, or skip.") {
    WizardRow(R.drawable.ic_paste, "Restore from backup", "Choose a file", 0, 1, if (restoring) null else onFile)
    if (restoring) {
      LoadingIndicator(Modifier.align(Alignment.CenterHorizontally).padding(top = 24.dp))
      Text(
        "Restoring…",
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
      )
    } else if (message != null) {
      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.padding(top = 14.dp),
      ) {
        Text(message, Modifier.fillMaxWidth().padding(20.dp), style = MaterialTheme.typography.titleMedium)
      }
    }
  }
}

@Composable
private fun LookPage() {
  val context = LocalContext.current.applicationContext
  val scope = rememberCoroutineScope()
  val theme by remember { context.themeMode() }.collectAsStateWithLifecycle(ThemeMode.SYSTEM)
  val accent by remember { context.accentScheme() }.collectAsStateWithLifecycle(AccentScheme.MATERIAL_YOU)
  val amoled by remember { context.amoledBlack() }.collectAsStateWithLifecycle(false)
  WizardPage(R.drawable.ic_brightness, MaterialShapes.Flower.toShape(), "Pick a look", null) {
    GroupedItem(0, 3, Modifier.fillMaxWidth()) {
      Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Theme", style = MaterialTheme.typography.bodyLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
          ThemeMode.entries.forEachIndexed { i, mode ->
            SegmentedButton(
              selected = mode == theme,
              onClick = { scope.launch { context.setThemeMode(mode) } },
              shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size),
            ) { Text(mode.label) }
          }
        }
      }
    }
    GroupedItem(1, 3, Modifier.fillMaxWidth()) {
      AccentPicker(accent) { scope.launch { context.setAccentScheme(it) } }
    }
    GroupedItem(2, 3, Modifier.fillMaxWidth()) {
      Row(
        Modifier
          .fillMaxWidth()
          .toggleable(value = amoled, role = Role.Switch) { scope.launch { context.setAmoledBlack(it) } }
          .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Text("Pure black", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = amoled, onCheckedChange = null)
      }
    }
  }
}

@Composable
private fun AllowPage() {
  val context = LocalContext.current
  var recheck by remember { mutableIntStateOf(0) }
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  DisposableEffect(lifecycle) {
    val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) recheck++ }
    lifecycle.addObserver(observer)
    onDispose { lifecycle.removeObserver(observer) }
  }
  val notifications = remember(recheck) { Build.VERSION.SDK_INT < 33 || notificationsAllowed(context) }
  val unrestricted = remember(recheck) { batteryUnrestricted(context) }
  val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { recheck++ }

  WizardPage(R.drawable.ic_refresh, MaterialShapes.Cookie6Sided.toShape(), "Stay up to date", "Optional. Keeps playlists fresh in the background.") {
    WizardRow(R.drawable.ic_info, "Notifications", "Playback controls and update alerts", 0, 2, null) {
      AllowAction(notifications) { askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }
    WizardRow(R.drawable.ic_refresh, "No battery limits", "Lets updates run while asleep", 1, 2, null) {
      AllowAction(unrestricted) { requestBatteryUnrestricted(context) }
    }
  }
}

@Composable
private fun AllowAction(granted: Boolean, onAllow: () -> Unit) {
  if (granted) {
    Icon(painterResource(R.drawable.ic_check), "Allowed", tint = MaterialTheme.colorScheme.primary)
  } else {
    FilledTonalButton(onClick = onAllow, shapes = ButtonDefaults.shapes()) { Text("Allow") }
  }
}
