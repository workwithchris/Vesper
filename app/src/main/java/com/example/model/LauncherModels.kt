package com.example.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap

enum class AppIconShapeProfile {
  SYSTEM_ADAPTIVE,
  CIRCULAR,
  ROUNDED_RECT,
  CUSTOM_SILHOUETTE,
}

@Immutable
data class AppInfo(
  val label: String,
  val packageName: String,
  val activityName: String,
  val icon: ImageBitmap?,
  val isAdaptiveIcon: Boolean = false,
  val originalLabel: String = label,
  val dailyLaunchCount: Int = 0,
  val isMindfulPaused: Boolean = false,
  val isWorkProfile: Boolean = false,
  val userSerialNumber: Long = 0L,
  val appCategory: Int = -1,
  val isSystemApp: Boolean = false,
  val shapeProfile: AppIconShapeProfile =
    if (isAdaptiveIcon) AppIconShapeProfile.SYSTEM_ADAPTIVE
    else AppIconShapeProfile.CUSTOM_SILHOUETTE,
  val adaptiveForegroundIcon: ImageBitmap? = null,
  val adaptiveAccentArgb: Int? = null,
  val hasMonochromeLayer: Boolean = false,
) {
  val componentKey: String
    get() =
      if (userSerialNumber == 0L) "$packageName/$activityName"
      else "$packageName/$activityName#$userSerialNumber"

  val initialLetter: Char
    get() {
      val first = label.trim().firstOrNull()?.uppercaseChar() ?: return '#'
      return if (first in 'A'..'Z') first else '#'
    }
}

@Immutable
data class AppShortcutItem(
  val id: String,
  val packageName: String,
  val shortLabel: String,
  val appLabel: String,
)

@Immutable
data class AppFolder(
  val id: String,
  val name: String,
  val componentKeys: List<String>,
)

@Immutable
data class WeatherLocation(
  val name: String,
  val region: String,
  val latitude: Double,
  val longitude: Double,
) {
  companion object {
    val MIAMI_DEFAULT =
      WeatherLocation(
        name = "Miami",
        region = "Florida, US",
        latitude = 25.7617,
        longitude = -80.1918,
      )
  }
}

enum class HomeGestureAction(val label: String) {
  NONE("None"),
  OPEN_CAMERA("Launch Camera"),
  OPEN_DIALER("Launch Phone"),
  OPEN_SEARCH("Search apps"),
  OPEN_DRAWER("Open All apps"),
  EXPAND_NOTIFICATIONS("Notification shade"),
  TOGGLE_FOCUS_MODE("Toggle Focus mode");

  companion object {
    fun fromName(name: String?, default: HomeGestureAction): HomeGestureAction =
      entries.firstOrNull { it.name == name } ?: default
  }
}

enum class ShakeGestureAction(val label: String) {
  NONE("Off"),
  TOGGLE_FLASHLIGHT("Toggle flashlight"),
  TOGGLE_FOCUS_MODE("Toggle Focus mode"),
  OPEN_DRAWER_SEARCH("Quick search"),
  OPEN_QUICK_CALC("Quick calculator");

  companion object {
    fun fromName(
      name: String?,
      default: ShakeGestureAction = NONE,
    ): ShakeGestureAction = entries.firstOrNull { it.name == name } ?: default
  }
}

enum class BarometerTrend(val label: String) {
  STEADY("Steady"),
  RISING("Rising"),
  FALLING("Falling"),
}

enum class HomeMode(
  val label: String,
  val subtitle: String,
  val accentOverride: AccentOption?,
  val enablesFocusShield: Boolean,
) {
  DEFAULT("Default", "Your regular home setup", null, false),
  DEEP_WORK("Work", "Focus shield & work apps", AccentOption.BLUE, true),
  CALM("Calm", "Minimal distractions", AccentOption.EMERALD, false),
  WEEKEND("Weekend", "Leisure & personal apps", AccentOption.ORANGE, false);

  companion object {
    fun fromName(name: String?): HomeMode =
      entries.firstOrNull { it.name == name } ?: DEFAULT
  }
}

enum class ThemeMode(val label: String) {
  SYSTEM("System"),
  DARK("Dark"),
  LIGHT("Light");

  companion object {
    fun fromName(name: String?): ThemeMode =
      entries.firstOrNull { it.name == name } ?: SYSTEM
  }
}

