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
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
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
import np.com.sunilpr.nil.data.POLICY_VERSION
import np.com.sunilpr.nil.data.ThemeMode
import np.com.sunilpr.nil.data.accentScheme
import np.com.sunilpr.nil.data.amoledBlack
import np.com.sunilpr.nil.data.setAcceptedPolicyVersion
import np.com.sunilpr.nil.data.setAccentScheme
import np.com.sunilpr.nil.data.setAmoledBlack
import np.com.sunilpr.nil.data.setAskedBattery
import np.com.sunilpr.nil.data.setAskedNotifications
import np.com.sunilpr.nil.data.setThemeMode
import np.com.sunilpr.nil.data.themeMode
import np.com.sunilpr.nil.data.AccentScheme
import np.com.sunilpr.nil.ui.QrImportDialog
import np.com.sunilpr.nil.ui.rememberBackupFileImporter
import np.com.sunilpr.nil.ui.batteryUnrestricted
import np.com.sunilpr.nil.ui.notificationsAllowed
import np.com.sunilpr.nil.ui.requestBatteryUnrestricted
import np.com.sunilpr.nil.ui.settings.AccentPicker
import np.com.sunilpr.nil.ui.settings.InfoPage
import np.com.sunilpr.nil.ui.settings.InfoSheet

private enum class Step { WELCOME, POLICY, RESTORE, LOOK, ALLOW }

/**
 * First run: welcome, usage policy and privacy (must be accepted), optional restore, look and feel, and the two optional permissions.
 * Shown again whenever [POLICY_VERSION] is raised, or from Settings, About.
 */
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
  // Held here, not in the page, so a running restore is not cancelled by the page leaving the screen.
  var restoring by remember { mutableStateOf(false) }
  var restoreMessage by rememberSaveable { mutableStateOf<String?>(null) }
  var qrImport by rememberSaveable { mutableStateOf(false) }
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
          Step.RESTORE -> RestorePage(restoring, restoreMessage, importBackup) { qrImport = true }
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
                // Whatever was chosen on the permission page is final, so the old start-up prompts stay quiet.
                context.setAskedNotifications()
                context.setAskedBattery()
                context.setAcceptedPolicyVersion(POLICY_VERSION)
              }
            }
          },
          enabled = (step != Step.POLICY || accepted) && !restoring,
          shapes = ButtonDefaults.shapes(),
        ) {
          Text(
            when (step) {
              Step.WELCOME -> "Get started"
              Step.POLICY -> "Accept and continue"
              Step.RESTORE -> if (restoreMessage == null) "Skip" else "Continue"
              Step.LOOK -> "Continue"
              Step.ALLOW -> "Finish"
            },
          )
        }
      }
    }
  }
  info?.let { InfoSheet(it, onDismiss = { info = null }) }
  if (qrImport) QrImportDialog(onDone = { restoreMessage = it }) { qrImport = false }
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

/** Scrolling page body, centred and limited in width so it also reads well on tablets and in landscape. */
@Composable
private fun PageBody(content: @Composable ColumnScope.() -> Unit) {
  Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
      Modifier
        .widthIn(max = 560.dp)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
      content = content,
    )
  }
}

@Composable
private fun WelcomePage() {
  PageBody {
    Hero(Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp))
    Text(
      "Welcome to Nil Player",
      style = MaterialTheme.typography.headlineLarge,
      fontWeight = FontWeight.Bold,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth(),
    )
    Text(
      "A free, ad-free player for your own M3U playlists. Setup takes under a minute.",
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth(),
    )
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer) {
      Column(Modifier.padding(vertical = 8.dp)) {
        FeatureRow(R.drawable.ic_list, "Your playlists", "Add M3U links or files and keep them organised as providers.")
        FeatureRow(R.drawable.ic_play, "Plays almost anything", "HLS, DASH, SmoothStreaming, RTSP, RTMP and files, with Widevine, PlayReady and ClearKey.")
        FeatureRow(R.drawable.ic_lock, "Private by design", "No accounts, ads or tracking. Nothing leaves your phone except the streams you open.")
      }
    }
  }
}

