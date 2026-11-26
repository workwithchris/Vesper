package com.example.ui.home

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppInfo
import com.example.model.DailyTaskItem
import com.example.model.HomeMode
import com.example.model.LauncherUiState
import com.example.model.StickyNoteItem
import com.example.model.WeatherEffectType
import com.example.sensors.CompassBarometerSnapshot
import com.example.ui.components.FramedAppIcon
import com.example.ui.theme.GeistMonoNumericStyle
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLauncherIsDark
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.util.LauncherHapticEvent
import com.example.util.LauncherHaptics
import com.example.widgets.PinnedAndroidWidgetCard
import com.example.widgets.rememberAppWidgetHostManager
import kotlinx.coroutines.delay

private val LocalTiltSpecular = compositionLocalOf { Offset.Zero }

@Composable
internal fun HomeFocusDailyPage(
  uiState: LauncherUiState,
  hapticsEnabled: Boolean,
  launcherHaptics: LauncherHaptics,
  onOpenIntentionDialog: () -> Unit,
  onOpenScratchpadDialog: () -> Unit,
  onAddStickyNote: () -> Unit,
  onEditStickyNote: (StickyNoteItem) -> Unit,
  onTogglePinStickyNote: (String) -> Unit,
  onOpenAddTaskDialog: () -> Unit,
  onToggleDailyTask: (String) -> Unit,
  onDeleteDailyTask: (String) -> Unit,
  onClearCompletedTasks: () -> Unit,
  onStartFocusTimer: (Int) -> Unit,
  onStopFocusTimer: () -> Unit,
  onToggleFocusMode: () -> Unit,
  onLaunchApp: (AppInfo) -> Unit,
  tiltX: Float = 0f,
  tiltY: Float = 0f,
  hasStepPermission: Boolean = false,
  hasStepSensor: Boolean = false,
  onRequestStepPermission: () -> Unit = {},
  onSelectHomeMode: (HomeMode) -> Unit = {},
  onToggleAutoSwitchHomeMode: (Boolean) -> Unit = {},
  onOpenBoxBreathing: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val totalLaunches =
    remember(uiState.allVisibleApps) { uiState.allVisibleApps.sumOf { it.dailyLaunchCount } }
  val topTodayApps =
    remember(uiState.allVisibleApps) {
      uiState.allVisibleApps
        .filter { it.dailyLaunchCount > 0 }
        .sortedByDescending { it.dailyLaunchCount }
        .take(3)
    }
  val maxLaunchCount = remember(topTodayApps) { (topTodayApps.maxOfOrNull { it.dailyLaunchCount } ?: 1).coerceAtLeast(1) }

  var liveNowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
  val endMillis = uiState.settings.focusTimerEndMillis
  val timerRunning = endMillis > liveNowMillis
  LaunchedEffect(timerRunning, endMillis) {
    while (timerRunning && System.currentTimeMillis() < endMillis) {
      liveNowMillis = System.currentTimeMillis()
      delay(1_000L)
    }
    liveNowMillis = System.currentTimeMillis()
  }

  CompositionLocalProvider(LocalTiltSpecular provides Offset(tiltX, tiltY)) {
  Column(
    modifier =
      modifier
        .verticalScroll(rememberScrollState())
        .padding(top = 18.dp, bottom = 14.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    PageSectionHeader(
      indexLabel = "02 / FOCUS & DAILY",
      badgeText = if (uiState.isFocusModeActive) "DEEP FOCUS" else "CALM FLOW",
      badgeActive = uiState.isFocusModeActive,
    )

    if (uiState.settings.stepCounterEnabled) {
      DailyStepRingCard(
        stepsToday = uiState.todayStepsCount,
        stepGoal = uiState.settings.dailyStepGoal,
        hasPermission = hasStepPermission,
        hasHardwareSensor = hasStepSensor,
        launcherHaptics = launcherHaptics,
        onRequestPermission = onRequestStepPermission,
        tiltX = tiltX,
        tiltY = tiltY,
      )
    }

    // 1. Daily Intention / Evening Wind-Down Tomorrow's #1 Priority Card
    val isWindDown = uiState.isWindDownActive
    val anchorText =
      if (isWindDown) uiState.settings.tomorrowPriority else uiState.settings.dailyIntention
    val hasIntention = anchorText.isNotBlank()
    BentoGlassCard(
      onClick = {
        launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
        onOpenIntentionDialog()
      },
      accentTint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.testTag("page1_intention_card"),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(
            imageVector = Icons.Outlined.TaskAlt,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = if (isWindDown) "TOMORROW'S #1 PRIORITY" else "TODAY'S ANCHOR",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        BentoPillBadge(
          text = if (hasIntention) "Edit" else "Set",
          highlighted = hasIntention,
        )
      }
      Spacer(modifier = Modifier.height(10.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier
              .width(3.dp)
              .height(34.dp)
              .clip(CircleShape)
              .background(
                Brush.verticalGradient(
                  listOf(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                  )
                )
              ),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
          text =
            when {
              hasIntention -> anchorText
              isWindDown -> "Tap to capture one quiet priority for tomorrow"
              else -> "Tap to anchor one quiet priority for today"
            },
          style =
            MaterialTheme.typography.titleMedium.copy(
              fontFamily = PlusJakartaSansFamily,
              fontSize = 17.sp,
              lineHeight = 23.sp,
              fontWeight = if (hasIntention) FontWeight.Medium else FontWeight.Normal,
            ),
          color =
            if (hasIntention) MaterialTheme.colorScheme.onBackground
            else MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    // 1a. Contextual Home Modes Quick Switcher
    HomeModeRowCard(
      effectiveMode = uiState.effectiveHomeMode,
      manualMode = uiState.settings.activeHomeMode,
      autoSwitchEnabled = uiState.settings.autoSwitchHomeMode,
      onSelectMode = { mode ->
        launcherHaptics.trigger(LauncherHapticEvent.CONFIRM_ACTION)
        onSelectHomeMode(mode)
      },
      onToggleAutoSwitch = onToggleAutoSwitchHomeMode,
    )

    // 1b. Color-Coded Sticky Notes Pinboard
    StickyNotesPinboardCard(
      notes = uiState.settings.stickyNotes,
      launcherHaptics = launcherHaptics,
      onAddNote = onAddStickyNote,
      onEditNote = onEditStickyNote,
      onTogglePin = onTogglePinStickyNote,
    )

    // 1c. Daily Micro-Checklist Card
    DailyChecklistCard(
      tasks = uiState.settings.dailyTasks,
      launcherHaptics = launcherHaptics,
      onAddTask = onOpenAddTaskDialog,
      onToggleTask = onToggleDailyTask,
      onDeleteTask = onDeleteDailyTask,
      onClearDone = onClearCompletedTasks,
    )

    // 2. Focus Session Studio Card with Live Dial Ring
    BentoGlassCard(
      accentTint = if (uiState.isFocusModeActive) MaterialTheme.colorScheme.primary else null,
      modifier = Modifier.testTag("page1_focus_session_card"),
    ) {
      val durationMin = uiState.settings.focusTimerDurationMinutes.coerceIn(5, 90)
      val remainingMs = (endMillis - liveNowMillis).coerceAtLeast(0L)
      val totalMs = (durationMin * 60_000L).coerceAtLeast(1L)
      val progress =
        if (timerRunning) (1f - (remainingMs.toFloat() / totalMs.toFloat())).coerceIn(0.05f, 1f)
        else if (uiState.isFocusModeActive) 1f
        else 0.28f

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        FocusRingDial(
          progress = progress,
          centerText =
            if (timerRunning) "${((remainingMs / 1000L) / 60L).coerceAtLeast(1)}m"
            else "${durationMin}m",
          active = uiState.isFocusModeActive || timerRunning,
        )

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(
                imageVector = Icons.Outlined.SelfImprovement,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = "FOCUS SESSION",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            BentoPillBadge(
              text =
                if (uiState.isFocusModeActive) "${uiState.settings.focusEssentialComponentKeys.size} ESSENTIALS"
                else "STANDBY",
              highlighted = uiState.isFocusModeActive,
            )
          }
          Text(
            text =
              if (timerRunning) "Sprint in progress · stay uninterrupted"
              else if (uiState.isFocusModeActive) "Non-essential apps softly paused"
              else "Quiet timer & distraction shield ready",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      HeroFocusTimerBar(
        isFocusModeActive = uiState.isFocusModeActive,
        focusTimerEndMillis = uiState.settings.focusTimerEndMillis,
        defaultDurationMinutes = durationMin,
        hapticEnabled = hapticsEnabled,
        onStartTimer = onStartFocusTimer,
        onStopTimer = onStopFocusTimer,
        onToggleFocusMode = onToggleFocusMode,
        tagPrefix = "page1",
      )

      Spacer(modifier = Modifier.height(8.dp))
      OutlinedButton(
        onClick = {
          launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
          onOpenBoxBreathing()
        },
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("page1_breathe_button"),
      ) {
        Icon(
          imageVector = Icons.Outlined.Air,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "Guided 4·4·4·4 Breathing",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }

    // 3. Notebook-Ruled Quick Scratchpad Card
    val noteText = uiState.settings.quickScratchpadText
    val ruleColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
    BentoGlassCard(
      onClick = {
        launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
        onOpenScratchpadDialog()
      },
      modifier = Modifier.testTag("page1_scratchpad_card"),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(
            imageVector = Icons.Outlined.Edit,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "QUICK SCRATCHPAD",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        BentoPillBadge(
          text = if (noteText.isNotBlank()) "${noteText.length} chars" else "Jot note",
          highlighted = false,
        )
      }
      Spacer(modifier = Modifier.height(8.dp))
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .drawBehind {
              val stepPx = 22.dp.toPx()
              var y = stepPx
              while (y < size.height) {
                drawLine(
                  color = ruleColor,
                  start = Offset(0f, y),
                  end = Offset(size.width, y),
                  strokeWidth = 1f,
                )
                y += stepPx
              }
            }
            .padding(vertical = 2.dp),
      ) {
        Text(
          text =
            if (noteText.isNotBlank()) noteText
            else "Tap to jot a thought or quick checklist...",
          style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
          color =
            if (noteText.isNotBlank()) MaterialTheme.colorScheme.onBackground
            else MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 4,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    // 4. Mindful Insights Bento Card
    BentoGlassCard(modifier = Modifier.testTag("page1_mindful_insights_card")) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "MINDFUL INSIGHTS",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "$totalLaunches launches · ${uiState.settings.mindfulPausedComponentKeys.size} guarded",
          style = GeistMonoNumericStyle,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        BentoMetricTile(
          label = "TODAY",
          value = "$totalLaunches",
          unit = "opens",
          highlighted = totalLaunches > 0,
          modifier = Modifier.weight(1f),
        )
        BentoMetricTile(
          label = "GUARDED",
          value = "${uiState.settings.mindfulPausedComponentKeys.size}",
          unit = "apps",
          highlighted = uiState.settings.mindfulPausedComponentKeys.isNotEmpty(),
          modifier = Modifier.weight(1f),
        )
      }

      if (topTodayApps.isNotEmpty()) {
        Spacer(modifier = Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          topTodayApps.forEach { app ->
            val ratio = (app.dailyLaunchCount.toFloat() / maxLaunchCount.toFloat()).coerceIn(0.12f, 1f)
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .clickable {
                    launcherHaptics.trigger(LauncherHapticEvent.APP_LAUNCH)
                    onLaunchApp(app)
                  }
                  .minimumInteractiveComponentSize()
                  .padding(horizontal = 6.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              FramedAppIcon(app = app, frameSize = 24.dp)
              Spacer(modifier = Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  text = app.label,
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                  color = MaterialTheme.colorScheme.onBackground,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Box(
                  modifier =
                    Modifier
                      .fillMaxWidth(0.88f)
                      .height(3.dp)
                      .clip(CircleShape)
                      .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                ) {
                  Box(
                    modifier =
                      Modifier
                        .fillMaxWidth(ratio)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                  )
                }
              }
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "${app.dailyLaunchCount}×",
                style = GeistMonoNumericStyle,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }
    }
  }
  }
}

@Composable
internal fun HomeAtmosSpacesPage(
  uiState: LauncherUiState,
  currentTimeMillis: Long,
  launcherHaptics: LauncherHaptics,
  onRefreshWeather: () -> Unit,
  onShowCityPicker: () -> Unit,
  onOpenCalendar: () -> Unit,
  onAutoCategorizeFolders: () -> Unit,
  onLaunchApp: (AppInfo) -> Unit,
  onOpenDrawer: (Boolean, Char?) -> Unit,
  onOpenQuickCalc: () -> Unit,
  onOpenClockAlarms: () -> Unit,
  onOpenWifiPanel: () -> Unit,
  tiltX: Float = 0f,
  tiltY: Float = 0f,
  compassBarometerSnapshot: CompassBarometerSnapshot = CompassBarometerSnapshot(),
  onOpenDeskClock: () -> Unit = {},
  onAddPinnedWidget: (Int) -> Unit = {},
  onRemovePinnedWidget: (Int) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val weather = uiState.weather
  val tempUnit = uiState.settings.temperatureUnit
  val widgetHostManager = rememberAppWidgetHostManager()
  var pendingWidgetId by remember { mutableStateOf<Int?>(null) }

  val widgetConfigureLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      val widgetId = pendingWidgetId ?: return@rememberLauncherForActivityResult
      pendingWidgetId = null
      if (result.resultCode == Activity.RESULT_OK) {
        onAddPinnedWidget(widgetId)
      } else {
        widgetHostManager.deleteId(widgetId)
      }
    }

  val widgetBindLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      val widgetId = pendingWidgetId ?: return@rememberLauncherForActivityResult
      if (result.resultCode == Activity.RESULT_OK) {
        val info = widgetHostManager.getProviderInfo(widgetId)
        val configureComponent = info?.configure
        if (configureComponent != null) {
          val cfgIntent =
            Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
              component = configureComponent
              putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            }
          runCatching { widgetConfigureLauncher.launch(cfgIntent) }.onFailure {
            pendingWidgetId = null
            onAddPinnedWidget(widgetId)
          }
        } else {
          pendingWidgetId = null
          onAddPinnedWidget(widgetId)
        }
      } else {
        pendingWidgetId = null
        widgetHostManager.deleteId(widgetId)
      }
    }

  val widgetPickLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      val widgetId =
        result.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
          ?: pendingWidgetId
          ?: AppWidgetManager.INVALID_APPWIDGET_ID
      if (result.resultCode != Activity.RESULT_OK || widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
        pendingWidgetId?.let { widgetHostManager.deleteId(it) }
        pendingWidgetId = null
        return@rememberLauncherForActivityResult
      }
      val info = widgetHostManager.getProviderInfo(widgetId)
      if (info == null) {
        val provider =
          result.data?.getParcelableExtra<ComponentName>(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER)
        if (provider != null) {
          val bound =
            runCatching { widgetHostManager.appWidgetManager.bindAppWidgetIdIfAllowed(widgetId, provider) }
              .getOrDefault(false)
          if (!bound) {
            pendingWidgetId = widgetId
            val bindIntent =
              Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider)
              }
            runCatching { widgetBindLauncher.launch(bindIntent) }.onFailure {
              pendingWidgetId = null
              widgetHostManager.deleteId(widgetId)
            }
            return@rememberLauncherForActivityResult
          }
        }
      }
      val resolvedInfo = widgetHostManager.getProviderInfo(widgetId)
      val configureComponent = resolvedInfo?.configure
      if (configureComponent != null) {
        pendingWidgetId = widgetId
        val cfgIntent =
          Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
            component = configureComponent
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
          }
        runCatching { widgetConfigureLauncher.launch(cfgIntent) }.onFailure {
          pendingWidgetId = null
          onAddPinnedWidget(widgetId)
        }
      } else {
        pendingWidgetId = null
        onAddPinnedWidget(widgetId)
      }
    }

  val frequentApps =
    remember(uiState.allVisibleApps) {
      uiState.allVisibleApps.sortedByDescending { it.dailyLaunchCount }.take(4)
    }

  val atmosOrbColor =
    when {
      weather.effectType == WeatherEffectType.THUNDERSTORM -> Color(0xFF7B7EFF)
      weather.effectType == WeatherEffectType.RAIN -> Color(0xFF4FB3FF)
      weather.effectType == WeatherEffectType.HEAT_HAZE -> Color(0xFFFF8F52)
      !weather.isDay -> Color(0xFF8A94FF)
      else -> Color(0xFFFFB26B)
    }

  CompositionLocalProvider(LocalTiltSpecular provides Offset(tiltX, tiltY)) {
  Column(
    modifier =
      modifier
        .verticalScroll(rememberScrollState())
        .padding(top = 18.dp, bottom = 14.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    PageSectionHeader(
      indexLabel = "03 / ATMOS & SPACES",
      badgeText = if (weather.isLive) "LIVE SKY" else "CACHED SKY",
      badgeActive = weather.isLive,
    )

    // 1. Atmospheric Horizon Weather Bento Card
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = MaterialTheme.colorScheme.surface.copy(alpha = if (LocalLauncherIsDark.current) 0.74f else 0.88f),
      border = BorderStroke(1.dp, atmosOrbColor.copy(alpha = 0.34f)),
      modifier = Modifier.fillMaxWidth().testTag("page2_weather_card"),
    ) {
      Box(modifier = Modifier.fillMaxWidth()) {
        Canvas(modifier = Modifier.matchParentSize()) {
          val orbCenter = Offset(size.width * 0.84f, size.height * 0.22f)
          drawCircle(
            brush =
              Brush.radialGradient(
                colors =
                  listOf(
                    atmosOrbColor.copy(alpha = 0.30f),
                    atmosOrbColor.copy(alpha = 0.08f),
                    Color.Transparent,
                  ),
                center = orbCenter,
                radius = size.width * 0.52f,
              ),
            center = orbCenter,
            radius = size.width * 0.52f,
          )
          val wavePath =
            Path().apply {
              moveTo(0f, size.height * 0.82f)
              cubicTo(
                size.width * 0.32f,
                size.height * 0.72f,
                size.width * 0.68f,
                size.height * 0.90f,
                size.width,
                size.height * 0.78f,
              )
            }
          drawPath(
            path = wavePath,
            color = atmosOrbColor.copy(alpha = 0.16f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
          )
        }

        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
          ) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              Text(
                text = tempUnit.formatShort(weather.temperatureCelsius),
                style =
                  MaterialTheme.typography.displayMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-1.5).sp,
                  ),
                color = MaterialTheme.colorScheme.onBackground,
              )
              Column(modifier = Modifier.padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(
                    text = weather.locationName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                  )
                  if (uiState.settings.useDeviceLocation) {
                    Icon(
                      imageVector = Icons.Outlined.MyLocation,
                      contentDescription = "Using device location",
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(13.dp),
                    )
                  }
                }
                Text(
                  text = weather.conditionLabel,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (weather.updatedAtMillis > 0L) {
                  val minsAgo = ((currentTimeMillis - weather.updatedAtMillis) / 60_000L).coerceAtLeast(0L)
                  val updatedLabel =
                    when {
                      minsAgo < 1L -> "Updated just now"
                      minsAgo < 60L -> "Updated ${minsAgo}m ago"
                      else -> "Updated ${minsAgo / 60L}h ago"
                    }
                  Text(
                    text = updatedLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    modifier = Modifier.testTag("page2_weather_updated_label"),
                  )
                }
              }
            }

            IconButton(
              onClick = {
                launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
                onRefreshWeather()
              },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("page2_weather_refresh_button"),
            ) {
              if (weather.isRefreshing) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.primary,
                )
              } else {
                Icon(
                  imageVector = Icons.Outlined.Refresh,
                  contentDescription = "Refresh weather",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(14.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            WeatherTelemetryChip(
              icon = Icons.Outlined.Thermostat,
              label = "FEELS",
              value = tempUnit.formatWithUnit(weather.apparentTemperatureCelsius),
              accent = atmosOrbColor,
              modifier = Modifier.weight(1f),
            )
            WeatherTelemetryChip(
              icon = Icons.Outlined.Air,
              label = "WIND",
              value = "${weather.windSpeedKmh} km/h",
              accent = atmosOrbColor,
              modifier = Modifier.weight(1f),
            )
            WeatherTelemetryChip(
              icon = Icons.Outlined.Cloud,
              label = "CLOUD",
              value = "${weather.cloudCoverPercent}%",
              accent = atmosOrbColor,
              modifier = Modifier.weight(1f),
            )
          }

          if (weather.dailyForecast.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
              modifier = Modifier.fillMaxWidth().testTag("page2_weather_forecast_row"),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              weather.dailyForecast.take(3).forEach { day ->
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                  border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                  modifier = Modifier.weight(1f),
                ) {
                  Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                  ) {
                    Text(
                      text = day.dayLabel,
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                    )
                    Text(
                      text = "${tempUnit.formatShort(day.maxTempCelsius)} / ${tempUnit.formatShort(day.minTempCelsius)}",
                      style = GeistMonoNumericStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                      color = MaterialTheme.colorScheme.onBackground,
                      maxLines = 1,
                    )
                    val dayCondition =
                      when (day.effectType) {
                        WeatherEffectType.THUNDERSTORM -> "Storm"
                        WeatherEffectType.RAIN -> "Rain"
                        WeatherEffectType.CLOUDY -> "Cloudy"
                        WeatherEffectType.HEAT_HAZE -> "Warm"
                        WeatherEffectType.CLEAR_BREEZE -> "Clear"
                      }
                    Text(
                      text = dayCondition,
                      style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                      color = atmosOrbColor,
                      maxLines = 1,
                    )
                  }
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(12.dp))
          OutlinedButton(
            onClick = {
              launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
              onShowCityPicker()
            },
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.minimumInteractiveComponentSize().testTag("page2_change_city_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.LocationOn,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(15.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = if (uiState.settings.useDeviceLocation) "Device location · Change" else "Change coastal city",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }

    // 1b. Live Offline Compass & Barometer Strip
    if (uiState.settings.compassBarometerEnabled) {
      CompassBarometerStrip(
        snapshot = compassBarometerSnapshot,
        barometerTrend = uiState.barometerTrend,
        tiltX = tiltX,
        tiltY = tiltY,
      )
    }

    // 2. Next Calendar Event Timeline Card
    val nextEvent = uiState.nextCalendarEvent
    if (nextEvent != null) {
      BentoGlassCard(
        onClick = {
          launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
          onOpenCalendar()
        },
        accentTint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.testTag("page2_calendar_card"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
              modifier =
                Modifier
                  .size(10.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.primary),
            )
            Box(
              modifier =
                Modifier
                  .width(2.dp)
                  .height(22.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
            )
          }

          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(
                imageVector = Icons.Outlined.CalendarToday,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(13.dp),
              )
              Text(
                text = "NEXT UP",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              BentoPillBadge(
                text = formatRelativeEventTime(nextEvent, currentTimeMillis).uppercase(),
                highlighted = true,
              )
            }
            Text(
              text = nextEvent.title,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
              color = MaterialTheme.colorScheme.onBackground,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }

    // 2b. Quick Launcher Utilities Deck (Torch, Calc, Timers, Wi-Fi, Desk Clock)
    QuickUtilitiesDeckCard(
      launcherHaptics = launcherHaptics,
      onOpenQuickCalc = onOpenQuickCalc,
      onOpenClockAlarms = onOpenClockAlarms,
      onOpenWifiPanel = onOpenWifiPanel,
      onOpenDeskClock = onOpenDeskClock,
    )

    // 3. Smart Spaces 2x2 Bento Quick-Launch Card
    BentoGlassCard(modifier = Modifier.testTag("page2_spaces_card")) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(
            imageVector = Icons.Outlined.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "SMART SPACES",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          BentoPillBadge(text = "${uiState.homeFolders.size} folders", highlighted = false)
        }

        OutlinedButton(
          onClick = {
            launcherHaptics.trigger(LauncherHapticEvent.CONFIRM_ACTION)
            onAutoCategorizeFolders()
          },
          shape = RoundedCornerShape(8.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
          colors =
            ButtonDefaults.outlinedButtonColors(
              containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
              contentColor = MaterialTheme.colorScheme.primary,
            ),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
          modifier = Modifier.minimumInteractiveComponentSize().testTag("page2_auto_group_button"),
        ) {
          Text("Auto-group", style = MaterialTheme.typography.labelMedium)
        }
      }

      if (frequentApps.isNotEmpty()) {
        Spacer(modifier = Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          frequentApps.chunked(2).forEach { pair ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              pair.forEach { app ->
                Surface(
                  onClick = {
                    launcherHaptics.trigger(LauncherHapticEvent.APP_LAUNCH)
                    onLaunchApp(app)
                  },
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
                  border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                  modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    FramedAppIcon(app = app, frameSize = 26.dp)
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = app.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      if (app.dailyLaunchCount > 0) {
                        Text(
                          text = "${app.dailyLaunchCount}× today",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.primary,
                        )
                      }
                    }
                  }
                }
              }
              if (pair.size == 1) {
                Spacer(modifier = Modifier.weight(1f))
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      Surface(
        onClick = {
          launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
          onOpenDrawer(true, null)
        },
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("page2_open_drawer_button"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Browse all ${uiState.allVisibleApps.size} apps",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }

    // 4. Native Android App Widgets Host Card
    BentoGlassCard(modifier = Modifier.testTag("page2_widgets_card")) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(
            imageVector = Icons.Outlined.Widgets,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "ANDROID WIDGETS",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (uiState.settings.pinnedWidgetIds.isNotEmpty()) {
            BentoPillBadge(text = "${uiState.settings.pinnedWidgetIds.size}", highlighted = false)
          }
        }

        OutlinedButton(
          onClick = {
            launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
            runCatching {
              val allocatedId = widgetHostManager.allocateId()
              pendingWidgetId = allocatedId
              val pickIntent =
                Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).apply {
                  putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, allocatedId)
                }
              widgetPickLauncher.launch(pickIntent)
            }
          },
          shape = CircleShape,
          border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
          colors =
            ButtonDefaults.outlinedButtonColors(
              containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
              contentColor = MaterialTheme.colorScheme.primary,
            ),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
          modifier = Modifier.minimumInteractiveComponentSize().testTag("page2_add_widget_button"),
        ) {
          Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(14.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Add widget", style = MaterialTheme.typography.labelSmall)
        }
      }

      if (uiState.settings.pinnedWidgetIds.isEmpty()) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = "Pin any Android app widget here (Calendar, Spotify, Keep, Weather) while keeping Home distraction-free.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        Spacer(modifier = Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          uiState.settings.pinnedWidgetIds.forEach { widgetId ->
            PinnedAndroidWidgetCard(
              appWidgetId = widgetId,
              hostManager = widgetHostManager,
              onRemove = { id ->
                launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
                widgetHostManager.deleteId(id)
                onRemovePinnedWidget(id)
              },
            )
          }
        }
      }
    }
  }
  }
}

@Composable
private fun StickyNotesPinboardCard(
  notes: List<StickyNoteItem>,
  launcherHaptics: LauncherHaptics,
  onAddNote: () -> Unit,
  onEditNote: (StickyNoteItem) -> Unit,
  onTogglePin: (String) -> Unit,
) {
  BentoGlassCard(modifier = Modifier.testTag("page1_sticky_notes_card")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        modifier = Modifier.weight(1f).padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.StickyNote2,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = "STICKY NOTES",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (notes.isNotEmpty()) {
          BentoPillBadge(text = "${notes.size}", highlighted = false)
        }
      }

      OutlinedButton(
        onClick = {
          launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
          onAddNote()
        },
        shape = CircleShape,
        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        colors =
          ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            contentColor = MaterialTheme.colorScheme.primary,
          ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        modifier = Modifier.minimumInteractiveComponentSize().testTag("page1_add_sticky_note_button"),
      ) {
        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("Note", style = MaterialTheme.typography.labelSmall)
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    if (notes.isEmpty()) {
      Surface(
        onClick = {
          launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
          onAddNote()
        },
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
      ) {
        Text(
          text = "Pin door codes, reminders, or quick ideas...",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
        )
      }
    } else {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        notes.forEach { note ->
          val tint = note.color.tintColor
          Surface(
            onClick = {
              launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
              onEditNote(note)
            },
            shape = RoundedCornerShape(12.dp),
            color = tint.copy(alpha = 0.13f),
            border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
            modifier = Modifier.width(164.dp).testTag("sticky_note_card_${note.id}"),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier =
                    Modifier
                      .width(24.dp)
                      .height(3.dp)
                      .clip(CircleShape)
                      .background(tint),
                )
                IconButton(
                  onClick = {
                    launcherHaptics.trigger(LauncherHapticEvent.TOGGLE_SWITCH)
                    onTogglePin(note.id)
                  },
                  modifier = Modifier.size(28.dp).testTag("sticky_note_pin_${note.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.PushPin,
                    contentDescription = if (note.isPinned) "Unpin note" else "Pin note",
                    tint = if (note.isPinned) tint else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(14.dp),
                  )
                }
              }
              Text(
                text = note.text,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DailyChecklistCard(
  tasks: List<DailyTaskItem>,
  launcherHaptics: LauncherHaptics,
  onAddTask: () -> Unit,
  onToggleTask: (String) -> Unit,
  onDeleteTask: (String) -> Unit,
  onClearDone: () -> Unit,
) {
  val doneCount = remember(tasks) { tasks.count { it.isDone } }
  val progress = remember(tasks, doneCount) {
    if (tasks.isEmpty()) 0f else doneCount.toFloat() / tasks.size.toFloat()
  }

  BentoGlassCard(modifier = Modifier.testTag("page1_daily_tasks_card")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        modifier = Modifier.weight(1f).padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.CheckCircle,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = "TODAY'S CHECKLIST",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (tasks.isNotEmpty()) {
          BentoPillBadge(text = "$doneCount/${tasks.size}", highlighted = doneCount == tasks.size)
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (doneCount > 0) {
          Text(
            text = "Clear done",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier =
              Modifier
                .clip(CircleShape)
                .clickable {
                  launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
                  onClearDone()
                }
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag("page1_clear_done_tasks_button"),
          )
        }
        OutlinedButton(
          onClick = {
            launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
            onAddTask()
          },
          shape = CircleShape,
          border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
          colors =
            ButtonDefaults.outlinedButtonColors(
              containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
              contentColor = MaterialTheme.colorScheme.primary,
            ),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
          modifier = Modifier.minimumInteractiveComponentSize().testTag("page1_add_task_button"),
        ) {
          Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(14.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Task", style = MaterialTheme.typography.labelSmall)
        }
      }
    }

    if (tasks.isNotEmpty()) {
      Spacer(modifier = Modifier.height(8.dp))
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
      ) {
        Box(
          modifier =
            Modifier
              .fillMaxWidth(progress.coerceIn(0f, 1f))
              .height(3.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primary),
        )
      }
      Spacer(modifier = Modifier.height(8.dp))
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        tasks.forEach { task ->
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable {
                  launcherHaptics.trigger(LauncherHapticEvent.TOGGLE_SWITCH)
                  onToggleTask(task.id)
                }
                .minimumInteractiveComponentSize()
                .padding(horizontal = 4.dp, vertical = 4.dp)
                .testTag("daily_task_row_${task.id}"),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector =
                if (task.isDone) Icons.Outlined.CheckCircle
                else Icons.Outlined.RadioButtonUnchecked,
              contentDescription = if (task.isDone) "Completed" else "Mark complete",
              tint =
                if (task.isDone) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = task.title,
              style =
                MaterialTheme.typography.bodyMedium.copy(
                  textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
                ),
              color =
                if (task.isDone) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onBackground,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            IconButton(
              onClick = {
                launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
                onDeleteTask(task.id)
              },
              modifier = Modifier.size(32.dp).testTag("daily_task_delete_${task.id}"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Delete task",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(15.dp),
              )
            }
          }
        }
      }
    } else {
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = "Keep 2–3 tiny wins visible here for today.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun QuickUtilitiesDeckCard(
  launcherHaptics: LauncherHaptics,
  onOpenQuickCalc: () -> Unit,
  onOpenClockAlarms: () -> Unit,
  onOpenWifiPanel: () -> Unit,
  onOpenDeskClock: () -> Unit,
) {
  val context = LocalContext.current
  val hasFlash =
    remember(context) {
      runCatching { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH) }
        .getOrDefault(false)
    }
  val cameraManager =
    remember(context) {
      runCatching { context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager }.getOrNull()
    }
  val flashCameraId =
    remember(cameraManager, hasFlash) {
      if (!hasFlash || cameraManager == null) null
      else {
        runCatching {
          cameraManager.cameraIdList.firstOrNull { id ->
            val chars = cameraManager.getCameraCharacteristics(id)
            chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
          }
        }.getOrNull()
      }
    }
  var torchOn by remember { mutableStateOf(false) }

  DisposableEffect(cameraManager, flashCameraId) {
    if (cameraManager == null || flashCameraId == null) {
      onDispose {}
    } else {
      val callback =
        object : CameraManager.TorchCallback() {
          override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == flashCameraId) {
              torchOn = enabled
            }
          }
        }
      runCatching { cameraManager.registerTorchCallback(callback, null) }
      onDispose { runCatching { cameraManager.unregisterTorchCallback(callback) } }
    }
  }

  BentoGlassCard(modifier = Modifier.testTag("page2_quick_tools_card")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "QUICK UTILITIES",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      BentoPillBadge(
        text = if (torchOn) "TORCH ON" else "INSTANT TOOLS",
        highlighted = torchOn,
      )
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      QuickUtilityTile(
        icon = if (torchOn) Icons.Outlined.FlashlightOn else Icons.Outlined.FlashlightOff,
        label = "Torch",
        subtitle =
          when {
            flashCameraId == null -> "Unavailable"
            torchOn -> "Active"
            else -> "Tap to toggle"
          },
        highlighted = torchOn,
        onClick = {
          launcherHaptics.trigger(LauncherHapticEvent.TOGGLE_SWITCH)
          if (cameraManager != null && flashCameraId != null) {
            runCatching {
              val next = !torchOn
              cameraManager.setTorchMode(flashCameraId, next)
              torchOn = next
            }
          }
        },
        modifier = Modifier.weight(1f).testTag("page2_tool_torch_button"),
      )

      QuickUtilityTile(
        icon = Icons.Outlined.Calculate,
        label = "Quick Calc",
        subtitle = "Math & units",
        highlighted = false,
        onClick = {
          launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
          onOpenQuickCalc()
        },
        modifier = Modifier.weight(1f).testTag("page2_tool_calc_button"),
      )
    }

    Spacer(modifier = Modifier.height(8.dp))

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      QuickUtilityTile(
        icon = Icons.Outlined.Alarm,
        label = "Timers",
        subtitle = "Alarms & clock",
        highlighted = false,
        onClick = {
          launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
          onOpenClockAlarms()
        },
        modifier = Modifier.weight(1f).testTag("page2_tool_timer_button"),
      )

      QuickUtilityTile(
        icon = Icons.Outlined.Wifi,
        label = "Wi-Fi",
        subtitle = "Network panel",
        highlighted = false,
        onClick = {
          launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
          onOpenWifiPanel()
        },
        modifier = Modifier.weight(1f).testTag("page2_tool_wifi_button"),
      )
    }

    Spacer(modifier = Modifier.height(8.dp))

    QuickUtilityTile(
      icon = Icons.Outlined.LockClock,
      label = "Desk Clock Mode",
      subtitle = "Low-glare OLED ambient display",
      highlighted = false,
      onClick = {
        launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
        onOpenDeskClock()
      },
      modifier = Modifier.fillMaxWidth().testTag("page2_tool_desk_clock_button"),
    )
  }
}

@Composable
private fun QuickUtilityTile(
  icon: ImageVector,
  label: String,
  subtitle: String,
  highlighted: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(12.dp),
    color =
      if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
      else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
    border =
      BorderStroke(
        0.9.dp,
        if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
      ),
    modifier = modifier.minimumInteractiveComponentSize(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun PageSectionHeader(
  indexLabel: String,
  badgeText: String,
  badgeActive: Boolean,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = indexLabel,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    BentoPillBadge(text = badgeText, highlighted = badgeActive)
  }
}

@Composable
private fun BentoGlassCard(
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  accentTint: Color? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val isDark = LocalLauncherIsDark.current
  val tilt = LocalTiltSpecular.current
  val shape = RoundedCornerShape(16.dp)
  val baseColor = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.70f else 0.86f)
  val baseRimColor =
    accentTint?.copy(alpha = 0.34f) ?: MaterialTheme.colorScheme.outline.copy(alpha = 0.72f)
  val borderStroke =
    if (tilt.x != 0f || tilt.y != 0f) {
      val shimmerColor = (accentTint ?: Color.White).copy(alpha = if (isDark) 0.38f else 0.55f)
      val rimBrush =
        Brush.linearGradient(
          colors = listOf(shimmerColor, baseRimColor, shimmerColor.copy(alpha = 0.16f)),
          start = Offset((0.5f - tilt.x * 0.6f) * 700f, (0.5f - tilt.y * 0.6f) * 300f),
          end = Offset((0.5f + tilt.x * 0.6f) * 700f, (0.5f + tilt.y * 0.6f) * 300f),
        )
      BorderStroke(1.dp, rimBrush)
    } else {
      BorderStroke(1.dp, baseRimColor)
    }

  val innerContent: @Composable () -> Unit = {
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(
            Brush.verticalGradient(
              listOf(
                (accentTint ?: Color.White).copy(alpha = if (accentTint != null) 0.08f else 0.03f),
                Color.Transparent,
              )
            )
          ),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(15.dp),
        content = content,
      )
    }
  }

  if (onClick != null) {
    Surface(
      onClick = onClick,
      shape = shape,
      color = baseColor,
      border = borderStroke,
      modifier = modifier.fillMaxWidth(),
      content = innerContent,
    )
  } else {
    Surface(
      shape = shape,
      color = baseColor,
      border = borderStroke,
      modifier = modifier.fillMaxWidth(),
      content = innerContent,
    )
  }
}

@Composable
private fun BentoPillBadge(
  text: String,
  highlighted: Boolean,
) {
  Surface(
    shape = CircleShape,
    color =
      if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
      else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
    border =
      BorderStroke(
        0.8.dp,
        if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
      ),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color =
        if (highlighted) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    )
  }
}

