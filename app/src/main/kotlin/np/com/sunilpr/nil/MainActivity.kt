package np.com.sunilpr.nil

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import np.com.sunilpr.nil.data.AccentScheme
import np.com.sunilpr.nil.data.POLICY_VERSION
import np.com.sunilpr.nil.data.StartPage
import np.com.sunilpr.nil.data.ThemeMode
import np.com.sunilpr.nil.data.accentScheme
import np.com.sunilpr.nil.data.acceptedPolicyVersion
import np.com.sunilpr.nil.data.amoledBlack
import np.com.sunilpr.nil.data.immersiveMode
import np.com.sunilpr.nil.data.lastProvider
import np.com.sunilpr.nil.data.listOptions
import np.com.sunilpr.nil.data.startPage
import np.com.sunilpr.nil.data.themeMode
import np.com.sunilpr.nil.player.DisplayFixups
import np.com.sunilpr.nil.ui.onboarding.OnboardingScreen
import np.com.sunilpr.nil.ui.theme.ImmersiveState
import np.com.sunilpr.nil.ui.theme.NilPlayerTheme

class MainActivity : ComponentActivity() {
  override fun onStart() {
    super.onStart()
    np.com.sunilpr.nil.data.ParentalLock.onActivityStarted()
  }

  override fun onStop() {
    super.onStop()
    np.com.sunilpr.nil.data.ParentalLock.onActivityStopped(isChangingConfigurations)
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    enableEdgeToEdge()
    if (savedInstanceState == null) handleIntent(intent)
    setContent {
      val theme by remember { themeMode() }.collectAsStateWithLifecycle(null)
      val start by produceState<List<NavKey>?>(null) { value = startStack() }

      val accentPref by remember { accentScheme() }.collectAsStateWithLifecycle(null)
      val amoledPref by remember { amoledBlack() }.collectAsStateWithLifecycle(null)
      val immersive by remember { immersiveMode() }.collectAsStateWithLifecycle(false)
      val policyPref by remember { acceptedPolicyVersion() }.collectAsStateWithLifecycle(null)
      LaunchedEffect(immersive) {
        ImmersiveState.enabled = immersive
        applyImmersive(immersive)
      }

      val mode = theme ?: return@setContent
      val stack = start ?: return@setContent
      val accent: AccentScheme = accentPref ?: return@setContent
      val amoled: Boolean = amoledPref ?: return@setContent
      val acceptedPolicy: Int = policyPref ?: return@setContent
      val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
      }

      LaunchedEffect(dark) {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
      }
      NilPlayerTheme(darkTheme = dark, accent = accent, amoled = amoled) {
        if (acceptedPolicy < POLICY_VERSION) {
          OnboardingScreen()
        } else {
          val listOptions by remember { listOptions() }.collectAsStateWithLifecycle(np.com.sunilpr.nil.data.ListOptions())
          androidx.compose.runtime.CompositionLocalProvider(np.com.sunilpr.nil.ui.LocalListOptions provides listOptions) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { MainNavigation(stack) }
          }
          np.com.sunilpr.nil.ui.PermissionPrompts()
        }
      }
    }
  }

  override fun onNewIntent(intent: android.content.Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleIntent(intent)
  }

  private fun handleIntent(intent: android.content.Intent?) {
    lifecycleScope.launch { Incoming.parse(applicationContext, intent)?.let { Incoming.pending.value = it } }
  }

  private fun applyImmersive(enabled: Boolean) {
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    if (enabled) {
      controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      controller.hide(WindowInsetsCompat.Type.systemBars())
    } else {
      controller.show(WindowInsetsCompat.Type.systemBars())
    }
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (hasFocus && ImmersiveState.enabled) applyImmersive(true)
  }

  override fun onResume() {
    super.onResume()
    DisplayFixups.preferHighRefresh(this)
  }

  private suspend fun startStack(): List<NavKey> {
    if (startPage().first() != StartPage.LAST_PROVIDER) return listOf(Home)
    val id = lastProvider().first() ?: return listOf(Home)
    if ((application as NilApp).repository.getProvider(id) == null) return listOf(Home)
    return listOf(Home, Channels(id))
  }
}
