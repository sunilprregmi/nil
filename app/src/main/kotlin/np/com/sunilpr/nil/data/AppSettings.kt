package np.com.sunilpr.nil.data

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

enum class AspectMode(val label: String, val ratio: Float? = null) {
  FIT("Fit"),
  ZOOM("Crop"),
  STRETCH("Stretch"),
  RATIO_16_9("16:9", 16f / 9f),
  RATIO_4_3("4:3", 4f / 3f),
}

/** Material You follows the wallpaper. The rest are fixed colour schemes built from a hue. */
enum class AccentScheme(val label: String, val hue: Float? = null) {
  MATERIAL_YOU("Material You"),
  BLUE("Blue", 217f),
  TEAL("Teal", 174f),
  GREEN("Green", 130f),
  ORANGE("Orange", 28f),
  RED("Red", 4f),
  PINK("Pink", 335f),
  PURPLE("Purple", 275f),
}

enum class StartPage(val label: String) { HOME("Home"), LAST_PROVIDER("Last used provider") }
