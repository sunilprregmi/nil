package np.com.sunilpr.nil.player

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.View

private val handler = Handler(Looper.getMainLooper())

internal fun copyFrame(view: View?, bitmap: Bitmap, done: (Boolean) -> Unit) {
  val surfaceView = view as? SurfaceView
  if (surfaceView == null || !surfaceView.holder.surface.isValid) return done(false)
  try {
    PixelCopy.request(surfaceView, bitmap, { done(it == PixelCopy.SUCCESS) }, handler)
  } catch (_: Exception) {
    done(false)
  }
}