@Composable
private fun FeatureRow(@DrawableRes icon: Int, title: String, text: String) {
  Row(
    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(16.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
    }
    Column(Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleMedium)
      Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
private fun PolicyPage(accepted: Boolean, onAccepted: (Boolean) -> Unit, onOpen: (InfoPage) -> Unit) {
  val usage = stringArrayResource(R.array.usage_policy)
  val privacy = stringArrayResource(R.array.privacy_summary)
  PageBody {
    Text("Usage policy", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer) {
      Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        usage.forEachIndexed { i, line -> NumberedLine(i + 1, line) }
      }
    }
    Text("Privacy in short", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp))
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer) {
      Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        privacy.forEach { line ->
          Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(painterResource(R.drawable.ic_check), null, tint = MaterialTheme.colorScheme.primary)
            Text(line, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
          }
        }
      }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedButton(onClick = { onOpen(InfoPage.DISCLAIMER) }, modifier = Modifier.fillMaxWidth()) { Text("Read the full usage policy") }
      OutlinedButton(onClick = { onOpen(InfoPage.PRIVACY) }, modifier = Modifier.fillMaxWidth()) { Text("Read the full privacy policy") }
      OutlinedButton(onClick = { onOpen(InfoPage.LICENCE) }, modifier = Modifier.fillMaxWidth()) { Text("Licence (GPL-3.0)") }
      OutlinedButton(onClick = { onOpen(InfoPage.LIBRARIES) }, modifier = Modifier.fillMaxWidth()) { Text("Open source libraries") }
    }
    Surface(
      shape = MaterialTheme.shapes.extraLarge,
      color = if (accepted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
      Row(
        Modifier
          .fillMaxWidth()
          .toggleable(value = accepted, role = Role.Checkbox, onValueChange = onAccepted)
          .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Checkbox(checked = accepted, onCheckedChange = null)
        Text(
          "I have read and accept the usage policy and privacy policy, and I will only add content I have the right to watch.",
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun NumberedLine(number: Int, text: String) {
  Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Box(
      Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Text("$number", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
    Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
  }
}

@Composable
private fun RestorePage(restoring: Boolean, message: String?, onFile: () -> Unit, onQr: () -> Unit) {
  PageBody {
    Text("Bring your providers", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    Text(
      "Used Nil Player before? Restore from a backup file or from your other phone. New here? Tap Skip.",
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    RestoreCard(R.drawable.ic_list, "Restore from backup", "Choose a backup file saved from Nil Player.", !restoring, onFile)
    RestoreCard(R.drawable.ic_qr, "Set up with QR", "On the other phone open Settings, Export via QR, then scan it here.", !restoring, onQr)
    if (restoring) {
      LoadingIndicator(Modifier.align(Alignment.CenterHorizontally))
      Text("Restoring. This can take a while.", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    } else if (message != null) {
      Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primaryContainer) {
        Text(message, Modifier.fillMaxWidth().padding(20.dp), style = MaterialTheme.typography.titleMedium)
      }
    }
  }
}

@Composable
private fun RestoreCard(@DrawableRes icon: Int, title: String, text: String, enabled: Boolean, onClick: () -> Unit) {
  Surface(
    onClick = onClick,
    enabled = enabled,
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.surfaceContainer,
  ) {
    FeatureRow(icon, title, text)
  }
}

@Composable
private fun LookPage() {
  val context = LocalContext.current.applicationContext
  val scope = rememberCoroutineScope()
  val theme by remember { context.themeMode() }.collectAsStateWithLifecycle(ThemeMode.SYSTEM)
  val accent by remember { context.accentScheme() }.collectAsStateWithLifecycle(AccentScheme.MATERIAL_YOU)
  val amoled by remember { context.amoledBlack() }.collectAsStateWithLifecycle(false)
  PageBody {
    Text("Make it yours", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    Text(
      "The colours change as you pick them. You can change all of this later in Settings.",
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer) {
      Column(Modifier.padding(vertical = 8.dp)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
        AccentPicker(accent) { scope.launch { context.setAccentScheme(it) } }
        Row(
          Modifier
            .fillMaxWidth()
            .toggleable(value = amoled, role = Role.Switch) { scope.launch { context.setAmoledBlack(it) } }
            .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Column(Modifier.weight(1f)) {
            Text("Amoled black", style = MaterialTheme.typography.bodyLarge)
            Text("Pure black background in dark theme", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Switch(checked = amoled, onCheckedChange = null)
        }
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

  PageBody {
    Text("Stay up to date", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    Text(
      "Both of these are optional. They only help playlists update on their own while the phone sleeps.",
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    PermissionCard(
      icon = R.drawable.ic_info,
      title = "Notifications",
      text = "Shows the playback controls and tells you when a playlist update fails.",
      granted = notifications,
      onAllow = { askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) },
    )
    PermissionCard(
      icon = R.drawable.ic_refresh,
      title = "Run without battery limits",
      text = "Stops Android from delaying automatic playlist updates.",
      granted = unrestricted,
      onAllow = { requestBatteryUnrestricted(context) },
    )
    Text(
      "You can change both later in Settings, Background updates.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun PermissionCard(@DrawableRes icon: Int, title: String, text: String, granted: Boolean, onAllow: () -> Unit) {
  Surface(
    shape = MaterialTheme.shapes.extraLarge,
    color = if (granted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
  ) {
    Row(
      Modifier.fillMaxWidth().padding(20.dp),
      horizontalArrangement = Arrangement.spacedBy(16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(painterResource(icon), null)
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(text, style = MaterialTheme.typography.bodyMedium)
      }
      if (granted) {
        Icon(painterResource(R.drawable.ic_check), "Allowed")
      } else {
        FilledTonalButton(onClick = onAllow, shapes = ButtonDefaults.shapes()) { Text("Allow") }
      }
    }
  }
}

/** A slowly turning scalloped "cookie" behind the app mark, in the Material 3 Expressive style. */
@Composable
private fun Hero(modifier: Modifier = Modifier) {
  val spin = rememberInfiniteTransition(label = "hero spin")
  val angle by spin.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(tween(30_000, easing = LinearEasing)),
    label = "hero angle",
  )
  Box(modifier.size(168.dp), contentAlignment = Alignment.Center) {
    Box(
      Modifier
        .fillMaxSize()
        .graphicsLayer { rotationZ = angle }
        .background(MaterialTheme.colorScheme.primaryContainer, CookieShape(lobes = 9, depth = 0.05f)),
    )
    Box(
      Modifier.size(88.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
      contentAlignment = Alignment.Center,
    ) {
      Icon(painterResource(R.drawable.ic_play), null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(48.dp))
    }
  }
}

private class CookieShape(private val lobes: Int, private val depth: Float) : Shape {
  override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
    val radius = min(size.width, size.height) / 2f
    val cx = size.width / 2f
    val cy = size.height / 2f
    val points = 270
    val path = Path()
    for (i in 0..points) {
      val t = i / points.toFloat() * 2f * PI.toFloat()
      val r = radius * (1f - depth + depth * cos(lobes * t))
      val x = cx + r * cos(t)
      val y = cy + r * sin(t)
      if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return Outline.Generic(path)
  }
}