@Composable
private fun BentoMetricTile(
  label: String,
  value: String,
  unit: String,
  highlighted: Boolean,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(11.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
          text = value,
          style =
            MaterialTheme.typography.titleLarge.copy(
              fontFamily = JetBrainsMonoFamily,
              fontWeight = FontWeight.SemiBold,
            ),
          color =
            if (highlighted) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = unit,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(bottom = 3.dp),
        )
      }
    }
  }
}

@Composable
private fun FocusRingDial(
  progress: Float,
  centerText: String,
  active: Boolean,
) {
  val ringColor =
    if (active) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
  val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
  Box(
    modifier = Modifier.size(52.dp),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.matchParentSize()) {
      val stroke = 4.dp.toPx()
      val pad = stroke / 2f
      val arcSize = Size(size.width - stroke, size.height - stroke)
      drawArc(
        color = trackColor,
        startAngle = 0f,
        sweepAngle = 360f,
        useCenter = false,
        topLeft = Offset(pad, pad),
        size = arcSize,
        style = Stroke(width = stroke, cap = StrokeCap.Round),
      )
      drawArc(
        color = ringColor,
        startAngle = -90f,
        sweepAngle = (progress.coerceIn(0f, 1f) * 360f),
        useCenter = false,
        topLeft = Offset(pad, pad),
        size = arcSize,
        style = Stroke(width = stroke, cap = StrokeCap.Round),
      )
    }
    Text(
      text = centerText,
      style = GeistMonoNumericStyle.copy(fontWeight = FontWeight.SemiBold),
      color = MaterialTheme.colorScheme.onBackground,
    )
  }
}

@Composable
private fun WeatherTelemetryChip(
  icon: ImageVector,
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(11.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(13.dp),
        )
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        text = value,
        style = GeistMonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
      )
    }
  }
}
