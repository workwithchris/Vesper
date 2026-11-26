package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppRepository
import com.example.data.CalendarRepository
import com.example.data.DailyMindfulTotals
import com.example.data.DeviceLocationResult
import com.example.data.IconPackInfo
import com.example.data.SettingsRepository
import com.example.data.WeatherRepository
import com.example.media.NotificationBadgeRegistry
import com.example.model.AccentOption
import com.example.model.AdaptiveIconShape
import com.example.model.AlphabetSection
import com.example.model.AppFolder
import com.example.model.AppInfo
import com.example.model.AppLayoutStyle
import com.example.model.AppShortcutItem
import com.example.model.BarometerTrend
import com.example.model.CalendarEventPreview
import com.example.model.ClockFormatPreference
import com.example.model.ClockStyle
import com.example.model.DailyTaskItem
import com.example.model.DrawerProfileFilter
import com.example.model.HomeGestureAction
import com.example.model.HomeMode
import com.example.model.LauncherUiState
import com.example.model.MindfulInsights
import com.example.model.ResolvedFolder
import com.example.model.ScrollSpeed
import com.example.model.ShakeGestureAction
import com.example.model.StickyNoteColor
import com.example.model.StickyNoteItem
import com.example.model.TemperatureUnit
import com.example.model.ThemeMode
import com.example.model.TimeOfDayBucket
import com.example.model.WeatherInfo
import com.example.model.WeatherLocation
import com.example.sensors.SensorMath
import com.example.util.FocusAndSearchUtils
import com.example.util.FocusChimePlayer
import com.example.util.FocusTimerAlertManager
import com.example.util.MathEvaluator
import com.example.util.SmartFolderCategorizer
import com.example.util.SmartSearchEngine
import java.util.Calendar
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

  private val appRepository = AppRepository(application)
  private val settingsRepository = SettingsRepository(application)
  private val weatherRepository = WeatherRepository(application)
  private val calendarRepository = CalendarRepository(application)

  private val installedAppsFlow = MutableStateFlow<List<AppInfo>>(emptyList())
  private val isLoadingFlow = MutableStateFlow(true)
  private val searchQueryFlow = MutableStateFlow("")
  private val selectedAppKeyFlow = MutableStateFlow<String?>(null)
  private val weatherFlow = MutableStateFlow(WeatherInfo())
  private val calendarEventFlow = MutableStateFlow<CalendarEventPreview?>(null)
  private val pendingMindfulAppFlow = MutableStateFlow<AppInfo?>(null)
  private val shortcutsFlow = MutableStateFlow<List<AppShortcutItem>>(emptyList())
  private val isDefaultLauncherFlow = MutableStateFlow(appRepository.isDefaultHomeLauncher())
  private val clockPulseFlow = MutableStateFlow(System.currentTimeMillis())
  private val drawerProfileFilterFlow = MutableStateFlow(DrawerProfileFilter.ALL)
  private val isDetectingLocationFlow = MutableStateFlow(false)
  private val locationStatusMessageFlow = MutableStateFlow<String?>(null)
  private val isFlipToFocusActiveFlow = MutableStateFlow(false)
  private val currentPressureHpaFlow = MutableStateFlow<Float?>(null)
  private val availableIconPacksFlow = MutableStateFlow<List<IconPackInfo>>(emptyList())

  private data class CoreSnapshot(
    val rawApps: List<AppInfo>,
    val isLoading: Boolean,
    val query: String,
    val selectedKey: String?,
    val settings: com.example.model.LauncherSettings,
  )

  private data class EnvironmentSnapshot(
    val launchCounts: Map<String, Int>,
    val contextualCounts: Map<String, Int>,
    val mindfulTotals: DailyMindfulTotals,
    val weather: WeatherInfo,
    val nextEvent: CalendarEventPreview?,
  )

  private data class TransientSnapshot(
    val pendingMindful: AppInfo?,
    val shortcuts: List<AppShortcutItem>,
    val isDefaultHome: Boolean,
    val nowMillis: Long,
    val profileFilter: DrawerProfileFilter,
  )

  private val coreStateFlow =
    combine(
      installedAppsFlow,
      isLoadingFlow,
      searchQueryFlow,
      selectedAppKeyFlow,
      settingsRepository.settingsFlow,
    ) { rawApps, isLoading, query, selectedKey, settings ->
      CoreSnapshot(rawApps, isLoading, query, selectedKey, settings)
    }

  private val environmentFlow =
    combine(
      settingsRepository.dailyLaunchCountsFlow,
      settingsRepository.contextualLaunchCountsFlow,
      settingsRepository.dailyMindfulTotalsFlow,
      weatherFlow,
      calendarEventFlow,
    ) { launchCounts, contextualCounts, mindfulTotals, weather, nextEvent ->
      EnvironmentSnapshot(launchCounts, contextualCounts, mindfulTotals, weather, nextEvent)
    }

  private val transientFlow =
    combine(
      pendingMindfulAppFlow,
      shortcutsFlow,
      isDefaultLauncherFlow,
      clockPulseFlow,
      drawerProfileFilterFlow,
    ) { pendingMindful, shortcuts, isDefaultHome, nowMillis, profileFilter ->
      TransientSnapshot(pendingMindful, shortcuts, isDefaultHome, nowMillis, profileFilter)
    }

  private val locationStateFlow =
    combine(isDetectingLocationFlow, locationStatusMessageFlow) { detecting, status ->
      detecting to status
    }

  private data class SensorSnapshot(
    val todaySteps: Int,
    val flipToFocusActive: Boolean,
    val barometerTrend: BarometerTrend,
    val badgeCounts: Map<String, Int>,
    val iconPacks: List<IconPackInfo>,
  )

  private val sensorSnapshotFlow =
    combine(
      settingsRepository.todayStepsCountFlow,
      isFlipToFocusActiveFlow,
      currentPressureHpaFlow,
      settingsRepository.barometerBaselineHpaFlow,
      NotificationBadgeRegistry.counts,
      availableIconPacksFlow,
    ) { values ->
      val steps = values[0] as Int
      val flipActive = values[1] as Boolean
      val currentHpa = values[2] as Float?
      val baselineHpa = values[3] as Float?
      @Suppress("UNCHECKED_CAST")
      val badges = values[4] as Map<String, Int>
      @Suppress("UNCHECKED_CAST")
      val packs = values[5] as List<IconPackInfo>
      val trend =
        if (currentHpa == null) BarometerTrend.STEADY
        else SensorMath.classifyPressureTrend(currentHpa, baselineHpa)
      SensorSnapshot(
        todaySteps = steps,
        flipToFocusActive = flipActive,
        barometerTrend = trend,
        badgeCounts = badges,
        iconPacks = packs,
      )
    }

  val uiState: StateFlow<LauncherUiState> =
    combine(
      coreStateFlow,
      environmentFlow,
      transientFlow,
      locationStateFlow,
      sensorSnapshotFlow,
    ) { core, env, trans, locState, sensorSnap ->
      val settings = core.settings
      val effectiveHomeMode = FocusAndSearchUtils.resolveEffectiveHomeMode(settings, trans.nowMillis)
      val windDownActive = FocusAndSearchUtils.isWindDownActive(settings, trans.nowMillis)
      val focusActive =
        FocusAndSearchUtils.isFocusModeActive(settings, trans.nowMillis) ||
          (settings.flipToFocusEnabled && sensorSnap.flipToFocusActive)

      val enrichedApps =
        core.rawApps
          .map { app ->
            val customLabel = settings.customAppLabels[app.componentKey]
            val launches = env.launchCounts[app.componentKey] ?: 0
            val mindful =
              app.componentKey in settings.mindfulPausedComponentKeys ||
                (focusActive &&
                  settings.focusEssentialComponentKeys.isNotEmpty() &&
                  app.componentKey !in settings.focusEssentialComponentKeys)
            app.copy(
              label = customLabel ?: app.originalLabel,
              dailyLaunchCount = launches,
              isMindfulPaused = mindful,
            )
          }
          .sortedBy { it.label.lowercase() }

      val appByKey = enrichedApps.associateBy { it.componentKey }
      val hiddenApps = enrichedApps.filter { it.componentKey in settings.hiddenComponentKeys }
      val visibleApps = enrichedApps.filter { it.componentKey !in settings.hiddenComponentKeys }
      val visibleByKey = visibleApps.associateBy { it.componentKey }

      val modeSpecificKeys =
        when (effectiveHomeMode) {
          HomeMode.DEFAULT -> emptyList()
          HomeMode.DEEP_WORK -> settings.workModeFavoriteKeys
          HomeMode.CALM -> settings.calmModeFavoriteKeys
          HomeMode.WEEKEND -> settings.weekendModeFavoriteKeys
        }

      val baseFavorites =
        when {
          modeSpecificKeys.isNotEmpty() -> modeSpecificKeys.mapNotNull { visibleByKey[it] }
          settings.favoriteComponentKeys.isEmpty() -> appRepository.resolveDefaultFavorites(visibleApps)
          else -> settings.favoriteComponentKeys.mapNotNull { visibleByKey[it] }
        }

      val favoriteApps =
        if (focusActive && settings.focusEssentialComponentKeys.isNotEmpty() && modeSpecificKeys.isEmpty()) {
          baseFavorites
            .filter { it.componentKey in settings.focusEssentialComponentKeys }
            .ifEmpty { visibleApps.filter { it.componentKey in settings.focusEssentialComponentKeys } }
        } else {
          baseFavorites
        }

      val resolvedFolders =
        settings.folders
          .mapNotNull { folder ->
            val rawFolderApps = folder.componentKeys.mapNotNull { visibleByKey[it] }
            if (rawFolderApps.isEmpty()) {
              null
            } else {
              val sortedApps =
                if (SmartFolderCategorizer.isSmartFolder(folder)) {
                  SmartFolderCategorizer.sortAppsByUsage(rawFolderApps)
                } else {
                  rawFolderApps.sortedByDescending { it.dailyLaunchCount }
                }
              ResolvedFolder(folder = folder, apps = sortedApps)
            }
          }
          .let { folders ->
            val (smart, custom) =
              folders.partition { SmartFolderCategorizer.isSmartFolder(it.folder) }
            val sortedSmart =
              smart.sortedByDescending { resolved ->
                resolved.apps.sumOf { it.dailyLaunchCount }
              }
            sortedSmart + custom
          }

      val hasWorkApps = visibleApps.any { it.isWorkProfile }
      val effectiveProfileFilter =
        if (hasWorkApps) trans.profileFilter else DrawerProfileFilter.ALL
      val profileFilteredApps =
        when (effectiveProfileFilter) {
          DrawerProfileFilter.ALL -> visibleApps
          DrawerProfileFilter.PERSONAL -> visibleApps.filter { !it.isWorkProfile }
          DrawerProfileFilter.WORK -> visibleApps.filter { it.isWorkProfile }
        }

      val trimmedQuery = core.query.trim()
      val quickMath =
        MathEvaluator.evaluateToString(trimmedQuery)
          ?: SmartSearchEngine.evaluateUnitConversion(trimmedQuery)
      val quickAction = FocusAndSearchUtils.detectDrawerQuickAction(trimmedQuery)
      val filteredDrawerApps =
        if (trimmedQuery.isEmpty()) {
          profileFilteredApps
        } else {
          SmartSearchEngine.filterAndRankApps(profileFilteredApps, trimmedQuery)
        }

      val currentHour =
        Calendar.getInstance().apply { timeInMillis = trans.nowMillis }.get(Calendar.HOUR_OF_DAY)
      val activeBucket = TimeOfDayBucket.fromHour(currentHour)

      val frequentDrawerApps =
        if (trimmedQuery.isNotEmpty()) {
          emptyList()
        } else {
          profileFilteredApps
            .mapNotNull { app ->
              val bucketScore =
                (env.contextualCounts["${activeBucket.name}:${app.componentKey}"] ?: 0) * 2
              val totalScore = bucketScore + app.dailyLaunchCount
              if (totalScore > 0) app to totalScore else null
            }
            .sortedByDescending { it.second }
            .map { it.first }
            .take(4)
        }

      val shortcutsByPackage =
        trans.shortcuts
          .groupBy { it.packageName }
          .mapValues { (_, items) -> items.take(3) }

      val matchedShortcuts =
        if (trimmedQuery.length < 2) {
          emptyList()
        } else {
          trans.shortcuts
            .filter {
              it.shortLabel.contains(trimmedQuery, ignoreCase = true) ||
                it.appLabel.contains(trimmedQuery, ignoreCase = true)
            }
            .take(4)
        }

      val drawerSections =
        filteredDrawerApps
          .groupBy { it.initialLetter }
          .entries
          .sortedWith(
            compareBy<Map.Entry<Char, List<AppInfo>>> {
              if (it.key == '#') 1 else 0
            }.thenBy { it.key }
          )
          .map { (letter, apps) -> AlphabetSection(letter = letter, apps = apps) }

      val topLaunchedApps =
        env.launchCounts.entries
          .sortedByDescending { it.value }
          .mapNotNull { (key, count) ->
            val app = appByKey[key] ?: return@mapNotNull null
            app to count
          }
          .take(5)

      val insights =
        MindfulInsights(
          totalLaunchesToday = env.launchCounts.values.sum(),
          stayedPresentToday = env.mindfulTotals.stayedPresentCount,
          continuedAnywayToday = env.mindfulTotals.continuedAnywayCount,
          topLaunchedApps = topLaunchedApps,
        )

      val resolvedPending = trans.pendingMindful?.let { appByKey[it.componentKey] ?: it }

      val matchedSettings = SmartSearchEngine.searchSettings(trimmedQuery)
      val effectiveBadges =
        if (settings.notificationBadgesEnabled) sensorSnap.badgeCounts else emptyMap()

      LauncherUiState(
        isLoading = core.isLoading,
        allApps = enrichedApps,
        hiddenApps = hiddenApps,
        allVisibleApps = visibleApps,
        favoriteApps = favoriteApps,
        homeFolders = resolvedFolders,
        filteredDrawerApps = filteredDrawerApps,
        drawerSections = drawerSections,
        matchedShortcuts = matchedShortcuts,
        drawerQuickAction = quickAction,
        searchQuery = core.query,
        quickMathResult = quickMath,
        selectedAppKey = core.selectedKey,
        settings = settings,
        weather = env.weather,
        nextCalendarEvent = if (settings.calendarPreviewEnabled) env.nextEvent else null,
        pendingMindfulApp = resolvedPending,
        isFocusModeActive = focusActive,
        isDefaultHomeLauncher = trans.isDefaultHome,
        mindfulInsights = insights,
        drawerProfileFilter = effectiveProfileFilter,
        hasWorkProfileApps = hasWorkApps,
        frequentDrawerApps = frequentDrawerApps,
        activeTimeOfDayBucket = activeBucket,
        appShortcutsByPackage = shortcutsByPackage,
        isDetectingLocation = locState.first,
        locationStatusMessage = locState.second,
        todayStepsCount = sensorSnap.todaySteps,
        isFlipToFocusActive = settings.flipToFocusEnabled && sensorSnap.flipToFocusActive,
        barometerTrend = sensorSnap.barometerTrend,
        effectiveHomeMode = effectiveHomeMode,
        isWindDownActive = windDownActive,
        badgeCountsByPackage = effectiveBadges,
        matchedSettingsTargets = matchedSettings,
        availableIconPacks = sensorSnap.iconPacks,
      )
    }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LauncherUiState(),
      )

  init {
    viewModelScope.launch {
      settingsRepository.cachedWeatherFlow.first()?.let { cached ->
        if (!weatherFlow.value.isLive) {
          weatherFlow.value = cached
        }
      }
    }
    refreshInstalledApps()
    startWeatherRefreshLoop()
    startCalendarRefreshLoop()
    startFocusPulseLoop()
  }

  private fun startFocusPulseLoop() {
    viewModelScope.launch {
      settingsRepository.settingsFlow.collectLatest { settings ->
        // Wake precisely at timer expiry or next minute boundary when any schedule is active.
        // Uses collectLatest so editing schedules or starting a new timer immediately re-arms.
        val endMillis = settings.focusTimerEndMillis
        val hasTimeSchedule =
          settings.focusScheduleEnabled ||
            settings.windDownEnabled ||
            settings.autoSwitchHomeMode
        while (isActive) {
          val now = System.currentTimeMillis()
          clockPulseFlow.value = now
          if (endMillis in 1L..now) {
            FocusChimePlayer.playEndChime(getApplication(), settings.focusChimesEnabled)
            settingsRepository.setFocusTimer(settings.focusTimerDurationMinutes, 0L)
            break
          }
          if (!hasTimeSchedule && endMillis <= now) break
          val nextMinuteDelay = 60_000L - (now % 60_000L) + 50L
          val waitMs =
            if (endMillis > now) minOf(nextMinuteDelay, (endMillis - now) + 50L)
            else nextMinuteDelay
          delay(waitMs)
        }
      }
    }
  }

  private fun startWeatherRefreshLoop() {
    viewModelScope.launch {
      while (isActive) {
        fetchAndApplyWeather()
        delay(30 * 60 * 1000L)
      }
    }
  }

  private fun startCalendarRefreshLoop() {
    viewModelScope.launch {
      while (isActive) {
        refreshCalendarEvent()
        delay(5 * 60 * 1000L)
      }
    }
  }

  fun onLauncherResumed() {
    clockPulseFlow.value = System.currentTimeMillis()
    isDefaultLauncherFlow.value = appRepository.isDefaultHomeLauncher()
    refreshCalendarEvent()
    viewModelScope.launch {
      val settings = settingsRepository.settingsFlow.first()
      if (settings.focusTimerEndMillis in 1L..System.currentTimeMillis()) {
        settingsRepository.setFocusTimer(settings.focusTimerDurationMinutes, 0L)
      }
    }
  }

  fun refreshWeather() {
    viewModelScope.launch { fetchAndApplyWeather() }
  }

  suspend fun searchWeatherCities(query: String): List<WeatherLocation> =
    weatherRepository.searchCities(query)

  fun selectWeatherLocation(location: WeatherLocation) {
    viewModelScope.launch {
      locationStatusMessageFlow.value = null
      settingsRepository.setUseDeviceLocation(false)
      settingsRepository.setWeatherLocation(location)
      weatherFlow.value = weatherFlow.value.copy(locationName = location.name, isRefreshing = true)
      val fetched = weatherRepository.fetchWeather(location)
      if (fetched != null) {
        weatherFlow.value = fetched
        settingsRepository.saveCachedWeather(fetched)
      } else {
        weatherFlow.value = weatherFlow.value.copy(isRefreshing = false)
      }
    }
  }

  fun setUseDeviceLocation(enabled: Boolean) {
    viewModelScope.launch {
      settingsRepository.setUseDeviceLocation(enabled)
      if (enabled) {
        detectAndUseDeviceLocationInternal()
      } else {
        locationStatusMessageFlow.value = null
      }
    }
  }

  fun detectAndUseDeviceLocation() {
    viewModelScope.launch {
      settingsRepository.setUseDeviceLocation(true)
      detectAndUseDeviceLocationInternal()
    }
  }

  private suspend fun detectAndUseDeviceLocationInternal() {
    if (isDetectingLocationFlow.value) return
    isDetectingLocationFlow.value = true
    locationStatusMessageFlow.value = "Detecting device location..."
    try {
      when (val result = weatherRepository.detectDeviceLocation()) {
        is DeviceLocationResult.Success -> {
          val resolved = result.location
          settingsRepository.setWeatherLocation(resolved)
          locationStatusMessageFlow.value = "Updated to ${resolved.name}"
          weatherFlow.value = weatherFlow.value.copy(locationName = resolved.name, isRefreshing = true)
          val fetched = weatherRepository.fetchWeather(resolved)
          if (fetched != null) {
            weatherFlow.value = fetched
            settingsRepository.saveCachedWeather(fetched)
          } else {
            weatherFlow.value = weatherFlow.value.copy(isRefreshing = false)
          }
        }
        DeviceLocationResult.PermissionRequired -> {
          locationStatusMessageFlow.value = "Allow location access to detect your city"
        }
        is DeviceLocationResult.Unavailable -> {
          locationStatusMessageFlow.value = result.reason
        }
      }
    } finally {
      isDetectingLocationFlow.value = false
    }
  }

  fun refreshCalendarEvent() {
    viewModelScope.launch {
      val settings = settingsRepository.settingsFlow.first()
      calendarEventFlow.value =
        if (settings.calendarPreviewEnabled && calendarRepository.hasCalendarPermission()) {
          calendarRepository.loadNextUpcomingEvent()
        } else {
          null
        }
    }
  }

  private suspend fun fetchAndApplyWeather() {
    if (weatherFlow.value.isRefreshing) return
    val currentSettings = settingsRepository.settingsFlow.first()
    var location = currentSettings.weatherLocation
    if (currentSettings.useDeviceLocation && weatherRepository.hasLocationPermission()) {
      val detected = weatherRepository.detectDeviceLocation()
      if (detected is DeviceLocationResult.Success) {
        location = detected.location
        if (location != currentSettings.weatherLocation) {
          settingsRepository.setWeatherLocation(location)
        }
      }
    }
    weatherFlow.value = weatherFlow.value.copy(locationName = location.name, isRefreshing = true)
    val fetched = weatherRepository.fetchWeather(location)
    if (fetched != null) {
      weatherFlow.value = fetched
      settingsRepository.saveCachedWeather(fetched)
    } else {
      weatherFlow.value = weatherFlow.value.copy(isRefreshing = false)
    }
  }

  fun refreshInstalledApps() {
    viewModelScope.launch {
      isLoadingFlow.value = installedAppsFlow.value.isEmpty()
      val currentSettings = settingsRepository.settingsFlow.first()
      val iconPackPkg = currentSettings.selectedIconPackPackage
      availableIconPacksFlow.value = appRepository.loadInstalledIconPacks()
      val entries = appRepository.loadInstalledAppEntries(iconPackPackage = iconPackPkg)

      val initialApps =
        entries.map { entry ->
          AppInfo(
            label = entry.label,
            packageName = entry.packageName,
            activityName = entry.activityName,
            icon = entry.cachedIcon,
            isAdaptiveIcon = entry.isAdaptiveIcon,
            isWorkProfile = entry.isWorkProfile,
            userSerialNumber = entry.userSerialNumber,
            appCategory = entry.appCategory,
            isSystemApp = entry.isSystemApp,
            shapeProfile = entry.cachedShapeProfile,
            adaptiveForegroundIcon = entry.cachedForegroundIcon,
            adaptiveAccentArgb = entry.cachedAccentArgb,
            hasMonochromeLayer = entry.cachedHasMonochromeLayer,
          )
        }
      installedAppsFlow.value = initialApps
      isLoadingFlow.value = false

      // Refresh shortcuts cleanly when app acts as shortcut host
      val labelMap = entries.associate { it.packageName to it.label }
      shortcutsFlow.value = appRepository.loadAppShortcuts(labelMap)

      val currentFavorites = currentSettings.favoriteComponentKeys.toSet()
      val uncachedEntries =
        entries
          .filter { it.cachedIcon == null }
          .sortedBy { if (it.componentKey in currentFavorites) 0 else 1 }

      if (uncachedEntries.isEmpty()) return@launch

      val workingList = initialApps.toMutableList()
      val indexByKey = workingList.withIndex().associate { it.value.componentKey to it.index }

      uncachedEntries.chunked(8).forEach { batch ->
        batch.forEach { entry ->
          val assets = appRepository.loadIconForEntry(entry, iconPackPackage = iconPackPkg)
          val idx = indexByKey[entry.componentKey]
          if (idx != null) {
            workingList[idx] =
              workingList[idx].copy(
                icon = assets.bitmap,
                isAdaptiveIcon = assets.isAdaptive,
                shapeProfile = assets.shapeProfile,
                adaptiveForegroundIcon = assets.foregroundBitmap,
                adaptiveAccentArgb = assets.accentArgb,
                hasMonochromeLayer = assets.hasMonochromeLayer,
              )
          }
        }
        installedAppsFlow.value = workingList.toList()
      }
    }
  }

  fun onSearchQueryChange(query: String) {
    searchQueryFlow.value = query
  }

  fun requestLaunchApp(app: AppInfo): Boolean {
    val state = uiState.value
    val settings = state.settings
    val nonEssentialInFocus =
      state.isFocusModeActive &&
        settings.focusEssentialComponentKeys.isNotEmpty() &&
        app.componentKey !in settings.focusEssentialComponentKeys
    val explicitPaused =
      settings.mindfulPauseEnabled && app.componentKey in settings.mindfulPausedComponentKeys

    if (explicitPaused || nonEssentialInFocus) {
      pendingMindfulAppFlow.value = app
      return false
    }
    executeLaunch(app)
    return true
  }

  fun confirmMindfulLaunch() {
    val app = pendingMindfulAppFlow.value ?: return
    pendingMindfulAppFlow.value = null
    viewModelScope.launch { settingsRepository.recordMindfulOutcome(stayedPresent = false) }
    executeLaunch(app)
  }

  fun dismissMindfulLaunch() {
    if (pendingMindfulAppFlow.value != null) {
      pendingMindfulAppFlow.value = null
      viewModelScope.launch { settingsRepository.recordMindfulOutcome(stayedPresent = true) }
    }
  }

  private fun executeLaunch(app: AppInfo) {
    selectedAppKeyFlow.value = app.componentKey
    val launched = appRepository.launchApp(app)
    if (launched) {
      viewModelScope.launch { settingsRepository.incrementDailyLaunchCount(app.componentKey) }
    }
  }

  fun launchShortcut(shortcut: AppShortcutItem) {
    appRepository.launchShortcut(shortcut)
  }

  fun launchAppWithTimedFocus(app: AppInfo, durationMinutes: Int = 5) {
    val clamped = durationMinutes.coerceIn(5, 90)
    val endMillis = System.currentTimeMillis() + clamped * 60_000L
    val chimesOn = uiState.value.settings.focusChimesEnabled
    FocusChimePlayer.playStartChime(getApplication(), chimesOn)
    FocusTimerAlertManager.scheduleCompletionAlert(
      context = getApplication(),
      triggerAtMillis = endMillis,
      durationMinutes = clamped,
      timedAppLabel = app.label,
      playChime = chimesOn,
    )
    viewModelScope.launch { settingsRepository.setFocusTimer(clamped, endMillis) }
    executeLaunch(app)
  }

  fun dialPhoneNumber(number: String?) {
    appRepository.launchDialer(number)
  }

  fun openUrl(url: String) {
    appRepository.openUrl(url)
  }

  fun openWebSearch(query: String) {
    appRepository.openWebSearch(query)
  }

  fun expandNotificationShade() {
    appRepository.expandNotificationShade()
  }

  fun launchCameraShortcut() {
    appRepository.launchCamera(uiState.value.allApps)
  }

  fun openAppInfo(app: AppInfo) {
    appRepository.openAppInfo(app.packageName)
  }

  fun requestUninstallApp(app: AppInfo) {
    appRepository.requestUninstallApp(app.packageName)
  }

  fun openAppStorePage(app: AppInfo) {
    appRepository.openAppStorePage(app.packageName)
  }

  fun openClockApp() {
    appRepository.openClockApp()
  }

  fun openCalendarApp() {
    calendarRepository.openCalendarApp()
  }

  fun openHomeLauncherSettings() {
    appRepository.openHomeSettings()
  }

  fun createDefaultHomeRoleIntent(): Intent? = appRepository.createDefaultHomeRoleIntent()

  private fun resolveActiveEditableFavoriteKeys(
    settings: com.example.model.LauncherSettings,
    effectiveMode: HomeMode,
  ): Pair<HomeMode, List<String>> {
    val modeKeys =
      when (effectiveMode) {
        HomeMode.DEFAULT -> emptyList()
        HomeMode.DEEP_WORK -> settings.workModeFavoriteKeys
        HomeMode.CALM -> settings.calmModeFavoriteKeys
        HomeMode.WEEKEND -> settings.weekendModeFavoriteKeys
      }
    return if (effectiveMode != HomeMode.DEFAULT && modeKeys.isNotEmpty()) {
      effectiveMode to modeKeys
    } else {
      val defaultKeys =
        if (settings.favoriteComponentKeys.isEmpty()) {
          appRepository.resolveDefaultFavorites(uiState.value.allVisibleApps).map { it.componentKey }
        } else {
          settings.favoriteComponentKeys
        }
      HomeMode.DEFAULT to defaultKeys
    }
  }

  fun toggleFavorite(app: AppInfo) {
    viewModelScope.launch {
      val currentSettings = settingsRepository.settingsFlow.first()
      val effectiveMode =
        FocusAndSearchUtils.resolveEffectiveHomeMode(currentSettings, System.currentTimeMillis())
      val (targetMode, currentKeys) = resolveActiveEditableFavoriteKeys(currentSettings, effectiveMode)
      val updated =
        if (app.componentKey in currentKeys) currentKeys - app.componentKey
        else currentKeys + app.componentKey
      if (targetMode == HomeMode.DEFAULT) {
        settingsRepository.setFavorites(updated)
      } else {
        settingsRepository.setModeFavorites(targetMode, updated)
      }
    }
  }

  fun setFavorites(orderedApps: List<AppInfo>) {
    viewModelScope.launch {
      settingsRepository.setFavorites(orderedApps.map { it.componentKey })
    }
  }

  fun reorderFavoriteApps(fromIndex: Int, toIndex: Int) {
    viewModelScope.launch {
      val currentSettings = settingsRepository.settingsFlow.first()
      val effectiveMode =
        FocusAndSearchUtils.resolveEffectiveHomeMode(currentSettings, System.currentTimeMillis())
      val (targetMode, currentKeys) = resolveActiveEditableFavoriteKeys(currentSettings, effectiveMode)
      if (fromIndex !in currentKeys.indices || toIndex !in currentKeys.indices || fromIndex == toIndex) {
        return@launch
      }
      val mutable = currentKeys.toMutableList()
      val moved = mutable.removeAt(fromIndex)
      mutable.add(toIndex, moved)
      if (targetMode == HomeMode.DEFAULT) {
        settingsRepository.setFavorites(mutable)
      } else {
        settingsRepository.setModeFavorites(targetMode, mutable)
      }
    }
  }

  fun moveFavoriteApp(app: AppInfo, delta: Int) {
    viewModelScope.launch {
      val currentSettings = settingsRepository.settingsFlow.first()
      val effectiveMode =
        FocusAndSearchUtils.resolveEffectiveHomeMode(currentSettings, System.currentTimeMillis())
      val (targetMode, currentKeys) = resolveActiveEditableFavoriteKeys(currentSettings, effectiveMode)
      val idx = currentKeys.indexOf(app.componentKey)
      if (idx < 0) return@launch
      val target = (idx + delta).coerceIn(0, currentKeys.lastIndex)
      if (target == idx) return@launch
      val mutable = currentKeys.toMutableList()
      val moved = mutable.removeAt(idx)
      mutable.add(target, moved)
      if (targetMode == HomeMode.DEFAULT) {
        settingsRepository.setFavorites(mutable)
      } else {
        settingsRepository.setModeFavorites(targetMode, mutable)
      }
    }
  }

  fun setDrawerProfileFilter(filter: DrawerProfileFilter) {
    drawerProfileFilterFlow.value = filter
  }

  fun saveFolder(existingId: String?, name: String, apps: List<AppInfo>) {
    val cleanName = name.trim()
    if (cleanName.isEmpty() || apps.isEmpty()) return
    val folderId = existingId ?: UUID.randomUUID().toString()
    viewModelScope.launch {
      settingsRepository.saveFolder(
        AppFolder(id = folderId, name = cleanName, componentKeys = apps.map { it.componentKey })
      )
    }
  }

  fun deleteFolder(folderId: String) {
    viewModelScope.launch { settingsRepository.deleteFolder(folderId) }
  }

  fun autoCategorizeFolders(onResult: (Int) -> Unit = {}) {
    viewModelScope.launch {
      val visibleApps = uiState.value.allVisibleApps
      val existingFolders = settingsRepository.settingsFlow.first().folders
      val merged =
        SmartFolderCategorizer.generateSmartFolders(
          apps = visibleApps,
          existingFolders = existingFolders,
        )
      settingsRepository.replaceFolders(merged)
      val smartCount = merged.count { SmartFolderCategorizer.isSmartFolder(it) }
      onResult(smartCount)
    }
  }

  fun hideApp(app: AppInfo) {
    viewModelScope.launch { settingsRepository.setAppHidden(app.componentKey, true) }
  }

  fun unhideApp(app: AppInfo) {
    viewModelScope.launch { settingsRepository.setAppHidden(app.componentKey, false) }
  }

  fun renameApp(app: AppInfo, customName: String?) {
    viewModelScope.launch { settingsRepository.setCustomLabel(app.componentKey, customName) }
  }

  fun setThemeMode(themeMode: ThemeMode) {
    viewModelScope.launch { settingsRepository.setThemeMode(themeMode) }
  }

  fun setAccent(accent: AccentOption) {
    viewModelScope.launch { settingsRepository.setAccent(accent) }
  }

  fun setIconShape(iconShape: AdaptiveIconShape) {
    viewModelScope.launch { settingsRepository.setIconShape(iconShape) }
  }

  fun setRespectIndividualIconShapes(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setRespectIndividualIconShapes(enabled) }
  }

  fun setCoastalBackdropEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setCoastalBackdropEnabled(enabled) }
  }

  fun setAlphabetIndexEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setAlphabetIndexEnabled(enabled) }
  }

  fun setHideAppLabels(hidden: Boolean) {
    viewModelScope.launch { settingsRepository.setHideAppLabels(hidden) }
  }

  fun setAppLayoutStyle(style: AppLayoutStyle) {
    viewModelScope.launch { settingsRepository.setAppLayoutStyle(style) }
  }

  fun setDrawerLayoutStyle(style: AppLayoutStyle) {
    viewModelScope.launch { settingsRepository.setDrawerLayoutStyle(style) }
  }

  fun setScrollSpeed(speed: ScrollSpeed) {
    viewModelScope.launch { settingsRepository.setScrollSpeed(speed) }
  }

  fun setHapticFeedbackEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setHapticFeedbackEnabled(enabled) }
  }

  fun setMindfulPauseEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setMindfulPauseEnabled(enabled) }
  }

  fun setMindfulPausedApps(apps: List<AppInfo>) {
    viewModelScope.launch {
      settingsRepository.setMindfulPausedApps(apps.map { it.componentKey }.toSet())
    }
  }

  fun toggleMindfulPausedApp(app: AppInfo) {
    viewModelScope.launch { settingsRepository.toggleMindfulPausedApp(app.componentKey) }
  }

  fun setShowDailyLaunchCounts(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setShowDailyLaunchCounts(enabled) }
  }

  fun setCalendarPreviewEnabled(enabled: Boolean) {
    viewModelScope.launch {
      settingsRepository.setCalendarPreviewEnabled(enabled)
      calendarEventFlow.value =
        if (enabled && calendarRepository.hasCalendarPermission()) {
          calendarRepository.loadNextUpcomingEvent()
        } else {
          null
        }
    }
  }

  fun setReducedMotionEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setReducedMotionEnabled(enabled) }
  }

  fun setSwipeLeftAction(action: HomeGestureAction) {
    viewModelScope.launch { settingsRepository.setSwipeLeftAction(action) }
  }

  fun setSwipeRightAction(action: HomeGestureAction) {
    viewModelScope.launch { settingsRepository.setSwipeRightAction(action) }
  }

  fun setDoubleTapAction(action: HomeGestureAction) {
    viewModelScope.launch { settingsRepository.setDoubleTapAction(action) }
  }

  fun setFocusModeManualEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setFocusModeManualEnabled(enabled) }
  }

  fun toggleFocusModeManual() {
    val current = uiState.value.settings.focusModeManualEnabled
    viewModelScope.launch { settingsRepository.setFocusModeManualEnabled(!current) }
  }

  fun setFocusSchedule(enabled: Boolean, startMinutes: Int, endMinutes: Int) {
    viewModelScope.launch { settingsRepository.setFocusSchedule(enabled, startMinutes, endMinutes) }
  }

  fun setFocusEssentialApps(apps: List<AppInfo>) {
    viewModelScope.launch {
      settingsRepository.setFocusEssentialApps(apps.map { it.componentKey }.toSet())
    }
  }

  fun setFocusTimerDuration(durationMinutes: Int) {
    viewModelScope.launch { settingsRepository.setFocusTimerDuration(durationMinutes) }
  }

  fun startFocusTimer(durationMinutes: Int) {
    val clamped = durationMinutes.coerceIn(5, 90)
    val endMillis = System.currentTimeMillis() + clamped * 60_000L
    val chimesOn = uiState.value.settings.focusChimesEnabled
    FocusChimePlayer.playStartChime(getApplication(), chimesOn)
    FocusTimerAlertManager.scheduleCompletionAlert(
      context = getApplication(),
      triggerAtMillis = endMillis,
      durationMinutes = clamped,
      timedAppLabel = null,
      playChime = chimesOn,
    )
    viewModelScope.launch { settingsRepository.setFocusTimer(clamped, endMillis) }
  }

  fun stopFocusTimer() {
    val duration = uiState.value.settings.focusTimerDurationMinutes
    FocusTimerAlertManager.cancelCompletionAlert(getApplication())
    viewModelScope.launch { settingsRepository.setFocusTimer(duration, 0L) }
  }

  fun completeOnboarding(selectedFavorites: List<AppInfo>?) {
    viewModelScope.launch {
      if (!selectedFavorites.isNullOrEmpty()) {
        settingsRepository.setFavorites(selectedFavorites.map { it.componentKey })
      }
      settingsRepository.setHasCompletedOnboarding(true)
    }
  }

  fun reopenOnboarding() {
    viewModelScope.launch { settingsRepository.setHasCompletedOnboarding(false) }
  }

  fun exportSettingsBackupJson(): String =
    SettingsRepository.encodeSettingsBackupJson(uiState.value.settings)

  suspend fun importSettingsBackupJson(json: String): Boolean =
    settingsRepository.importSettingsBackup(json)

  fun setClockStyle(style: ClockStyle) {
    viewModelScope.launch { settingsRepository.setClockStyle(style) }
  }

  fun setShowClockSeconds(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setShowClockSeconds(enabled) }
  }

  fun setShowBatteryIndicator(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setShowBatteryIndicator(enabled) }
  }

  fun pickCustomWallpaper(
    uri: Uri,
    target: AppRepository.WallpaperTarget = AppRepository.WallpaperTarget.HOME_AND_LOCK,
    onResult: (String) -> Unit = {},
  ) {
    viewModelScope.launch {
      when (val outcome = appRepository.applyCustomWallpaper(uri, target)) {
        AppRepository.WallpaperApplyOutcome.AppliedToSystem -> {
          settingsRepository.setUseSystemWallpaper(true)
          settingsRepository.setCustomWallpaperPath(null)
          onResult("Wallpaper updated for phone & launcher")
        }
        is AppRepository.WallpaperApplyOutcome.AppliedFallbackFile -> {
          settingsRepository.setUseSystemWallpaper(false)
          settingsRepository.setCustomWallpaperPath(outcome.filePath)
          onResult("Wallpaper applied inside launcher")
        }
        AppRepository.WallpaperApplyOutcome.Failed -> {
          onResult("Could not apply selected image")
        }
      }
    }
  }

  fun applyMiamiSunsetWallpaper(
    target: AppRepository.WallpaperTarget = AppRepository.WallpaperTarget.HOME_AND_LOCK,
    onResult: (String) -> Unit = {},
  ) {
    viewModelScope.launch {
      appRepository.clearCustomWallpaper(uiState.value.settings.customWallpaperPath)
      settingsRepository.setCustomWallpaperPath(null)
      when (appRepository.applyPresetSunsetWallpaper(target)) {
        AppRepository.WallpaperApplyOutcome.AppliedToSystem -> {
          settingsRepository.setUseSystemWallpaper(true)
          onResult("Miami sunset applied to phone & launcher")
        }
        else -> {
          settingsRepository.setUseSystemWallpaper(false)
          onResult("Miami sunset artwork set for launcher")
        }
      }
    }
  }

  fun usePhoneSystemWallpaper() {
    viewModelScope.launch {
      appRepository.clearCustomWallpaper(uiState.value.settings.customWallpaperPath)
      settingsRepository.setCustomWallpaperPath(null)
      settingsRepository.setUseSystemWallpaper(true)
    }
  }

  fun openSystemWallpaperPicker(): Boolean = appRepository.openSystemWallpaperPicker()

  fun clearCustomWallpaper() {
    usePhoneSystemWallpaper()
  }

  fun setWallpaperDimPercent(percent: Int) {
    viewModelScope.launch { settingsRepository.setWallpaperDimPercent(percent) }
  }

  fun setDailyIntention(intention: String) {
    viewModelScope.launch { settingsRepository.setDailyIntention(intention) }
  }

  fun setWidgetStackEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setWidgetStackEnabled(enabled) }
  }

  fun setAutoLaunchSingleMatch(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setAutoLaunchSingleMatch(enabled) }
  }

  fun setBottomAlignFavorites(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setBottomAlignFavorites(enabled) }
  }

  fun setLeftHandedScrubber(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setLeftHandedScrubber(enabled) }
  }

  fun setLockHiddenApps(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setLockHiddenApps(enabled) }
  }

  fun setQuickScratchpadText(text: String) {
    viewModelScope.launch { settingsRepository.setQuickScratchpadText(text) }
  }

  fun saveStickyNote(
    existingId: String?,
    text: String,
    color: StickyNoteColor,
    isPinned: Boolean,
  ) {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) {
      if (existingId != null) {
        deleteStickyNote(existingId)
      }
      return
    }
    val noteId = existingId ?: UUID.randomUUID().toString()
    viewModelScope.launch {
      settingsRepository.saveStickyNote(
        StickyNoteItem(
          id = noteId,
          text = trimmed,
          color = color,
          isPinned = isPinned,
          updatedAtMillis = System.currentTimeMillis(),
        )
      )
    }
  }

  fun deleteStickyNote(noteId: String) {
    viewModelScope.launch { settingsRepository.deleteStickyNote(noteId) }
  }

  fun togglePinStickyNote(noteId: String) {
    viewModelScope.launch { settingsRepository.togglePinStickyNote(noteId) }
  }

  fun addDailyTask(title: String) {
    val cleanTitle = title.trim()
    if (cleanTitle.isEmpty()) return
    viewModelScope.launch {
      settingsRepository.addDailyTask(
        DailyTaskItem(
          id = UUID.randomUUID().toString(),
          title = cleanTitle,
          isDone = false,
        )
      )
    }
  }

  fun toggleDailyTask(taskId: String) {
    viewModelScope.launch { settingsRepository.toggleDailyTask(taskId) }
  }

  fun deleteDailyTask(taskId: String) {
    viewModelScope.launch { settingsRepository.deleteDailyTask(taskId) }
  }

  fun clearCompletedDailyTasks() {
    viewModelScope.launch { settingsRepository.clearCompletedDailyTasks() }
  }

  fun openSystemWifiPanel() {
    val appContext = getApplication<Application>()
    val panelIntent =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        Intent(Settings.Panel.ACTION_WIFI).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
      } else {
        Intent(Settings.ACTION_WIFI_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
      }
    val started = runCatching { appContext.startActivity(panelIntent) }.isSuccess
    if (!started) {
      runCatching {
        appContext.startActivity(
          Intent(Settings.ACTION_WIFI_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
        )
      }
    }
  }

  fun setFlipToFocusEnabled(enabled: Boolean) {
    if (!enabled) isFlipToFocusActiveFlow.value = false
    viewModelScope.launch { settingsRepository.setFlipToFocusEnabled(enabled) }
  }

  fun onFlipToFocusChanged(active: Boolean) {
    isFlipToFocusActiveFlow.value = active
  }

  fun setAmbientLightAdaptiveEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setAmbientLightAdaptiveEnabled(enabled) }
  }

  fun setWeatherPhysicsShimmerEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setWeatherPhysicsShimmerEnabled(enabled) }
  }

  fun setShakeGestureAction(action: ShakeGestureAction) {
    viewModelScope.launch { settingsRepository.setShakeGestureAction(action) }
  }

  fun setStepCounterEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setStepCounterEnabled(enabled) }
  }

  fun setDailyStepGoal(goal: Int) {
    viewModelScope.launch { settingsRepository.setDailyStepGoal(goal) }
  }

  fun onRawStepSample(rawTotalSteps: Int) {
    viewModelScope.launch {
      settingsRepository.recordRawStepSample(
        rawTotalSteps = rawTotalSteps,
        computeDelta = SensorMath::computeStepsDeltaToday,
      )
    }
  }

  fun setCompassBarometerEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setCompassBarometerEnabled(enabled) }
  }

  fun onBarometerPressureSample(pressureHpa: Float) {
    currentPressureHpaFlow.value = pressureHpa
    viewModelScope.launch {
      settingsRepository.recordBarometerSample(pressureHpa, System.currentTimeMillis())
    }
  }

  fun setDeskClockModeEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setDeskClockModeEnabled(enabled) }
  }

  fun setActiveHomeMode(mode: HomeMode) {
    viewModelScope.launch { settingsRepository.setActiveHomeMode(mode) }
  }

  fun setAutoSwitchHomeMode(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setAutoSwitchHomeMode(enabled) }
  }

  fun setModeFavorites(mode: HomeMode, apps: List<AppInfo>) {
    viewModelScope.launch {
      settingsRepository.setModeFavorites(mode, apps.map { it.componentKey })
    }
  }

  fun setWindDownEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setWindDownEnabled(enabled) }
  }

  fun setWindDownSchedule(startMinutes: Int, endMinutes: Int) {
    viewModelScope.launch { settingsRepository.setWindDownSchedule(startMinutes, endMinutes) }
  }

  fun setTomorrowPriority(priority: String) {
    viewModelScope.launch { settingsRepository.setTomorrowPriority(priority) }
  }

  fun setNowPlayingEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setNowPlayingEnabled(enabled) }
  }

  fun setFocusChimesEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setFocusChimesEnabled(enabled) }
  }

  fun setSwipeAppShortcutsEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setSwipeAppShortcutsEnabled(enabled) }
  }

  fun setClockFormat(format: ClockFormatPreference) {
    viewModelScope.launch { settingsRepository.setClockFormat(format) }
  }

  fun setTemperatureUnit(unit: TemperatureUnit) {
    viewModelScope.launch { settingsRepository.setTemperatureUnit(unit) }
  }

  fun setNotificationBadgesEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setNotificationBadgesEnabled(enabled) }
  }

  fun setSelectedIconPackPackage(packageName: String?) {
    viewModelScope.launch {
      settingsRepository.setSelectedIconPackPackage(packageName)
      appRepository.clearIconCache()
      refreshInstalledApps()
    }
  }

  fun addPinnedWidgetId(widgetId: Int) {
    viewModelScope.launch { settingsRepository.addPinnedWidgetId(widgetId) }
  }

  fun removePinnedWidgetId(widgetId: Int) {
    viewModelScope.launch { settingsRepository.removePinnedWidgetId(widgetId) }
  }

  fun resetLayout() {
    viewModelScope.launch {
      selectedAppKeyFlow.value = null
      isFlipToFocusActiveFlow.value = false
      FocusTimerAlertManager.cancelCompletionAlert(getApplication())
      appRepository.clearCustomWallpaper(uiState.value.settings.customWallpaperPath)
      appRepository.clearIconCache()
      settingsRepository.resetLayout()
      refreshInstalledApps()
    }
  }
}
