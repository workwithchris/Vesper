package com.example.ui.settings

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.BatteryFull
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.BrightnessHigh
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PanToolAlt
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ScreenLockRotation
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.SlowMotionVideo
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.Water
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.media.hasNotificationListenerAccess
import com.example.media.openNotificationListenerSettings
import com.example.model.AccentOption
import com.example.model.AdaptiveIconShape
import com.example.model.AppFolder
import com.example.model.AppInfo
import com.example.model.AppLayoutStyle
import com.example.model.ClockFormatPreference
import com.example.model.ClockStyle
import com.example.model.HomeGestureAction
import com.example.model.HomeMode
import com.example.model.LauncherUiState
import com.example.model.ScrollSpeed
import com.example.model.ShakeGestureAction
import com.example.model.TemperatureUnit
import com.example.model.ThemeMode
import com.example.model.WeatherLocation
import com.example.sensors.hasActivityRecognitionPermission
import com.example.ui.components.BackupRestoreDialog
import com.example.ui.components.FavoriteAppsPickerDialog
import com.example.ui.components.FocusScheduleDialog
import com.example.ui.components.FolderEditorDialog
import com.example.ui.components.HiddenAppsDialog
import com.example.ui.components.MindfulAppsPickerDialog
import com.example.ui.components.MindfulInsightsDialog
import com.example.ui.components.WeatherCityPickerDialog
import com.example.ui.home.HomeModePickerDialog
import com.example.util.FocusAndSearchUtils
import com.example.util.LauncherHapticEvent
import com.example.util.SecurityAuthHelper
import com.example.util.rememberLauncherHaptics
import com.example.data.AppRepository
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
  uiState: LauncherUiState,
  onBack: () -> Unit,
  onSelectThemeMode: (ThemeMode) -> Unit,
  onSelectAccent: (AccentOption) -> Unit,
  onSelectIconShape: (AdaptiveIconShape) -> Unit,
  onToggleCoastalBackdrop: (Boolean) -> Unit,
  onSearchWeatherCities: suspend (String) -> List<WeatherLocation>,
  onSelectWeatherLocation: (WeatherLocation) -> Unit,
  onSaveFavorites: (List<AppInfo>) -> Unit,
  onSaveFolder: (existingId: String?, name: String, apps: List<AppInfo>) -> Unit,
  onDeleteFolder: (folderId: String) -> Unit,
  onUnhideApp: (AppInfo) -> Unit,
  onToggleAlphabetIndex: (Boolean) -> Unit,
  onToggleHideLabels: (Boolean) -> Unit,
  onSelectSwipeLeftAction: (HomeGestureAction) -> Unit,
  onSelectSwipeRightAction: (HomeGestureAction) -> Unit,
  onSelectDoubleTapAction: (HomeGestureAction) -> Unit,
  onToggleFocusModeManual: (Boolean) -> Unit,
  onSaveFocusSchedule: (Boolean, Int, Int) -> Unit,
  onSaveFocusEssentials: (List<AppInfo>) -> Unit,
  onSelectFocusTimerDuration: (Int) -> Unit,
  onToggleMindfulPause: (Boolean) -> Unit,
  onSaveMindfulApps: (List<AppInfo>) -> Unit,
  onToggleDailyLaunchCounts: (Boolean) -> Unit,
  onToggleCalendarPreview: (Boolean) -> Unit,
  onSelectScrollSpeed: (ScrollSpeed) -> Unit,
  onToggleHapticFeedback: (Boolean) -> Unit,
  onToggleReducedMotion: (Boolean) -> Unit,
  onCreateDefaultHomeRoleIntent: () -> Intent?,
  onOpenHomeLauncherSettings: () -> Unit,
  onDefaultLauncherResult: () -> Unit,
  onReplayWelcomeSetup: () -> Unit,
  onResetLayout: () -> Unit,
  onExportBackupJson: () -> String = { "" },
  onImportBackupJson: suspend (String) -> Boolean = { false },
  modifier: Modifier = Modifier,
  onSelectClockStyle: (ClockStyle) -> Unit = {},
  onToggleClockSeconds: (Boolean) -> Unit = {},
  onToggleBatteryIndicator: (Boolean) -> Unit = {},
  onPickCustomWallpaper: (Uri) -> Unit = {},
  onClearCustomWallpaper: () -> Unit = {},
  onChangeWallpaperDimPercent: (Int) -> Unit = {},
  onToggleWidgetStack: (Boolean) -> Unit = {},
  onAutoCategorizeFolders: ((Int) -> Unit) -> Unit = {},
  onToggleAutoLaunchSingleMatch: (Boolean) -> Unit = {},
  onToggleBottomAlignFavorites: (Boolean) -> Unit = {},
  onToggleLeftHandedScrubber: (Boolean) -> Unit = {},
  onToggleLockHiddenApps: (Boolean) -> Unit = {},
  onPickCustomWallpaperWithTarget: (Uri, AppRepository.WallpaperTarget, (String) -> Unit) -> Unit =
    { uri, _, onDone ->
      onPickCustomWallpaper(uri)
      onDone("Wallpaper updated")
    },
  onApplyMiamiSunsetWallpaper: (AppRepository.WallpaperTarget, (String) -> Unit) -> Unit =
    { _, _ -> },
  onUsePhoneSystemWallpaper: () -> Unit = onClearCustomWallpaper,
  onOpenSystemWallpaperPicker: () -> Boolean = { false },
  onToggleRespectIndividualShapes: (Boolean) -> Unit = {},
  onToggleUseDeviceLocation: (Boolean) -> Unit = {},
  onUseDeviceLocation: () -> Unit = {},
  onSelectAppLayoutStyle: (AppLayoutStyle) -> Unit = {},
  onSelectDrawerLayoutStyle: (AppLayoutStyle) -> Unit = {},
  onToggleFlipToFocus: (Boolean) -> Unit = {},
  onToggleAmbientLightAdaptive: (Boolean) -> Unit = {},
  onToggleWeatherPhysicsShimmer: (Boolean) -> Unit = {},
  onSelectShakeGestureAction: (ShakeGestureAction) -> Unit = {},
  onToggleStepCounter: (Boolean) -> Unit = {},
  onSelectDailyStepGoal: (Int) -> Unit = {},
  onToggleCompassBarometer: (Boolean) -> Unit = {},
  onToggleDeskClockMode: (Boolean) -> Unit = {},
  onSelectHomeMode: (HomeMode) -> Unit = {},
  onToggleAutoSwitchHomeMode: (Boolean) -> Unit = {},
  onSaveModeFavorites: (HomeMode, List<AppInfo>) -> Unit = { _, _ -> },
  onToggleWindDown: (Boolean) -> Unit = {},
  onSaveWindDownSchedule: (Int, Int) -> Unit = { _, _ -> },
  onToggleNowPlaying: (Boolean) -> Unit = {},
  onToggleFocusChimes: (Boolean) -> Unit = {},
  onToggleSwipeAppShortcuts: (Boolean) -> Unit = {},
  onSelectClockFormat: (ClockFormatPreference) -> Unit = {},
  onSelectTemperatureUnit: (TemperatureUnit) -> Unit = {},
  onToggleNotificationBadges: (Boolean) -> Unit = {},
  onSelectIconPack: (String?) -> Unit = {},
  initialSectionKey: String? = null,
) {
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val settings = uiState.settings
  val accentColor = MaterialTheme.colorScheme.primary
  val launcherHaptics = rememberLauncherHaptics(settings.hapticFeedbackEnabled)

  BackHandler {
    launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
    onBack()
  }

  var showThemeDialog by remember { mutableStateOf(false) }
  var showClockStyleDialog by remember { mutableStateOf(false) }
  var showClockFormatDialog by remember { mutableStateOf(false) }
  var showTempUnitDialog by remember { mutableStateOf(false) }
  var showIconPackDialog by remember { mutableStateOf(false) }
  var showWallpaperOptionsDialog by remember { mutableStateOf(false) }
  var showIconShapeDialog by remember { mutableStateOf(false) }
  var showAppLayoutDialog by remember { mutableStateOf(false) }
  var showDrawerLayoutDialog by remember { mutableStateOf(false) }
  var showCityPickerDialog by remember { mutableStateOf(false) }
  var showFavoritesDialog by remember { mutableStateOf(false) }
  var editingFolder by remember { mutableStateOf<AppFolder?>(null) }
  var creatingFolder by remember { mutableStateOf(false) }
  var showHiddenAppsDialog by remember { mutableStateOf(false) }
  var gestureDialogTarget by remember { mutableStateOf<String?>(null) }
  var showFocusScheduleDialog by remember { mutableStateOf(false) }
  var showFocusEssentialsDialog by remember { mutableStateOf(false) }
  var showFocusTimerDialog by remember { mutableStateOf(false) }
  var showInsightsDialog by remember { mutableStateOf(false) }
  var showMindfulAppsDialog by remember { mutableStateOf(false) }
  var showScrollSpeedDialog by remember { mutableStateOf(false) }
  var showBackupDialog by remember { mutableStateOf(false) }
  var showAboutDialog by remember { mutableStateOf(false) }
  var showPrivacyDialog by remember { mutableStateOf(false) }
  var showLicensesDialog by remember { mutableStateOf(false) }
  var showNotificationDisclosureDialog by remember { mutableStateOf(false) }
  var showShakeActionDialog by remember { mutableStateOf(false) }
  var showStepGoalDialog by remember { mutableStateOf(false) }
  var showHomeModeDialog by remember { mutableStateOf(false) }
  var customizingModeFavorites by remember { mutableStateOf<HomeMode?>(null) }
  var showWindDownHoursDialog by remember { mutableStateOf(false) }

  var pendingAuthSuccessAction by remember { mutableStateOf<(() -> Unit)?>(null) }
  val hiddenAppsAuthLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      val action = pendingAuthSuccessAction
      pendingAuthSuccessAction = null
      if (result.resultCode == Activity.RESULT_OK) {
        action?.invoke()
      } else {
        scope.launch {
          snackbarHostState.showSnackbar("Authentication required")
        }
      }
    }

  fun runBiometricOrCredentialAuth(title: String, subtitle: String, onSuccess: () -> Unit) {
    SecurityAuthHelper.authenticate(
      context = context,
      title = title,
      subtitle = subtitle,
      onAuthenticated = onSuccess,
      onLegacyIntentFallback = { intent ->
        pendingAuthSuccessAction = onSuccess
        runCatching { hiddenAppsAuthLauncher.launch(intent) }.onFailure {
          pendingAuthSuccessAction = null
          scope.launch { snackbarHostState.showSnackbar("Authentication unavailable on this device") }
        }
      },
      onUnavailableOrCancelled = {
        scope.launch { snackbarHostState.showSnackbar("Authentication cancelled") }
      },
    )
  }

  LaunchedEffect(initialSectionKey) {
    when (initialSectionKey) {
      "appearance_theme" -> showThemeDialog = true
      "appearance_clock" -> showClockStyleDialog = true
      "appearance_wallpaper" -> showWallpaperOptionsDialog = true
      "appearance_icon_pack" -> showIconPackDialog = true
      "weather_location" -> showCityPickerDialog = true
      "home_modes" -> showHomeModeDialog = true
      "focus_mode" -> showFocusScheduleDialog = true
      "backup_restore" -> showBackupDialog = true
      "about_privacy" -> showPrivacyDialog = true
      "notifications_badges" -> {
        if (!hasNotificationListenerAccess(context)) {
          showNotificationDisclosureDialog = true
        }
      }
      "hidden_apps" -> {
        if (settings.lockHiddenApps) {
          runBiometricOrCredentialAuth(
            title = "Hidden apps",
            subtitle = "Authenticate to view or unhide apps",
          ) { showHiddenAppsDialog = true }
        } else {
          showHiddenAppsDialog = true
        }
      }
      else -> Unit
    }
  }

  var pendingWallpaperTarget by remember { mutableStateOf(AppRepository.WallpaperTarget.HOME_AND_LOCK) }
  val wallpaperPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        onPickCustomWallpaperWithTarget(uri, pendingWallpaperTarget) { message ->
          scope.launch { snackbarHostState.showSnackbar(message) }
        }
      }
    }

  val calendarPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        onToggleCalendarPreview(true)
      } else {
        onToggleCalendarPreview(false)
        scope.launch {
          snackbarHostState.showSnackbar("Calendar permission is required to show upcoming events")
        }
      }
    }

  val locationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        onUseDeviceLocation()
      } else {
        onToggleUseDeviceLocation(false)
        scope.launch {
          snackbarHostState.showSnackbar("Location permission is required to detect your city")
        }
      }
    }

  val stepPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        onToggleStepCounter(true)
      } else {
        onToggleStepCounter(true) // Allow card to render with quick Enable CTA
        scope.launch {
          snackbarHostState.showSnackbar("Allow Activity Recognition to count daily steps")
        }
      }
    }

  val roleRequestLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
      onDefaultLauncherResult()
    }

  fun triggerDefaultLauncherRequest() {
    val roleIntent = onCreateDefaultHomeRoleIntent()
    if (roleIntent != null) {
      runCatching { roleRequestLauncher.launch(roleIntent) }
        .onFailure { onOpenHomeLauncherSettings() }
    } else {
      onOpenHomeLauncherSettings()
    }
  }

  val hasWallpaperBehindSettings =
    settings.useSystemWallpaper || !settings.customWallpaperPath.isNullOrBlank()
  val settingsScrimAlpha =
    when {
      hasWallpaperBehindSettings ->
        (0.56f + (settings.wallpaperDimPercent.coerceIn(0, 85) / 100f) * 0.36f).coerceIn(0.56f, 0.92f)
      settings.coastalBackdropEnabled -> 0.86f
      else -> 1f
    }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background.copy(alpha = settingsScrimAlpha),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    modifier = modifier.fillMaxSize(),
  ) { innerPadding ->
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .statusBarsPadding()
          .navigationBarsPadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier
            .fillMaxSize()
            .widthIn(max = 640.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
      ) {
        IconButton(
          onClick = {
            launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
            onBack()
          },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("settings_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = "Back",
            tint = MaterialTheme.colorScheme.onBackground,
          )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = stringResource(R.string.settings_title),
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
          modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(modifier = Modifier.height(16.dp))

        LauncherHealthStatusCard(
          context = context,
          isDefaultHomeLauncher = uiState.isDefaultHomeLauncher,
          onRequestDefaultLauncher = ::triggerDefaultLauncherRequest,
          onRequestCalendarPermission = {
            calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
          },
        )

        Spacer(modifier = Modifier.height(20.dp))
        SectionHeader("APPEARANCE")

        SettingsValueRow(
          icon = Icons.Outlined.Palette,
          title = "Theme",
          value = settings.themeMode.label,
          onClick = { showThemeDialog = true },
          testTag = "settings_theme_row",
        )

        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Outlined.WaterDrop,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
          )
          Spacer(modifier = Modifier.width(16.dp))
          Text(
            text = "Accent color",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val isDarkTheme = com.example.ui.theme.LocalLauncherIsDark.current
            AccentOption.entries.forEach { option ->
              val selected = settings.accent == option
              Box(
                modifier =
                  Modifier
                    .size(if (selected) 24.dp else 20.dp)
                    .clip(CircleShape)
                    .background(option.resolvedPrimary(isDarkTheme))
                    .border(
                      width = if (selected) 2.dp else 1.dp,
                      color =
                        if (selected) MaterialTheme.colorScheme.onBackground
                        else MaterialTheme.colorScheme.outlineVariant,
                      shape = CircleShape,
                    )
                    .clickable {
                      launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
                      onSelectAccent(option)
                    }
                    .testTag("accent_option_${option.name.lowercase()}"),
              )
            }
          }
        }

        val selectedIconPackLabel =
          remember(settings.selectedIconPackPackage, uiState.availableIconPacks) {
            val pkg = settings.selectedIconPackPackage
            if (pkg.isNullOrBlank()) "Vesper Adaptive"
            else uiState.availableIconPacks.firstOrNull { it.packageName == pkg }?.label ?: pkg
          }

        SettingsValueRow(
          icon = Icons.Outlined.Palette,
          title = "Icon pack",
          value = selectedIconPackLabel,
          onClick = { showIconPackDialog = true },
          testTag = "settings_icon_pack_row",
        )

        SettingsValueRow(
          icon = Icons.Outlined.Category,
          title = "Icon shape",
          value = settings.iconShape.label,
          onClick = { showIconShapeDialog = true },
          testTag = "settings_icon_shape_row",
        )

        SettingsToggleRow(
          icon = Icons.Outlined.GridView,
          title = "Respect app icon shapes",
          checked = settings.respectIndividualIconShapes,
          onCheckedChange = onToggleRespectIndividualShapes,
          accentColor = accentColor,
          testTag = "respect_individual_shapes_switch",
        )

        SettingsValueRow(
          icon = Icons.Outlined.Style,
          title = "Clock style",
          value = settings.clockStyle.label,
          onClick = { showClockStyleDialog = true },
          testTag = "settings_clock_style_row",
        )

        SettingsValueRow(
          icon = Icons.Outlined.AccessTime,
          title = "Clock format",
          value = settings.clockFormat.label,
          onClick = { showClockFormatDialog = true },
          testTag = "settings_clock_format_row",
        )

        SettingsToggleRow(
          icon = Icons.Outlined.AccessTime,
          title = "Show clock seconds",
          checked = settings.showClockSeconds,
          onCheckedChange = onToggleClockSeconds,
          accentColor = accentColor,
          testTag = "clock_seconds_switch",
        )

        SettingsToggleRow(
          icon = Icons.Outlined.BatteryFull,
          title = "Battery badge on clock",
          checked = settings.showBatteryIndicator,
          onCheckedChange = onToggleBatteryIndicator,
          accentColor = accentColor,
          testTag = "battery_indicator_switch",
        )

        SettingsToggleRow(
          icon = Icons.Outlined.Water,
          title = "Coastal atmosphere",
          checked = settings.coastalBackdropEnabled,
          onCheckedChange = onToggleCoastalBackdrop,
          accentColor = accentColor,
          testTag = "coastal_backdrop_switch",
        )

        val hasCustomWallpaper = !settings.customWallpaperPath.isNullOrBlank()
        SettingsValueRow(
          icon = Icons.Outlined.Wallpaper,
          title = "Wallpaper",
          value =
            when {
              hasCustomWallpaper -> "Custom photo"
              settings.useSystemWallpaper -> "Synced with phone"
              else -> "Miami sunset"
            },
          onClick = { showWallpaperOptionsDialog = true },
          testTag = "settings_wallpaper_row",
        )

        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Outlined.BrightnessMedium,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
              text = "Wallpaper dim",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onBackground,
              modifier = Modifier.weight(1f),
            )
            Text(
              text = "${settings.wallpaperDimPercent}%",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Slider(
            value = settings.wallpaperDimPercent.toFloat(),
            onValueChange = { onChangeWallpaperDimPercent(it.toInt()) },
            valueRange = 0f..85f,
            colors =
              SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
              ),
            modifier = Modifier.fillMaxWidth().padding(start = 38.dp).testTag("wallpaper_dim_slider"),
          )
        }

        SettingsToggleRow(
          icon = Icons.Outlined.MyLocation,
          title = "Use device location",
          checked = settings.useDeviceLocation,
          onCheckedChange = { enabled ->
            if (!enabled) {
              onToggleUseDeviceLocation(false)
            } else {
              val hasCoarse =
                ContextCompat.checkSelfPermission(
                  context,
                  Manifest.permission.ACCESS_COARSE_LOCATION,
                ) == PackageManager.PERMISSION_GRANTED
              val hasFine =
                ContextCompat.checkSelfPermission(
                  context,
                  Manifest.permission.ACCESS_FINE_LOCATION,
                ) == PackageManager.PERMISSION_GRANTED
              if (hasCoarse || hasFine) {
                onToggleUseDeviceLocation(true)
              } else {
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
              }
            }
          },
          accentColor = accentColor,
          testTag = "settings_device_location_switch",
        )

        SettingsValueRow(
          icon = Icons.Outlined.LocationOn,
          title = "Weather location",
          value =
            when {
              uiState.isDetectingLocation -> "Detecting..."
              settings.useDeviceLocation -> "Device · ${settings.weatherLocation.name}"
              else -> settings.weatherLocation.name
            },
          onClick = { showCityPickerDialog = true },
          testTag = "settings_weather_location_row",
        )

        SettingsValueRow(
          icon = Icons.Outlined.Thermostat,
          title = "Temperature unit",
          value = settings.temperatureUnit.label,
          onClick = { showTempUnitDialog = true },
          testTag = "settings_temperature_unit_row",
        )

        SectionDivider()
        SectionHeader("HOME SCREEN & FOLDERS")

        SettingsValueRow(
          icon = Icons.Outlined.GridView,
          title = "Home layout",
          value = settings.appLayoutStyle.label,
          onClick = { showAppLayoutDialog = true },
          testTag = "settings_layout_row",
        )

        SettingsValueRow(
          icon = Icons.Outlined.GridView,
          title = "App drawer layout",
          value = settings.drawerLayoutStyle.label,
          onClick = { showDrawerLayoutDialog = true },
          testTag = "settings_drawer_layout_row",
        )

        SettingsValueRow(
          icon = Icons.Outlined.StarOutline,
          title = "Favorite apps",
          value = "${uiState.favoriteApps.size}",
          onClick = { showFavoritesDialog = true },
          testTag = "settings_favorites_row",
        )

        settings.folders.forEach { folder ->
          SettingsValueRow(
            icon = Icons.Outlined.FolderOpen,
            title = "Folder · ${folder.name}",
            value = "${folder.componentKeys.size} apps",
            onClick = { editingFolder = folder },
            testTag = "settings_folder_${folder.name}",
          )
        }

        SettingsValueRow(
          icon = Icons.Outlined.CreateNewFolder,
          title = "New folder",
          value = null,
          onClick = { creatingFolder = true },
          testTag = "settings_create_folder_row",
        )

        SettingsValueRow(
          icon = Icons.Outlined.Category,
          title = "Auto-group by usage",
          value = "Smart folders",
          onClick = {
            launcherHaptics.trigger(LauncherHapticEvent.CONFIRM_ACTION)
            onAutoCategorizeFolders { count ->
              scope.launch {
                snackbarHostState.showSnackbar("Grouped apps into $count smart folders by usage")
              }
            }
          },
          testTag = "settings_auto_categorize_folders_row",
        )

        SettingsValueRow(
          icon = Icons.Outlined.VisibilityOff,
          title = "Hidden apps",
          value = if (uiState.hiddenApps.isEmpty()) "None" else "${uiState.hiddenApps.size} hidden",
          onClick = {
            if (settings.lockHiddenApps) {
              runBiometricOrCredentialAuth(
                title = "Hidden apps",
                subtitle = "Authenticate to view or unhide apps",
              ) { showHiddenAppsDialog = true }
            } else {
              showHiddenAppsDialog = true
            }
          },
          testTag = "settings_hidden_apps_row",
        )

        SettingsToggleRow(
          icon = Icons.Outlined.Lock,
          title = "Lock hidden apps",
          checked = settings.lockHiddenApps,
          onCheckedChange = { enableLock ->
            if (!enableLock && settings.lockHiddenApps) {
              runBiometricOrCredentialAuth(
                title = "Disable hidden apps lock",
                subtitle = "Authenticate to unlock hidden apps protection",
              ) { onToggleLockHiddenApps(false) }
            } else {
              onToggleLockHiddenApps(enableLock)
            }
          },
          accentColor = accentColor,
          testTag = "lock_hidden_apps_switch",
        )

        SettingsToggleRow(
          icon = Icons.Outlined.Layers,
          title = "Compact widget stack",
          checked = settings.widgetStackEnabled,
          onCheckedChange = onToggleWidgetStack,
          accentColor = accentColor,
          testTag = "widget_stack_switch",
        )

        SettingsToggleRow(
          icon = Icons.Outlined.PanToolAlt,
          title = "Thumb-zone home alignment",
          checked = settings.bottomAlignFavorites,
          onCheckedChange = onToggleBottomAlignFavorites,
          accentColor = accentColor,
          testTag = "bottom_align_favorites_switch",
        )

        SettingsToggleRow(
          icon = Icons.Outlined.Tag,
          title = "Alphabet index",
          checked = settings.alphabetIndexEnabled,
          onCheckedChange = onToggleAlphabetIndex,
          accentColor = accentColor,
          testTag = "alphabet_index_switch",
        )

        SettingsToggleRow(
          icon = Icons.Outlined.SwapHoriz,
          title = "Left-handed A–Z index",
          checked = settings.leftHandedScrubber,
          onCheckedChange = onToggleLeftHandedScrubber,
          accentColor = accentColor,
          testTag = "left_handed_scrubber_switch",
        )

        SettingsToggleRow(
          icon = Icons.Outlined.VisibilityOff,
          title = "Hide app labels",
          checked = settings.hideAppLabels,
          onCheckedChange = onToggleHideLabels,
          accentColor = accentColor,
          testTag = "hide_labels_switch",
        )

        SectionDivider()
        SectionHeader("HOME GESTURES")

        SettingsValueRow(
          icon = Icons.Outlined.Gesture,
          title = "Swipe left",
          value = settings.swipeLeftAction.label,
          onClick = { gestureDialogTarget = "left" },
          testTag = "settings_swipe_left_row",
        )
        SettingsValueRow(
          icon = Icons.Outlined.Gesture,
          title = "Swipe right",
          value = settings.swipeRightAction.label,
          onClick = { gestureDialogTarget = "right" },
          testTag = "settings_swipe_right_row",
        )
        SettingsValueRow(
          icon = Icons.Outlined.TouchApp,
          title = "Double tap",
          value = settings.doubleTapAction.label,
          onClick = { gestureDialogTarget = "double_tap" },
          testTag = "settings_double_tap_row",
        )

        SettingsToggleRow(
          icon = Icons.Outlined.SwapHoriz,
          title = "Swipe-right favorite shortcuts",
          checked = settings.swipeAppShortcutsEnabled,
          onCheckedChange = onToggleSwipeAppShortcuts,
          accentColor = accentColor,
          testTag = "swipe_shortcuts_switch",
        )

        Text(
          text = "Note: Swipe-down to expand the system notification shade may be restricted by some OEMs on Android 12+.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
          modifier = Modifier.padding(start = 42.dp, end = 4.dp, bottom = 6.dp),
        )

        SectionDivider()
        SectionHeader("HOME MODES & WIND-DOWN")

        SettingsValueRow(
          icon = Icons.Outlined.Tune,
          title = "Active Home mode",
          value =
            if (settings.autoSwitchHomeMode && settings.activeHomeMode == HomeMode.DEFAULT) {
              "${uiState.effectiveHomeMode.label} (Auto)"
            } else {
              uiState.effectiveHomeMode.label
            },
          onClick = { showHomeModeDialog = true },
          testTag = "settings_home_mode_row",
        )

        SettingsToggleRow(
          icon = Icons.Outlined.Schedule,
          title = "Auto-switch mode by schedule",
          checked = settings.autoSwitchHomeMode,
          onCheckedChange = onToggleAutoSwitchHomeMode,
          accentColor = accentColor,
          testTag = "auto_home_mode_switch",
        )

        if (uiState.effectiveHomeMode != HomeMode.DEFAULT) {
          val modeKeyCount =
            when (uiState.effectiveHomeMode) {
              HomeMode.DEFAULT -> settings.favoriteComponentKeys.size
              HomeMode.DEEP_WORK -> settings.workModeFavoriteKeys.size
              HomeMode.CALM -> settings.calmModeFavoriteKeys.size
              HomeMode.WEEKEND -> settings.weekendModeFavoriteKeys.size
            }
          SettingsValueRow(
            icon = Icons.Outlined.StarOutline,
            title = "${uiState.effectiveHomeMode.label} mode favorites",
            value = if (modeKeyCount == 0) "Inherited" else "$modeKeyCount apps",
            onClick = { customizingModeFavorites = uiState.effectiveHomeMode },
            testTag = "settings_mode_favorites_row",
          )
        }

        SettingsToggleRow(
          icon = Icons.Outlined.NightsStay,
          title = "Evening Wind-Down Sanctuary",
          checked = settings.windDownEnabled,
          onCheckedChange = onToggleWindDown,
          accentColor = accentColor,
          testTag = "wind_down_switch",
        )

        if (settings.windDownEnabled) {
          SettingsValueRow(
            icon = Icons.Outlined.Schedule,
            title = "Wind-Down hours",
            value =
              "${FocusAndSearchUtils.formatMinutesOfDay(settings.windDownStartMinutes)}–${
                FocusAndSearchUtils.formatMinutesOfDay(settings.windDownEndMinutes)
              }",
            onClick = { showWindDownHoursDialog = true },
            testTag = "settings_wind_down_hours_row",
          )
        }

        SettingsToggleRow(
          icon = Icons.Outlined.MusicNote,
          title = "Minimal Now-Playing strip",
          checked = settings.nowPlayingEnabled,
          onCheckedChange = onToggleNowPlaying,
          accentColor = accentColor,
          testTag = "now_playing_switch",
        )

        SettingsToggleRow(
          icon = Icons.Outlined.NotificationsActive,
          title = "Unread notification dots",
          checked = settings.notificationBadgesEnabled,
          onCheckedChange = { enable ->
            onToggleNotificationBadges(enable)
            if (enable && !hasNotificationListenerAccess(context)) {
              showNotificationDisclosureDialog = true
            }
          },
          accentColor = accentColor,
          testTag = "notification_badges_switch",
        )

        if (settings.nowPlayingEnabled || settings.notificationBadgesEnabled) {
          val mediaAccessGranted = remember(uiState) { hasNotificationListenerAccess(context) }
          SettingsValueRow(
            icon = Icons.Outlined.NotificationsActive,
            title = "Media & notification access",
            value = if (mediaAccessGranted) "Connected" else "Grant access",
            onClick = {
              if (mediaAccessGranted) {
                openNotificationListenerSettings(context)
              } else {
                showNotificationDisclosureDialog = true
              }
            },
            testTag = "settings_media_access_row",
          )
        }

        SectionDivider()
        SectionHeader("SENSORS & MOTION")

        SettingsToggleRow(
          icon = Icons.Outlined.ScreenLockRotation,
          title = "Flip-to-Focus (face-down trigger)",
          checked = settings.flipToFocusEnabled,
          onCheckedChange = onToggleFlipToFocus,
          accentColor = accentColor,
          testTag = "flip_to_focus_switch",
        )

        SettingsToggleRow(
          icon = Icons.Outlined.BrightnessHigh,
          title = "Ambient light adaptive dim",
          checked = settings.ambientLightAdaptiveEnabled,
          onCheckedChange = onToggleAmbientLightAdaptive,
          accentColor = accentColor,
          testTag = "ambient_light_switch",
        )

        SettingsToggleRow(
          icon = Icons.Outlined.Sensors,
          title = "Tilt weather & glass shimmer",
          checked = settings.weatherPhysicsShimmerEnabled,
          onCheckedChange = onToggleWeatherPhysicsShimmer,
          accentColor = accentColor,
          testTag = "physics_shimmer_switch",
        )

        SettingsValueRow(
          icon = Icons.Outlined.Vibration,
          title = "Shake gesture",
          value = settings.shakeGestureAction.label,
          onClick = { showShakeActionDialog = true },
          testTag = "settings_shake_action_row",
        )

        SettingsToggleRow(
          icon = Icons.Outlined.DirectionsWalk,
          title = "Daily step counter ring",
          checked = settings.stepCounterEnabled,
          onCheckedChange = { wantEnable ->
            if (!wantEnable) {
              onToggleStepCounter(false)
            } else if (hasActivityRecognitionPermission(context) || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
              onToggleStepCounter(true)
            } else {
              stepPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
            }
          },
          accentColor = accentColor,
          testTag = "step_counter_switch",
        )

        if (settings.stepCounterEnabled) {
          SettingsValueRow(
            icon = Icons.Outlined.DirectionsWalk,
            title = "Daily step goal",
            value = "${settings.dailyStepGoal} steps",
            onClick = { showStepGoalDialog = true },
            testTag = "settings_step_goal_row",
          )
        }

        SettingsToggleRow(
          icon = Icons.Outlined.Explore,
          title = "Compass & barometer telemetry",
          checked = settings.compassBarometerEnabled,
          onCheckedChange = onToggleCompassBarometer,
          accentColor = accentColor,
          testTag = "compass_barometer_switch",
        )

        SettingsToggleRow(
          icon = Icons.Outlined.LockClock,
          title = "Auto Desk Clock while charging",
          checked = settings.deskClockModeEnabled,
          onCheckedChange = onToggleDeskClockMode,
          accentColor = accentColor,
          testTag = "desk_clock_switch",
        )

        SectionDivider()
        SectionHeader("FOCUS & MINDFULNESS")

        SettingsToggleRow(
          icon = Icons.Outlined.SelfImprovement,
          title = "Focus Mode",
          checked = settings.focusModeManualEnabled,
          onCheckedChange = onToggleFocusModeManual,
          accentColor = accentColor,
          testTag = "focus_mode_switch",
        )

        val scheduleCopy =
          if (settings.focusScheduleEnabled) {
            "${FocusAndSearchUtils.formatMinutesOfDay(settings.focusScheduleStartMinutes)}–${
              FocusAndSearchUtils.formatMinutesOfDay(settings.focusScheduleEndMinutes)
            }"
          } else {
            "Off"
          }
        SettingsValueRow(
          icon = Icons.Outlined.Schedule,
          title = "Focus schedule",
          value = scheduleCopy,
          onClick = { showFocusScheduleDialog = true },
          testTag = "settings_focus_schedule_row",
        )

        SettingsValueRow(
          icon = Icons.Outlined.StarOutline,
          title = "Focus essential apps",
          value =
            if (settings.focusEssentialComponentKeys.isEmpty()) "All"
            else "${settings.focusEssentialComponentKeys.size} apps",
          onClick = { showFocusEssentialsDialog = true },
          testTag = "settings_focus_essentials_row",
        )

        SettingsValueRow(
          icon = Icons.Outlined.Timer,
          title = "Focus timer duration",
          value = "${settings.focusTimerDurationMinutes} min",
          onClick = { showFocusTimerDialog = true },
          testTag = "settings_focus_timer_row",
        )

        SettingsToggleRow(
          icon = Icons.Outlined.GraphicEq,
          title = "Ambient focus chimes",
          checked = settings.focusChimesEnabled,
          onCheckedChange = onToggleFocusChimes,
          accentColor = accentColor,
          testTag = "focus_chimes_switch",
        )

        SettingsToggleRow(
          icon = Icons.Outlined.SelfImprovement,
          title = "Mindful launch pause",
          checked = settings.mindfulPauseEnabled,
          onCheckedChange = onToggleMindfulPause,
          accentColor = accentColor,
          testTag = "mindful_pause_switch",
        )

        SettingsValueRow(
          icon = Icons.Outlined.SelfImprovement,
          title = "Mindful pause apps",
          value = "${settings.mindfulPausedComponentKeys.size} apps",
          onClick = { showMindfulAppsDialog = true },
          testTag = "settings_mindful_apps_row",
        )

        SettingsToggleRow(
          icon = Icons.Outlined.QueryStats,
          title = "Daily launch counts",
          checked = settings.showDailyLaunchCounts,
          onCheckedChange = onToggleDailyLaunchCounts,
          accentColor = accentColor,
          testTag = "daily_launch_counts_switch",
        )

        SettingsValueRow(
          icon = Icons.Outlined.Insights,
          title = "Today's mindful summary",
          value = "${uiState.mindfulInsights.totalLaunchesToday} opens",
          onClick = { showInsightsDialog = true },
          testTag = "settings_mindful_insights_row",
        )

        SettingsToggleRow(
          icon = Icons.Outlined.CalendarToday,
          title = "Upcoming calendar event",
          checked = settings.calendarPreviewEnabled,
          onCheckedChange = { wantEnable ->
            if (!wantEnable) {
              onToggleCalendarPreview(false)
            } else {
              val granted =
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
                  PackageManager.PERMISSION_GRANTED
              if (granted) {
                onToggleCalendarPreview(true)
              } else {
                calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
              }
            }
          },
          accentColor = accentColor,
          testTag = "calendar_preview_switch",
        )

        SectionDivider()
        SectionHeader("BEHAVIOR")

        SettingsToggleRow(
          icon = Icons.Outlined.Bolt,
          title = "Auto-launch single search match",
          checked = settings.autoLaunchSingleMatch,
          onCheckedChange = onToggleAutoLaunchSingleMatch,
          accentColor = accentColor,
          testTag = "auto_launch_single_match_switch",
        )

        SettingsValueRow(
          icon = Icons.Outlined.Bolt,
          title = "Scroll speed",
          value = settings.scrollSpeed.label,
          onClick = { showScrollSpeedDialog = true },
          testTag = "settings_scroll_speed_row",
        )

        SettingsToggleRow(
          icon = Icons.Outlined.GraphicEq,
          title = "Haptic feedback",
          checked = settings.hapticFeedbackEnabled,
          onCheckedChange = onToggleHapticFeedback,
          accentColor = accentColor,
          testTag = "haptic_feedback_switch",
          forceWhenToggledOn = true,
        )

        SettingsToggleRow(
          icon = Icons.Outlined.SlowMotionVideo,
          title = "Reduced motion",
          checked = settings.reducedMotionEnabled,
          onCheckedChange = onToggleReducedMotion,
          accentColor = accentColor,
          testTag = "reduced_motion_switch",
        )

        SectionDivider()
        SectionHeader("DATA & ABOUT VESPER")

        SettingsValueRow(
          icon = Icons.Outlined.Backup,
          title = "Backup & restore",
          value = ".vesper.json",
          onClick = { showBackupDialog = true },
          testTag = "settings_backup_row",
        )

        SettingsValueRow(
          icon = Icons.Outlined.VerifiedUser,
          title = "Privacy & permissions",
          value = "On-device",
          onClick = { showPrivacyDialog = true },
          testTag = "settings_privacy_row",
        )

        SettingsValueRow(
          icon = Icons.Outlined.Description,
          title = "Open-source licenses",
          value = null,
          onClick = { showLicensesDialog = true },
          testTag = "settings_licenses_row",
        )

        SettingsValueRow(
          icon = Icons.Outlined.Info,
          title = "About launcher",
          value = com.example.BuildConfig.VERSION_NAME,
          onClick = { showAboutDialog = true },
          testTag = "settings_about_row",
        )

        Spacer(modifier = Modifier.height(24.dp))
      }
    }
  }

  if (showThemeDialog) {
    RadioOptionDialog(
      title = "Theme",
      options = ThemeMode.entries,
      selected = settings.themeMode,
      labelFor = { it.label },
      onSelect = {
        onSelectThemeMode(it)
        showThemeDialog = false
      },
      onDismiss = { showThemeDialog = false },
    )
  }

  if (showIconShapeDialog) {
    RadioOptionDialog(
      title = "Icon shape",
      options = AdaptiveIconShape.entries,
      selected = settings.iconShape,
      labelFor = { it.label },
      onSelect = {
        onSelectIconShape(it)
        showIconShapeDialog = false
      },
      onDismiss = { showIconShapeDialog = false },
    )
  }

  if (showAppLayoutDialog) {
    RadioOptionDialog(
      title = "Home layout",
      options = AppLayoutStyle.entries,
      selected = settings.appLayoutStyle,
      labelFor = { it.label },
      onSelect = {
        onSelectAppLayoutStyle(it)
        showAppLayoutDialog = false
      },
      onDismiss = { showAppLayoutDialog = false },
    )
  }

  if (showDrawerLayoutDialog) {
    RadioOptionDialog(
      title = "App drawer layout",
      options = AppLayoutStyle.entries,
      selected = settings.drawerLayoutStyle,
      labelFor = { it.label },
      onSelect = {
        onSelectDrawerLayoutStyle(it)
        showDrawerLayoutDialog = false
      },
      onDismiss = { showDrawerLayoutDialog = false },
    )
  }

  if (showClockStyleDialog) {
    RadioOptionDialog(
      title = "Clock style",
      options = ClockStyle.entries,
      selected = settings.clockStyle,
      labelFor = { it.label },
      onSelect = {
        onSelectClockStyle(it)
        showClockStyleDialog = false
      },
      onDismiss = { showClockStyleDialog = false },
    )
  }

  if (showClockFormatDialog) {
    RadioOptionDialog(
      title = "Clock format",
      options = ClockFormatPreference.entries,
      selected = settings.clockFormat,
      labelFor = { it.label },
      onSelect = {
        onSelectClockFormat(it)
        showClockFormatDialog = false
      },
      onDismiss = { showClockFormatDialog = false },
    )
  }

  if (showTempUnitDialog) {
    RadioOptionDialog(
      title = "Temperature unit",
      options = TemperatureUnit.entries,
      selected = settings.temperatureUnit,
      labelFor = { it.label },
      onSelect = {
        onSelectTemperatureUnit(it)
        showTempUnitDialog = false
      },
      onDismiss = { showTempUnitDialog = false },
    )
  }

  if (showIconPackDialog) {
    IconPackPickerDialog(
      availablePacks = uiState.availableIconPacks,
      selectedPackage = settings.selectedIconPackPackage,
      onSelectPack = { pkg ->
        onSelectIconPack(pkg)
        scope.launch {
          snackbarHostState.showSnackbar(
            if (pkg.isNullOrBlank()) "Switched to Vesper Adaptive icons" else "Applying icon pack..."
          )
        }
      },
      onDismiss = { showIconPackDialog = false },
    )
  }

  if (showNotificationDisclosureDialog) {
    NotificationAccessDisclosureDialog(
      onDismiss = { showNotificationDisclosureDialog = false },
      onProceedToSystemSettings = {
        showNotificationDisclosureDialog = false
        openNotificationListenerSettings(context)
      },
    )
  }

  if (showPrivacyDialog) {
    AboutPrivacyDialog(onDismiss = { showPrivacyDialog = false })
  }

  if (showLicensesDialog) {
    OpenSourceLicensesDialog(onDismiss = { showLicensesDialog = false })
  }

  if (showWallpaperOptionsDialog) {
    val hasCustom = !settings.customWallpaperPath.isNullOrBlank()
    AlertDialog(
      onDismissRequest = { showWallpaperOptionsDialog = false },
      shape = RoundedCornerShape(12.dp),
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Phone & launcher wallpaper") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Vesper shares your phone's system wallpaper across Home, All apps, and Settings.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Button(
            onClick = {
              pendingWallpaperTarget = AppRepository.WallpaperTarget.HOME_AND_LOCK
              showWallpaperOptionsDialog = false
              wallpaperPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth().testTag("wallpaper_pick_both_button"),
          ) {
            Text("Choose photo (Home & Lock)")
          }
          OutlinedButton(
            onClick = {
              pendingWallpaperTarget = AppRepository.WallpaperTarget.HOME
              showWallpaperOptionsDialog = false
              wallpaperPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth().testTag("wallpaper_pick_home_button"),
          ) {
            Text("Choose photo (Home screen only)")
          }
          OutlinedButton(
            onClick = {
              showWallpaperOptionsDialog = false
              val opened = onOpenSystemWallpaperPicker()
              if (!opened) {
                scope.launch {
                  snackbarHostState.showSnackbar("System wallpaper picker unavailable on this device")
                }
              }
            },
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth().testTag("wallpaper_system_picker_button"),
          ) {
            Text("System & live wallpapers")
          }
          OutlinedButton(
            onClick = {
              showWallpaperOptionsDialog = false
              onApplyMiamiSunsetWallpaper(AppRepository.WallpaperTarget.HOME_AND_LOCK) { message ->
                scope.launch { snackbarHostState.showSnackbar(message) }
              }
            },
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth().testTag("wallpaper_apply_sunset_button"),
          ) {
            Text("Apply Miami sunset artwork")
          }
          if (!settings.useSystemWallpaper || hasCustom) {
            OutlinedButton(
              onClick = {
                showWallpaperOptionsDialog = false
                onUsePhoneSystemWallpaper()
                scope.launch { snackbarHostState.showSnackbar("Synced with phone wallpaper") }
              },
              shape = RoundedCornerShape(8.dp),
              modifier = Modifier.fillMaxWidth().testTag("wallpaper_sync_system_button"),
            ) {
              Text("Sync with current phone wallpaper")
            }
          }
        }
      },
      confirmButton = {},
      dismissButton = {
        TextButton(onClick = { showWallpaperOptionsDialog = false }) { Text("Close") }
      },
      modifier = Modifier.testTag("wallpaper_options_dialog"),
    )
  }

  if (showCityPickerDialog) {
    WeatherCityPickerDialog(
      currentLocation = settings.weatherLocation,
      onSearchCities = onSearchWeatherCities,
      onSelectLocation = { location ->
        onSelectWeatherLocation(location)
        showCityPickerDialog = false
      },
      onDismiss = { showCityPickerDialog = false },
      useDeviceLocation = settings.useDeviceLocation,
      isDetectingLocation = uiState.isDetectingLocation,
      locationStatusMessage = uiState.locationStatusMessage,
      onUseDeviceLocation = onUseDeviceLocation,
    )
  }

  if (showScrollSpeedDialog) {
    RadioOptionDialog(
      title = "Scroll speed",
      options = ScrollSpeed.entries,
      selected = settings.scrollSpeed,
      labelFor = { it.label },
      onSelect = {
        onSelectScrollSpeed(it)
        showScrollSpeedDialog = false
      },
      onDismiss = { showScrollSpeedDialog = false },
    )
  }

  val gestureTarget = gestureDialogTarget
  if (gestureTarget != null) {
    val currentSelection =
      when (gestureTarget) {
        "left" -> settings.swipeLeftAction
        "right" -> settings.swipeRightAction
        else -> settings.doubleTapAction
      }
    val title =
      when (gestureTarget) {
        "left" -> "Swipe left action"
        "right" -> "Swipe right action"
        else -> "Double tap action"
      }
    RadioOptionDialog(
      title = title,
      options = HomeGestureAction.entries,
      selected = currentSelection,
      labelFor = { it.label },
      onSelect = { action ->
        when (gestureTarget) {
          "left" -> onSelectSwipeLeftAction(action)
          "right" -> onSelectSwipeRightAction(action)
          else -> onSelectDoubleTapAction(action)
        }
        gestureDialogTarget = null
      },
      onDismiss = { gestureDialogTarget = null },
    )
  }

  if (showShakeActionDialog) {
    RadioOptionDialog(
      title = "Shake gesture action",
      options = ShakeGestureAction.entries,
      selected = settings.shakeGestureAction,
      labelFor = { it.label },
      onSelect = { action ->
        onSelectShakeGestureAction(action)
        showShakeActionDialog = false
      },
      onDismiss = { showShakeActionDialog = false },
    )
  }

  if (showStepGoalDialog) {
    RadioOptionDialog(
      title = "Daily step goal",
      options = listOf(5_000, 8_000, 10_000, 12_000),
      selected = settings.dailyStepGoal,
      labelFor = { "$it steps" },
      onSelect = { goal ->
        onSelectDailyStepGoal(goal)
        showStepGoalDialog = false
      },
      onDismiss = { showStepGoalDialog = false },
    )
  }

  if (showHomeModeDialog) {
    HomeModePickerDialog(
      effectiveMode = uiState.effectiveHomeMode,
      manualMode = settings.activeHomeMode,
      autoSwitchEnabled = settings.autoSwitchHomeMode,
      onSelectMode = onSelectHomeMode,
      onToggleAutoSwitch = onToggleAutoSwitchHomeMode,
      onCustomizeModeFavorites = { mode -> customizingModeFavorites = mode },
      onDismiss = { showHomeModeDialog = false },
    )
  }

  val modeForFavorites = customizingModeFavorites
  if (modeForFavorites != null) {
    val visibleByKey = remember(uiState.allVisibleApps) { uiState.allVisibleApps.associateBy { it.componentKey } }
    val modeKeys =
      when (modeForFavorites) {
        HomeMode.DEFAULT -> settings.favoriteComponentKeys
        HomeMode.DEEP_WORK -> settings.workModeFavoriteKeys
        HomeMode.CALM -> settings.calmModeFavoriteKeys
        HomeMode.WEEKEND -> settings.weekendModeFavoriteKeys
      }
    FavoriteAppsPickerDialog(
      allApps = uiState.allVisibleApps,
      currentFavorites = modeKeys.mapNotNull { visibleByKey[it] },
      title = "${modeForFavorites.label} mode favorites",
      subtitle = "Leave empty to inherit your regular Home favorites.",
      onSave = { selected ->
        onSaveModeFavorites(modeForFavorites, selected)
        customizingModeFavorites = null
      },
      onDismiss = { customizingModeFavorites = null },
    )
  }

  if (showWindDownHoursDialog) {
    val presets =
      listOf(
        21 * 60 to 6 * 60,
        22 * 60 to 6 * 60,
        22 * 60 + 30 to 7 * 60,
        23 * 60 to 7 * 60,
      )
    val currentPair = settings.windDownStartMinutes to settings.windDownEndMinutes
    RadioOptionDialog(
      title = "Evening Wind-Down hours",
      options = presets,
      selected = if (currentPair in presets) currentPair else presets[1],
      labelFor = { (startMin, endMin) ->
        "${FocusAndSearchUtils.formatMinutesOfDay(startMin)} – ${FocusAndSearchUtils.formatMinutesOfDay(endMin)}"
      },
      onSelect = { (startMin, endMin) ->
        onSaveWindDownSchedule(startMin, endMin)
        showWindDownHoursDialog = false
      },
      onDismiss = { showWindDownHoursDialog = false },
    )
  }

  if (showFocusScheduleDialog) {
    FocusScheduleDialog(
      enabled = settings.focusScheduleEnabled,
      startMinutes = settings.focusScheduleStartMinutes,
      endMinutes = settings.focusScheduleEndMinutes,
      onSave = { enabled, startMin, endMin ->
        onSaveFocusSchedule(enabled, startMin, endMin)
        showFocusScheduleDialog = false
      },
      onDismiss = { showFocusScheduleDialog = false },
    )
  }

  if (showFocusEssentialsDialog) {
    MindfulAppsPickerDialog(
      allApps = uiState.allVisibleApps,
      pausedKeys = settings.focusEssentialComponentKeys,
      title = "Focus essential apps",
      subtitle = "Only selected apps appear on your home screen while Focus Mode is active.",
      onSave = { apps ->
        onSaveFocusEssentials(apps)
        showFocusEssentialsDialog = false
      },
      onDismiss = { showFocusEssentialsDialog = false },
    )
  }

  if (showFocusTimerDialog) {
    RadioOptionDialog(
      title = "Focus timer duration",
      options = listOf(15, 25, 45, 60),
      selected = settings.focusTimerDurationMinutes,
      labelFor = { "$it minutes" },
      onSelect = { mins ->
        onSelectFocusTimerDuration(mins)
        showFocusTimerDialog = false
      },
      onDismiss = { showFocusTimerDialog = false },
    )
  }

  if (showInsightsDialog) {
    MindfulInsightsDialog(
      insights = uiState.mindfulInsights,
      onDismiss = { showInsightsDialog = false },
    )
  }

  if (showFavoritesDialog) {
    FavoriteAppsPickerDialog(
      allApps = uiState.allVisibleApps,
      currentFavorites = uiState.favoriteApps,
      onSave = { selected ->
        onSaveFavorites(selected)
        showFavoritesDialog = false
      },
      onDismiss = { showFavoritesDialog = false },
    )
  }

  if (creatingFolder || editingFolder != null) {
    val activeFolder = editingFolder
    FolderEditorDialog(
      existingFolder = activeFolder,
      allApps = uiState.allVisibleApps,
      onSave = { name, apps ->
        onSaveFolder(activeFolder?.id, name, apps)
        creatingFolder = false
        editingFolder = null
      },
      onDelete =
        activeFolder?.let { folder ->
          {
            onDeleteFolder(folder.id)
            editingFolder = null
          }
        },
      onDismiss = {
        creatingFolder = false
        editingFolder = null
      },
    )
  }

  if (showHiddenAppsDialog) {
    HiddenAppsDialog(
      hiddenApps = uiState.hiddenApps,
      onUnhide = onUnhideApp,
      onDismiss = { showHiddenAppsDialog = false },
    )
  }

  if (showMindfulAppsDialog) {
    MindfulAppsPickerDialog(
      allApps = uiState.allApps,
      pausedKeys = settings.mindfulPausedComponentKeys,
      onSave = { selected ->
        onSaveMindfulApps(selected)
        showMindfulAppsDialog = false
      },
      onDismiss = { showMindfulAppsDialog = false },
    )
  }

  if (showBackupDialog) {
    val snapshotJson = remember(settings) { onExportBackupJson() }
    BackupRestoreDialog(
      exportedJson = snapshotJson,
      onImportJson = onImportBackupJson,
      onRestoreSuccess = {
        showBackupDialog = false
        scope.launch {
          snackbarHostState.showSnackbar("Settings restored from backup")
        }
      },
      onDismiss = { showBackupDialog = false },
    )
  }

  if (showAboutDialog) {
    AlertDialog(
      onDismissRequest = { showAboutDialog = false },
      shape = RoundedCornerShape(12.dp),
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("About launcher") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text =
              "${stringResource(R.string.app_name)} • ${uiState.allApps.size} installed apps detected with adaptive icon outlines.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Button(
            onClick = {
              launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
              showAboutDialog = false
              triggerDefaultLauncherRequest()
            },
            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Set as Default Home Launcher")
          }
          OutlinedButton(
            onClick = {
              launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
              showAboutDialog = false
              onReplayWelcomeSetup()
            },
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(stringResource(R.string.replay_welcome))
          }
          OutlinedButton(
            onClick = {
              launcherHaptics.trigger(LauncherHapticEvent.CONFIRM_ACTION)
              onResetLayout()
              showAboutDialog = false
              scope.launch {
                snackbarHostState.showSnackbar("Launcher preferences reset to defaults")
              }
            },
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Reset to Defaults")
          }
        }
      },
      confirmButton = {},
      dismissButton = {
        TextButton(onClick = { showAboutDialog = false }) { Text("Close") }
      },
    )
  }
}
