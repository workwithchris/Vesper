package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.UserHandle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.HomeGestureAction
import com.example.model.LauncherDestination
import com.example.ui.components.MindfulLaunchDialog
import com.example.ui.drawer.AppDrawer
import com.example.ui.home.CoastalGradientOverlay
import com.example.ui.home.HomeScreen
import com.example.ui.onboarding.OnboardingWelcomeScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.LocalLauncherIsDark
import com.example.ui.theme.NeonSunsetTheme
import com.example.util.LocalLauncherHapticsEnabled
import com.example.viewmodel.LauncherViewModel
import java.util.Calendar

class MainActivity : ComponentActivity() {

  private val launcherViewModel: LauncherViewModel by viewModels()
  private val homeIntentCounter = androidx.compose.runtime.mutableIntStateOf(0)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
    window.setBackgroundDrawableResource(android.R.color.transparent)
    enableEdgeToEdge()

    // Root back-press guard: as a Home Launcher, MainActivity must never finish() on system back.
    // Compose BackHandlers (AppDrawer, SettingsScreen, expanded folders) are registered after this
    // in LIFO order and take precedence whenever active.
    onBackPressedDispatcher.addCallback(
      this,
      object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
          // Stay on the Home screen without finishing or recreating MainActivity
        }
      },
    )

    setContent {
      LauncherAppRoot(
        viewModel = launcherViewModel,
        homeIntentTrigger = homeIntentCounter.intValue,
        onSystemBarThemeChange = { isDark ->
          enableEdgeToEdge(
            statusBarStyle =
              if (isDark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
              else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle =
              if (isDark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
              else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
          )
        },
      )
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    val isHomeIntent =
      intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)
    if (isHomeIntent) {
      homeIntentCounter.intValue++
    }
  }
}