enum class AccentOption(
  val label: String,
  val primaryColor: Color,
) {
  MONO("Mono", Color(0xFFEDEDED)),
  EMERALD("Emerald", Color(0xFF3AD18D)),
  PURPLE("Purple", Color(0xFF9B5DE5)),
  BLUE("Blue", Color(0xFF3B9EFF)),
  ORANGE("Orange", Color(0xFFFF922B));

  fun resolvedPrimary(isDark: Boolean): Color =
    if (this == MONO && !isDark) Color(0xFF171717) else primaryColor

  companion object {
    fun fromName(name: String?): AccentOption =
      entries.firstOrNull { it.name == name } ?: EMERALD
  }
}

enum class ScrollSpeed(
  val label: String,
  val scrollMultiplier: Float,
) {
  SLOW("Slow", 0.65f),
  NORMAL("Normal", 1.0f),
  FAST("Fast", 1.55f);

  companion object {
    fun fromName(name: String?): ScrollSpeed =
      entries.firstOrNull { it.name == name } ?: NORMAL
  }
}

enum class AdaptiveIconShape(val label: String) {
  SYSTEM("System"),
  ROUNDED_SQUARE("Rounded"),
  SQUIRCLE("Squircle"),
  CIRCLE("Circle"),
  TEARDROP("Teardrop");

  companion object {
    fun fromName(name: String?): AdaptiveIconShape =
      entries.firstOrNull { it.name == name } ?: ROUNDED_SQUARE
  }
}

enum class ClockStyle(val label: String) {
  NEON_HORIZON("Neon Horizon"),
  MONO_TERMINAL("Mono Terminal"),
  MINIMAL_EDITORIAL("Editorial");

  companion object {
    fun fromName(name: String?): ClockStyle =
      entries.firstOrNull { it.name == name } ?: NEON_HORIZON
  }
}

enum class ClockFormatPreference(val label: String) {
  SYSTEM("System"),
  HOUR_12("12-hour"),
  HOUR_24("24-hour");

  companion object {
    fun fromName(name: String?): ClockFormatPreference =
      entries.firstOrNull { it.name == name } ?: SYSTEM
  }
}

enum class TemperatureUnit(val label: String, val symbol: String) {
  CELSIUS("Celsius (°C)", "°C"),
  FAHRENHEIT("Fahrenheit (°F)", "°F");

  fun convert(celsius: Int): Int =
    when (this) {
      CELSIUS -> celsius
      FAHRENHEIT -> ((celsius * 9.0 / 5.0) + 32.0).toInt()
    }

  fun formatShort(celsius: Int): String = "${convert(celsius)}°"

  fun formatWithUnit(celsius: Int): String = "${convert(celsius)}$symbol"

  companion object {
    fun fromName(name: String?): TemperatureUnit =
      entries.firstOrNull { it.name == name } ?: CELSIUS
  }
}

@Immutable
data class DailyForecastDay(
  val dayLabel: String,
  val minTempCelsius: Int,
  val maxTempCelsius: Int,
  val effectType: WeatherEffectType,
)

@Immutable
data class SettingsSearchTarget(
  val id: String,
  val title: String,
  val subtitle: String,
  val sectionKey: String,
  val keywords: List<String>,
)

enum class AppLayoutStyle(val label: String) {
  LIST("List"),
  GRID("Grid");

  companion object {
    fun fromName(
      name: String?,
      default: AppLayoutStyle = LIST,
    ): AppLayoutStyle = entries.firstOrNull { it.name == name } ?: default
  }
}

enum class DrawerProfileFilter(val label: String) {
  ALL("All"),
  PERSONAL("Personal"),
  WORK("Work"),
}

enum class TimeOfDayBucket(val label: String) {
  MORNING("Morning"),
  AFTERNOON("Afternoon"),
  EVENING("Evening");

  companion object {
    fun fromHour(hourOfDay: Int): TimeOfDayBucket =
      when (hourOfDay) {
        in 5..11 -> MORNING
        in 12..17 -> AFTERNOON
        else -> EVENING
      }
  }
}

@Immutable
data class CalendarEventPreview(
  val id: Long,
  val title: String,
  val startTimeMillis: Long,
  val endTimeMillis: Long,
)

@Immutable
data class MindfulInsights(
  val totalLaunchesToday: Int = 0,
  val stayedPresentToday: Int = 0,
  val continuedAnywayToday: Int = 0,
  val topLaunchedApps: List<Pair<AppInfo, Int>> = emptyList(),
)

