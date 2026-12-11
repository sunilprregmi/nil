package np.com.sunilpr.nil.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

enum class AppIcon(val label: String, private val alias: String) {
  DYNAMIC("Material You (default)", "LauncherDynamic"),
  MAIN("Main", "LauncherMain"),
  WHITE("White", "LauncherWhite"),
  BLACK("Black", "LauncherBlack"),
  CALENDAR("Calendar", "LauncherCalendar"),
  GALLERY("Gallery", "LauncherGallery");

  fun component(context: Context) = ComponentName(context.packageName, "np.com.sunilpr.nil.$alias")

  companion object {
    fun current(context: Context): AppIcon {
      val pm = context.packageManager
      return entries.firstOrNull { icon ->
        pm.getComponentEnabledSetting(icon.component(context)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
      } ?: DYNAMIC
    }

    fun apply(context: Context, icon: AppIcon) {
      val pm = context.packageManager
      pm.setComponentEnabledSetting(icon.component(context), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
      entries.filter { it != icon }.forEach {
        pm.setComponentEnabledSetting(it.component(context), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
      }
    }
  }
}