@Composable
private fun LauncherAppRoot(
  viewModel: LauncherViewModel,
  homeIntentTrigger: Int,
  onSystemBarThemeChange: (Boolean) -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  var destination by rememberSaveable { mutableStateOf(LauncherDestination.HOME) }
  var drawerFocusSearch by rememberSaveable { mutableStateOf(false) }
  var drawerInitialLetter by rememberSaveable { mutableStateOf<Char?>(null) }
  var settingsTargetSection by rememberSaveable { mutableStateOf<String?>(null) }

  // Consume Back on the Home screen so the root launcher Activity never finishes and relaunches.
  BackHandler(enabled = destination == LauncherDestination.HOME) {
    // Intentionally no-op at root Home state
  }

  LaunchedEffect(homeIntentTrigger) {
    if (homeIntentTrigger > 0 && destination != LauncherDestination.HOME) {
      destination = LauncherDestination.HOME
      drawerFocusSearch = false
      drawerInitialLetter = null
      viewModel.onSearchQueryChange("")
    }
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.onLauncherResumed()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  DisposableEffect(context) {
    val receiver =
      object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
          viewModel.refreshInstalledApps()
        }
      }
    val filter =
      IntentFilter().apply {
        addAction(Intent.ACTION_PACKAGE_ADDED)
        addAction(Intent.ACTION_PACKAGE_REMOVED)
        addAction(Intent.ACTION_PACKAGE_CHANGED)
        addAction(Intent.ACTION_PACKAGE_REPLACED)
        addDataScheme("package")
      }
    ContextCompat.registerReceiver(
      context,
      receiver,
      filter,
      ContextCompat.RECEIVER_EXPORTED,
    )

    val launcherApps =
      runCatching { context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps }
        .getOrNull()
    val launcherAppsCallback =
      object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String?, user: UserHandle?) {
          viewModel.refreshInstalledApps()
        }

        override fun onPackageAdded(packageName: String?, user: UserHandle?) {
          viewModel.refreshInstalledApps()
        }

        override fun onPackageChanged(packageName: String?, user: UserHandle?) {
          viewModel.refreshInstalledApps()
        }

        override fun onPackagesAvailable(
          packageNames: Array<out String>?,
          user: UserHandle?,
          replacing: Boolean,
        ) {
          viewModel.refreshInstalledApps()
        }

        override fun onPackagesUnavailable(
          packageNames: Array<out String>?,
          user: UserHandle?,
          replacing: Boolean,
        ) {
          viewModel.refreshInstalledApps()
        }

        override fun onPackagesSuspended(packageNames: Array<out String>?, user: UserHandle?) {
          viewModel.refreshInstalledApps()
        }

        override fun onPackagesUnsuspended(packageNames: Array<out String>?, user: UserHandle?) {
          viewModel.refreshInstalledApps()
        }

        override fun onShortcutsChanged(
          packageName: String,
          shortcuts: MutableList<android.content.pm.ShortcutInfo>,
          user: UserHandle,
        ) {
          viewModel.refreshInstalledApps()
        }
      }
    runCatching { launcherApps?.registerCallback(launcherAppsCallback) }

    onDispose {
      runCatching { context.unregisterReceiver(receiver) }
      runCatching { launcherApps?.unregisterCallback(launcherAppsCallback) }
    }
  }

  fun performGestureAction(action: HomeGestureAction) {
    when (action) {
      HomeGestureAction.NONE -> Unit
      HomeGestureAction.OPEN_CAMERA -> viewModel.launchCameraShortcut()
      HomeGestureAction.OPEN_DIALER -> viewModel.dialPhoneNumber(null)
      HomeGestureAction.OPEN_SEARCH -> {
        drawerFocusSearch = true
        drawerInitialLetter = null
        destination = LauncherDestination.ALL_APPS
      }
      HomeGestureAction.OPEN_DRAWER -> {
        drawerFocusSearch = true
        drawerInitialLetter = null
        destination = LauncherDestination.ALL_APPS
      }
      HomeGestureAction.EXPAND_NOTIFICATIONS -> viewModel.expandNotificationShade()
      HomeGestureAction.TOGGLE_FOCUS_MODE -> viewModel.toggleFocusModeManual()
    }
  }

  val effectiveAccent = uiState.effectiveHomeMode.accentOverride ?: uiState.settings.accent
  NeonSunsetTheme(
    accentOption = effectiveAccent,
    themeMode = uiState.settings.themeMode,
    iconShape = uiState.settings.iconShape,
    respectIndividualIconShapes = uiState.settings.respectIndividualIconShapes,
    windDownActive = uiState.isWindDownActive,
  ) {
    val isDark = LocalLauncherIsDark.current
    LaunchedEffect(isDark) { onSystemBarThemeChange(isDark) }

    CompositionLocalProvider(
      LocalLauncherHapticsEnabled provides uiState.settings.hapticFeedbackEnabled
    ) {
      val needsOpaqueRootBackground =
        !uiState.settings.useSystemWallpaper &&
          !uiState.settings.coastalBackdropEnabled &&
          uiState.settings.customWallpaperPath.isNullOrBlank()
      Box(
        modifier =
          if (needsOpaqueRootBackground) {
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
          } else {
            Modifier.fillMaxSize()
          }
      ) {
      when (destination) {
        LauncherDestination.HOME, LauncherDestination.ALL_APPS -> {
          HomeScreen(
            uiState = uiState,
            onOpenDrawer = { focusSearch, jumpLetter ->
              drawerFocusSearch = focusSearch
              drawerInitialLetter = jumpLetter
              destination = LauncherDestination.ALL_APPS
            },
            onOpenSettings = {
              settingsTargetSection = null
              destination = LauncherDestination.SETTINGS
            },
            onClockClick = viewModel::openClockApp,
            onRefreshWeather = viewModel::refreshWeather,
            onSearchWeatherCities = viewModel::searchWeatherCities,
            onSelectWeatherLocation = viewModel::selectWeatherLocation,
            onOpenCalendar = viewModel::openCalendarApp,
            onExpandNotificationShade = viewModel::expandNotificationShade,
            onTriggerGestureAction = ::performGestureAction,
            onStartFocusTimer = viewModel::startFocusTimer,
            onStopFocusTimer = viewModel::stopFocusTimer,
            onToggleFocusMode = viewModel::toggleFocusModeManual,
            onLaunchApp = { app -> viewModel.requestLaunchApp(app) },
            onOpenAppInfo = viewModel::openAppInfo,
            onRemoveFromFavorites = viewModel::toggleFavorite,
            onRenameApp = viewModel::renameApp,
            onToggleMindfulPause = viewModel::toggleMindfulPausedApp,
            onSaveFolder = viewModel::saveFolder,
            onDeleteFolder = viewModel::deleteFolder,
            onMoveFavorite = viewModel::moveFavoriteApp,
            onSaveDailyIntention = viewModel::setDailyIntention,
            onLaunchShortcut = viewModel::launchShortcut,
            onAutoCategorizeFolders = { viewModel.autoCategorizeFolders() },
            onSaveQuickScratchpad = viewModel::setQuickScratchpadText,
            isDrawerOpen = destination == LauncherDestination.ALL_APPS,
            homeIntentTrigger = homeIntentTrigger,
            onUseDeviceLocation = viewModel::detectAndUseDeviceLocation,
            onSaveStickyNote = viewModel::saveStickyNote,
            onDeleteStickyNote = viewModel::deleteStickyNote,
            onTogglePinStickyNote = viewModel::togglePinStickyNote,
            onAddDailyTask = viewModel::addDailyTask,
            onToggleDailyTask = viewModel::toggleDailyTask,
            onDeleteDailyTask = viewModel::deleteDailyTask,
            onClearCompletedTasks = viewModel::clearCompletedDailyTasks,
            onOpenWifiPanel = viewModel::openSystemWifiPanel,
            onFlipToFocusChanged = viewModel::onFlipToFocusChanged,
            onRawStepSample = viewModel::onRawStepSample,
            onBarometerPressureSample = viewModel::onBarometerPressureSample,
            onLaunchAppWithTimedFocus = { app -> viewModel.launchAppWithTimedFocus(app, 5) },
            onSelectHomeMode = viewModel::setActiveHomeMode,
            onToggleAutoSwitchHomeMode = viewModel::setAutoSwitchHomeMode,
            onSaveTomorrowPriority = viewModel::setTomorrowPriority,
            onSaveModeFavorites = viewModel::setModeFavorites,
            onAddPinnedWidget = viewModel::addPinnedWidgetId,
            onRemovePinnedWidget = viewModel::removePinnedWidgetId,
          )

          AppDrawer(
            isOpen = destination == LauncherDestination.ALL_APPS,
            focusSearchOnOpen = drawerFocusSearch,
            initialLetter = drawerInitialLetter,
            uiState = uiState,
            onClose = {
              destination = LauncherDestination.HOME
              drawerFocusSearch = false
              drawerInitialLetter = null
              viewModel.onSearchQueryChange("")
            },
            onSearchQueryChange = viewModel::onSearchQueryChange,
            onLaunchApp = { app ->
              val launchedImmediately = viewModel.requestLaunchApp(app)
              if (launchedImmediately) {
                destination = LauncherDestination.HOME
                drawerFocusSearch = false
                drawerInitialLetter = null
                viewModel.onSearchQueryChange("")
              }
            },
            onLaunchShortcut = { shortcut ->
              viewModel.launchShortcut(shortcut)
              destination = LauncherDestination.HOME
              drawerFocusSearch = false
              drawerInitialLetter = null
              viewModel.onSearchQueryChange("")
            },
            onDialNumber = { number ->
              viewModel.dialPhoneNumber(number)
              destination = LauncherDestination.HOME
              drawerFocusSearch = false
              drawerInitialLetter = null
              viewModel.onSearchQueryChange("")
            },
            onOpenUrl = { url ->
              viewModel.openUrl(url)
              destination = LauncherDestination.HOME
              drawerFocusSearch = false
              drawerInitialLetter = null
              viewModel.onSearchQueryChange("")
            },
            onWebSearch = { query ->
              viewModel.openWebSearch(query)
              destination = LauncherDestination.HOME
              drawerFocusSearch = false
              drawerInitialLetter = null
              viewModel.onSearchQueryChange("")
            },
            onOpenAppInfo = viewModel::openAppInfo,
            onToggleFavorite = viewModel::toggleFavorite,
            onRenameApp = viewModel::renameApp,
            onHideApp = viewModel::hideApp,
            onToggleMindfulPause = viewModel::toggleMindfulPausedApp,
            onSelectProfileFilter = viewModel::setDrawerProfileFilter,
            onUninstallApp = viewModel::requestUninstallApp,
            onOpenStorePage = viewModel::openAppStorePage,
            onSelectDrawerLayoutStyle = viewModel::setDrawerLayoutStyle,
            onOpenSettingsSection = { sectionKey ->
              drawerFocusSearch = false
              drawerInitialLetter = null
              viewModel.onSearchQueryChange("")
              settingsTargetSection = sectionKey
              destination = LauncherDestination.SETTINGS
            },
            onLaunchAppWithTimedFocus = { app ->
              viewModel.launchAppWithTimedFocus(app, 5)
              destination = LauncherDestination.HOME
              drawerFocusSearch = false
              drawerInitialLetter = null
              viewModel.onSearchQueryChange("")
            },
          )
        }
        LauncherDestination.SETTINGS -> {
          if (!uiState.settings.useSystemWallpaper &&
            (!uiState.settings.customWallpaperPath.isNullOrBlank() ||
              uiState.settings.coastalBackdropEnabled)
          ) {
            val nowCal = Calendar.getInstance()
            val settingsHour =
              nowCal.get(Calendar.HOUR_OF_DAY) + nowCal.get(Calendar.MINUTE) / 60f
            CoastalGradientOverlay(
              hourOfDay = settingsHour,
              reducedMotion = true,
              parallaxState = null,
              customWallpaperPath = uiState.settings.customWallpaperPath,
              wallpaperDimPercent = uiState.settings.wallpaperDimPercent,
              useSystemWallpaper = false,
              coastalBackdropEnabled = uiState.settings.coastalBackdropEnabled,
            )
          }
          SettingsScreen(
            uiState = uiState,
            onBack = {
              settingsTargetSection = null
              destination = LauncherDestination.HOME
            },
            onSelectThemeMode = viewModel::setThemeMode,
            onSelectAccent = viewModel::setAccent,
            onSelectIconShape = viewModel::setIconShape,
            onToggleCoastalBackdrop = viewModel::setCoastalBackdropEnabled,
            onSearchWeatherCities = viewModel::searchWeatherCities,
            onSelectWeatherLocation = viewModel::selectWeatherLocation,
            onSaveFavorites = viewModel::setFavorites,
            onSaveFolder = viewModel::saveFolder,
            onDeleteFolder = viewModel::deleteFolder,
            onUnhideApp = viewModel::unhideApp,
            onToggleAlphabetIndex = viewModel::setAlphabetIndexEnabled,
            onToggleHideLabels = viewModel::setHideAppLabels,
            onSelectSwipeLeftAction = viewModel::setSwipeLeftAction,
            onSelectSwipeRightAction = viewModel::setSwipeRightAction,
            onSelectDoubleTapAction = viewModel::setDoubleTapAction,
            onToggleFocusModeManual = viewModel::setFocusModeManualEnabled,
            onSaveFocusSchedule = viewModel::setFocusSchedule,
            onSaveFocusEssentials = viewModel::setFocusEssentialApps,
            onSelectFocusTimerDuration = viewModel::setFocusTimerDuration,
            onToggleMindfulPause = viewModel::setMindfulPauseEnabled,
            onSaveMindfulApps = viewModel::setMindfulPausedApps,
            onToggleDailyLaunchCounts = viewModel::setShowDailyLaunchCounts,
            onToggleCalendarPreview = viewModel::setCalendarPreviewEnabled,
            onSelectScrollSpeed = viewModel::setScrollSpeed,
            onToggleHapticFeedback = viewModel::setHapticFeedbackEnabled,
            onToggleReducedMotion = viewModel::setReducedMotionEnabled,
            onCreateDefaultHomeRoleIntent = viewModel::createDefaultHomeRoleIntent,
            onOpenHomeLauncherSettings = viewModel::openHomeLauncherSettings,
            onDefaultLauncherResult = viewModel::onLauncherResumed,
            onReplayWelcomeSetup = {
              viewModel.reopenOnboarding()
              destination = LauncherDestination.HOME
            },
            onResetLayout = viewModel::resetLayout,
            onExportBackupJson = viewModel::exportSettingsBackupJson,
            onImportBackupJson = viewModel::importSettingsBackupJson,
            onSelectClockStyle = viewModel::setClockStyle,
            onToggleClockSeconds = viewModel::setShowClockSeconds,
            onToggleBatteryIndicator = viewModel::setShowBatteryIndicator,
            onPickCustomWallpaper = { uri -> viewModel.pickCustomWallpaper(uri) },
            onClearCustomWallpaper = viewModel::clearCustomWallpaper,
            onChangeWallpaperDimPercent = viewModel::setWallpaperDimPercent,
            onToggleWidgetStack = viewModel::setWidgetStackEnabled,
            onAutoCategorizeFolders = viewModel::autoCategorizeFolders,
            onToggleAutoLaunchSingleMatch = viewModel::setAutoLaunchSingleMatch,
            onToggleBottomAlignFavorites = viewModel::setBottomAlignFavorites,
            onToggleLeftHandedScrubber = viewModel::setLeftHandedScrubber,
            onToggleLockHiddenApps = viewModel::setLockHiddenApps,
            onPickCustomWallpaperWithTarget = viewModel::pickCustomWallpaper,
            onApplyMiamiSunsetWallpaper = viewModel::applyMiamiSunsetWallpaper,
            onUsePhoneSystemWallpaper = viewModel::usePhoneSystemWallpaper,
            onOpenSystemWallpaperPicker = viewModel::openSystemWallpaperPicker,
            onToggleRespectIndividualShapes = viewModel::setRespectIndividualIconShapes,
            onToggleUseDeviceLocation = viewModel::setUseDeviceLocation,
            onUseDeviceLocation = viewModel::detectAndUseDeviceLocation,
            onSelectAppLayoutStyle = viewModel::setAppLayoutStyle,
            onSelectDrawerLayoutStyle = viewModel::setDrawerLayoutStyle,
            onToggleFlipToFocus = viewModel::setFlipToFocusEnabled,
            onToggleAmbientLightAdaptive = viewModel::setAmbientLightAdaptiveEnabled,
            onToggleWeatherPhysicsShimmer = viewModel::setWeatherPhysicsShimmerEnabled,
            onSelectShakeGestureAction = viewModel::setShakeGestureAction,
            onToggleStepCounter = viewModel::setStepCounterEnabled,
            onSelectDailyStepGoal = viewModel::setDailyStepGoal,
            onToggleCompassBarometer = viewModel::setCompassBarometerEnabled,
            onToggleDeskClockMode = viewModel::setDeskClockModeEnabled,
            onSelectHomeMode = viewModel::setActiveHomeMode,
            onToggleAutoSwitchHomeMode = viewModel::setAutoSwitchHomeMode,
            onSaveModeFavorites = viewModel::setModeFavorites,
            onToggleWindDown = viewModel::setWindDownEnabled,
            onSaveWindDownSchedule = viewModel::setWindDownSchedule,
            onToggleNowPlaying = viewModel::setNowPlayingEnabled,
            onToggleFocusChimes = viewModel::setFocusChimesEnabled,
            onToggleSwipeAppShortcuts = viewModel::setSwipeAppShortcutsEnabled,
            onSelectClockFormat = viewModel::setClockFormat,
            onSelectTemperatureUnit = viewModel::setTemperatureUnit,
            onToggleNotificationBadges = viewModel::setNotificationBadgesEnabled,
            onSelectIconPack = viewModel::setSelectedIconPackPackage,
            initialSectionKey = settingsTargetSection,
          )
        }
      }

      AnimatedVisibility(
        visible =
          destination == LauncherDestination.HOME &&
            !uiState.isLoading &&
            !uiState.settings.hasCompletedOnboarding,
        enter = fadeIn(),
        exit = fadeOut(),
      ) {
        OnboardingWelcomeScreen(
          allApps = uiState.allVisibleApps,
          initialAccent = uiState.settings.accent,
          initialShape = uiState.settings.iconShape,
          initialFavorites = uiState.favoriteApps,
          onSelectAccent = viewModel::setAccent,
          onSelectShape = viewModel::setIconShape,
          onFinish = { selected -> viewModel.completeOnboarding(selected) },
          onSkip = { viewModel.completeOnboarding(null) },
          initialClockStyle = uiState.settings.clockStyle,
          initialRespectIndividualShapes = uiState.settings.respectIndividualIconShapes,
          initialUseSystemWallpaper = uiState.settings.useSystemWallpaper,
          isDefaultLauncher = uiState.isDefaultHomeLauncher,
          reducedMotion = uiState.settings.reducedMotionEnabled,
          onSelectClockStyle = viewModel::setClockStyle,
          onToggleRespectIndividualShapes = viewModel::setRespectIndividualIconShapes,
          onUsePhoneSystemWallpaper = viewModel::usePhoneSystemWallpaper,
          onApplyMiamiSunsetWallpaper = { viewModel.applyMiamiSunsetWallpaper() },
          onCreateDefaultHomeRoleIntent = viewModel::createDefaultHomeRoleIntent,
          onOpenHomeLauncherSettings = viewModel::openHomeLauncherSettings,
          onDefaultLauncherResult = viewModel::onLauncherResumed,
        )
      }

      val mindfulTarget = uiState.pendingMindfulApp
      if (mindfulTarget != null) {
        MindfulLaunchDialog(
          app = mindfulTarget,
          onStayPresent = viewModel::dismissMindfulLaunch,
          onContinueToApp = {
            viewModel.confirmMindfulLaunch()
            if (destination == LauncherDestination.ALL_APPS) {
              destination = LauncherDestination.HOME
              drawerFocusSearch = false
              drawerInitialLetter = null
              viewModel.onSearchQueryChange("")
            }
          },
        )
      }
    }
    }
  }
}