enum class StickyNoteColor(
  val label: String,
  val tintColor: Color,
) {
  AMBER("Amber", Color(0xFFFFB26B)),
  EMERALD("Mint", Color(0xFF3AD18D)),
  CYAN("Sky", Color(0xFF4FB3FF)),
  CORAL("Coral", Color(0xFFFF6B6B)),
  VIOLET("Iris", Color(0xFF9B5DE5));

  companion object {
    fun fromName(name: String?): StickyNoteColor =
      entries.firstOrNull { it.name == name } ?: AMBER
  }
}

@Immutable
data class StickyNoteItem(
  val id: String,
  val text: String,
  val color: StickyNoteColor = StickyNoteColor.AMBER,
  val isPinned: Boolean = false,
  val updatedAtMillis: Long = 0L,
)

@Immutable
data class DailyTaskItem(
  val id: String,
  val title: String,
  val isDone: Boolean = false,
)

@Immutable
data class LauncherSettings(
  val themeMode: ThemeMode = ThemeMode.DARK,
  val accent: AccentOption = AccentOption.EMERALD,
  val iconShape: AdaptiveIconShape = AdaptiveIconShape.SYSTEM,
  val respectIndividualIconShapes: Boolean = true,
  val coastalBackdropEnabled: Boolean = true,
  val alphabetIndexEnabled: Boolean = true,
  val hideAppLabels: Boolean = false,
  val appLayoutStyle: AppLayoutStyle = AppLayoutStyle.LIST,
  val drawerLayoutStyle: AppLayoutStyle = AppLayoutStyle.GRID,
  val scrollSpeed: ScrollSpeed = ScrollSpeed.NORMAL,
  val hapticFeedbackEnabled: Boolean = true,
  val favoriteComponentKeys: List<String> = emptyList(),
  val folders: List<AppFolder> = emptyList(),
  val hiddenComponentKeys: Set<String> = emptySet(),
  val customAppLabels: Map<String, String> = emptyMap(),
  val mindfulPauseEnabled: Boolean = true,
  val mindfulPausedComponentKeys: Set<String> = emptySet(),
  val showDailyLaunchCounts: Boolean = false,
  val calendarPreviewEnabled: Boolean = false,
  val reducedMotionEnabled: Boolean = false,
  val useDeviceLocation: Boolean = true,
  val weatherLocation: WeatherLocation = WeatherLocation.MIAMI_DEFAULT,
  val swipeLeftAction: HomeGestureAction = HomeGestureAction.OPEN_CAMERA,
  val swipeRightAction: HomeGestureAction = HomeGestureAction.TOGGLE_FOCUS_MODE,
  val doubleTapAction: HomeGestureAction = HomeGestureAction.OPEN_SEARCH,
  val focusModeManualEnabled: Boolean = false,
  val focusScheduleEnabled: Boolean = false,
  val focusScheduleStartMinutes: Int = 9 * 60,
  val focusScheduleEndMinutes: Int = 17 * 60,
  val focusEssentialComponentKeys: Set<String> = emptySet(),
  val focusTimerDurationMinutes: Int = 25,
  val focusTimerEndMillis: Long = 0L,
  val hasCompletedOnboarding: Boolean = false,
  val clockStyle: ClockStyle = ClockStyle.NEON_HORIZON,
  val showClockSeconds: Boolean = false,
  val showBatteryIndicator: Boolean = true,
  val useSystemWallpaper: Boolean = true,
  val customWallpaperPath: String? = null,
  val wallpaperDimPercent: Int = 40,
  val dailyIntention: String = "",
  val widgetStackEnabled: Boolean = true,
  val autoLaunchSingleMatch: Boolean = false,
  val bottomAlignFavorites: Boolean = false,
  val leftHandedScrubber: Boolean = false,
  val lockHiddenApps: Boolean = false,
  val quickScratchpadText: String = "",
  val stickyNotes: List<StickyNoteItem> = emptyList(),
  val dailyTasks: List<DailyTaskItem> = emptyList(),
  val flipToFocusEnabled: Boolean = false,
  val ambientLightAdaptiveEnabled: Boolean = false,
  val weatherPhysicsShimmerEnabled: Boolean = true,
  val shakeGestureAction: ShakeGestureAction = ShakeGestureAction.NONE,
  val stepCounterEnabled: Boolean = false,
  val dailyStepGoal: Int = 8_000,
  val compassBarometerEnabled: Boolean = true,
  val deskClockModeEnabled: Boolean = false,
  val activeHomeMode: HomeMode = HomeMode.DEFAULT,
  val autoSwitchHomeMode: Boolean = false,
  val workModeFavoriteKeys: List<String> = emptyList(),
  val calmModeFavoriteKeys: List<String> = emptyList(),
  val weekendModeFavoriteKeys: List<String> = emptyList(),
  val windDownEnabled: Boolean = false,
  val windDownStartMinutes: Int = 22 * 60,
  val windDownEndMinutes: Int = 6 * 60,
  val tomorrowPriority: String = "",
  val nowPlayingEnabled: Boolean = true,
  val focusChimesEnabled: Boolean = true,
  val swipeAppShortcutsEnabled: Boolean = true,
  val clockFormat: ClockFormatPreference = ClockFormatPreference.SYSTEM,
  val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
  val notificationBadgesEnabled: Boolean = true,
  val selectedIconPackPackage: String? = null,
  val pinnedWidgetIds: List<Int> = emptyList(),
)

