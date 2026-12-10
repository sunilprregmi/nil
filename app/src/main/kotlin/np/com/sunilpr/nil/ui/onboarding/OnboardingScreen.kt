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
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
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
import np.com.sunilpr.nil.data.Backup
import np.com.sunilpr.nil.data.RestoreState
import np.com.sunilpr.nil.data.POLICY_VERSION
import np.com.sunilpr.nil.data.ThemeMode
import np.com.sunilpr.nil.data.accentScheme
import np.com.sunilpr.nil.data.amoledBlack
import np.com.sunilpr.nil.data.hideHomeAddProvider
import np.com.sunilpr.nil.data.setAccentScheme
import np.com.sunilpr.nil.data.setHideHomeAddProvider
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
    val phase by animateFloatAsState(index.toFloat(), spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessLow), label = "backdrop")
    WelcomeBackdrop(phase, if (step == Step.WELCOME) 1f else 0.55f)
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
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
              Step.WELCOME -> "Get started"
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
private fun WelcomeBackdrop(phase: Float, strength: Float) {
  val wave = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f * strength)
  val arc = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f * strength)
  Canvas(Modifier.fillMaxSize()) {
    val stroke = Stroke(width = 2.dp.toPx())
    val lobes = 12
    val radius = size.width * 0.52f
    val cx = size.width * (0.5f + 0.18f * sin(phase * 0.9f))
    val cy = size.height * 0.02f
    val path = Path()
    val points = 360
    for (i in 0..points) {
      val t = i / points.toFloat() * 2f * PI.toFloat()
      val r = radius * (1f - 0.05f + 0.05f * cos(lobes * t))
      val x = cx + r * cos(t)
      val y = cy + r * sin(t)
      if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, wave, style = stroke)
    val shift = size.width * 0.12f * sin(phase * 0.7f)
    drawOval(arc, Offset(-size.width * 0.55f + shift, size.height * 0.29f), Size(size.width * 2.1f, size.height * 0.95f), style = stroke)
    drawOval(arc, Offset(-size.width * 1.1f - shift, size.height * 0.80f), Size(size.width * 1.7f, size.height * 0.75f), style = stroke)
  }
}

@Composable
private fun WizardPage(
  @DrawableRes icon: Int,
  title: String,
  subtitle: String?,
  content: @Composable ColumnScope.() -> Unit = {},
) {
  BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
    val minHeight = maxHeight
    Column(
      Modifier
        .widthIn(max = 560.dp)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState(), reverseScrolling = true)
        .heightIn(min = minHeight)
        .padding(horizontal = 24.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.Bottom,
    ) {
      Icon(painterResource(icon), null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
      Text(
        title,
        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Normal),
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
      )
      if (subtitle != null) {
        Text(
          subtitle,
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
      }
      Spacer(Modifier.height(24.dp))
      Column(verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
    }
  }
}

@Composable
private fun WelcomePage() {
  Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), verticalArrangement = Arrangement.Bottom) {
    Text(
      "Welcome to\nNil Player",
      style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Normal),
      modifier = Modifier.padding(bottom = 32.dp),
    )
    WelcomeLine(R.drawable.ic_play, "Plays almost anything")
    WelcomeLine(R.drawable.ic_lock, "Free, no ads, no accounts")
    Spacer(Modifier.height(16.dp))
  }
}

@Composable
private fun WelcomeLine(@DrawableRes icon: Int, text: String) {
  Row(
    Modifier.fillMaxWidth().padding(vertical = 14.dp),
    horizontalArrangement = Arrangement.spacedBy(24.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary)
    Text(text, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal))
  }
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
      Icon(painterResource(icon), null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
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
  WizardPage(R.drawable.ic_lock, "Before you start", "Only add content you have the right to watch.") {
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
  val context = LocalContext.current.applicationContext
  val scope = rememberCoroutineScope()
  val hideAdd by remember { context.hideHomeAddProvider() }.collectAsStateWithLifecycle(false)
  WizardPage(R.drawable.ic_paste, "Bring your providers", "Restore a backup file, or skip.") {
    WizardRow(R.drawable.ic_paste, "Restore from backup", "Choose a file", 0, 1, if (restoring) null else onFile)
    if (restoring) {
      val state by Backup.state.collectAsStateWithLifecycle()
      val running = state as? RestoreState.Running
      val target = if (running != null && running.total > 0) running.done / running.total.toFloat() else 0f
      val progress by animateFloatAsState(target, tween(400), label = "restore progress")
      Column(Modifier.fillMaxWidth().padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          if (running != null && running.total > 0) "Restoring ${running.done} of ${running.total}" else "Reading backup",
          style = MaterialTheme.typography.bodyLarge,
        )
        if (running != null && running.total > 0) {
          LinearWavyProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        } else {
          LinearWavyProgressIndicator(Modifier.fillMaxWidth())
        }
      }
    } else if (message != null) {
      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.padding(top = 14.dp),
      ) {
        Text(message, Modifier.fillMaxWidth().padding(20.dp), style = MaterialTheme.typography.titleMedium)
      }
      Spacer(Modifier.height(14.dp))
      WizardRow(
        R.drawable.ic_add,
        "Hide add button",
        "Use launcher shortcut instead",
        0,
        1,
        { scope.launch { context.setHideHomeAddProvider(!hideAdd) } },
        trailing = { Switch(checked = hideAdd, onCheckedChange = null) },
      )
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
  WizardPage(R.drawable.ic_brightness, "Pick a look", null) {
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

  WizardPage(R.drawable.ic_refresh, "Stay up to date", "Optional. Keeps playlists fresh in the background.") {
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
