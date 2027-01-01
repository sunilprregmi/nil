package np.com.sunilpr.nil.player

import android.app.Activity
import android.os.Build
import android.view.View

object DisplayFixups {
  fun forVideo(activity: Activity?, playing: Boolean) {
    if (activity == null) return
    if (!playing) {
      preferHighRefresh(activity)
      return
    }
    try {
      val params = activity.window.attributes
      params.preferredDisplayModeId = 0
      activity.window.attributes = params
      if (Build.VERSION.SDK_INT >= 35) {
        activity.window.decorView.setRequestedFrameRate(View.REQUESTED_FRAME_RATE_CATEGORY_NO_PREFERENCE)
      }
    } catch (_: Exception) {
    }
  }

  fun preferHighRefresh(activity: Activity) {
    try {
      @Suppress("DEPRECATION")
      val display = (if (Build.VERSION.SDK_INT >= 30) activity.display else activity.windowManager.defaultDisplay) ?: return
      val current = display.mode
      val best = display.supportedModes
        .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
        .maxByOrNull { it.refreshRate } ?: return
      val window = activity.window
      val params = window.attributes
      if (params.preferredDisplayModeId != best.modeId) {
        params.preferredDisplayModeId = best.modeId
        window.attributes = params
      }
      if (Build.VERSION.SDK_INT >= 35) {
        window.setFrameRatePowerSavingsBalanced(false)
        window.decorView.setRequestedFrameRate(View.REQUESTED_FRAME_RATE_CATEGORY_HIGH)
      }
    } catch (_: Exception) {
    }
  }
}