@Immutable
data class AlphabetSection(
  val letter: Char,
  val apps: List<AppInfo>,
)

enum class WeatherEffectType {
  CLEAR_BREEZE,
  HEAT_HAZE,
  CLOUDY,
  RAIN,
  THUNDERSTORM,
}

@Immutable
data class WeatherInfo(
  val temperatureCelsius: Int = 24,
  val apparentTemperatureCelsius: Int = 25,
  val conditionLabel: String = "Mostly clear",
  val locationName: String = "Miami",
  val effectType: WeatherEffectType = WeatherEffectType.CLEAR_BREEZE,
  val cloudCoverPercent: Int = 15,
  val windSpeedKmh: Int = 14,
  val isDay: Boolean = true,
  val isLive: Boolean = false,
  val isRefreshing: Boolean = false,
  val updatedAtMillis: Long = 0L,
  val dailyForecast: List<DailyForecastDay> = emptyList(),
)

@Immutable
data class ResolvedFolder(
  val folder: AppFolder,
  val apps: List<AppInfo>,
)

sealed interface DrawerQuickAction {
  data class DialPhone(val displayNumber: String) : DrawerQuickAction

  data class OpenUrl(val url: String) : DrawerQuickAction
}

@Immutable
data class LauncherUiState(
  val isLoading: Boolean = true,
  val allApps: List<AppInfo> = emptyList(),
  val hiddenApps: List<AppInfo> = emptyList(),
  val allVisibleApps: List<AppInfo> = emptyList(),
  val favoriteApps: List<AppInfo> = emptyList(),
  val homeFolders: List<ResolvedFolder> = emptyList(),
  val filteredDrawerApps: List<AppInfo> = emptyList(),
  val drawerSections: List<AlphabetSection> = emptyList(),
  val matchedShortcuts: List<AppShortcutItem> = emptyList(),
  val drawerQuickAction: DrawerQuickAction? = null,
  val searchQuery: String = "",
  val quickMathResult: String? = null,
  val selectedAppKey: String? = null,
  val settings: LauncherSettings = LauncherSettings(),
  val weather: WeatherInfo = WeatherInfo(),
  val nextCalendarEvent: CalendarEventPreview? = null,
  val pendingMindfulApp: AppInfo? = null,
  val isFocusModeActive: Boolean = false,
  val isDefaultHomeLauncher: Boolean = false,
  val mindfulInsights: MindfulInsights = MindfulInsights(),
  val drawerProfileFilter: DrawerProfileFilter = DrawerProfileFilter.ALL,
  val hasWorkProfileApps: Boolean = false,
  val frequentDrawerApps: List<AppInfo> = emptyList(),
  val activeTimeOfDayBucket: TimeOfDayBucket = TimeOfDayBucket.MORNING,
  val appShortcutsByPackage: Map<String, List<AppShortcutItem>> = emptyMap(),
  val isDetectingLocation: Boolean = false,
  val locationStatusMessage: String? = null,
  val todayStepsCount: Int = 0,
  val isFlipToFocusActive: Boolean = false,
  val barometerTrend: BarometerTrend = BarometerTrend.STEADY,
  val effectiveHomeMode: HomeMode = HomeMode.DEFAULT,
  val isWindDownActive: Boolean = false,
  val badgeCountsByPackage: Map<String, Int> = emptyMap(),
  val matchedSettingsTargets: List<SettingsSearchTarget> = emptyList(),
  val availableIconPacks: List<com.example.data.IconPackInfo> = emptyList(),
)

enum class LauncherDestination {
  HOME,
  ALL_APPS,
  SETTINGS,
}
