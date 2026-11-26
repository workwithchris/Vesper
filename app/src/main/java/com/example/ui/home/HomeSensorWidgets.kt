package com.example.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CompassCalibration
import androidx.compose.material.icons.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import com.example.model.BarometerTrend
import com.example.model.CalendarEventPreview
import com.example.model.WeatherInfo
import com.example.sensors.CompassBarometerSnapshot
import com.example.ui.theme.GeistMonoNumericStyle
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLauncherIsDark
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.util.LauncherHapticEvent
import com.example.util.LauncherHaptics
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun DailyStepRingCard(
  stepsToday: Int,
  stepGoal: Int,
  hasPermission: Boolean,
  hasHardwareSensor: Boolean,
  launcherHaptics: LauncherHaptics,
  onRequestPermission: () -> Unit,
  tiltX: Float = 0f,
  tiltY: Float = 0f,
  modifier: Modifier = Modifier,
) {
  val safeGoal = stepGoal.coerceIn(1_000, 30_000)
  val rawProgress = (stepsToday.toFloat() / safeGoal.toFloat()).coerceIn(0f, 1f)
  val animatedProgress by
    animateFloatAsState(
      targetValue = if (hasPermission && hasHardwareSensor) rawProgress else 0f,
      animationSpec = tween(durationMillis = 420),
      label = "daily_steps_progress",
    )
  val percentLabel = "${(rawProgress * 100f).roundToInt()}%"
  val formattedSteps = remember(stepsToday) { NumberFormat.getIntegerInstance(Locale.US).format(stepsToday) }
  val formattedGoal = remember(safeGoal) { NumberFormat.getIntegerInstance(Locale.US).format(safeGoal) }
  val isDark = LocalLauncherIsDark.current
  val primary = MaterialTheme.colorScheme.primary
  val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
  val rimHighlight =
    Brush.linearGradient(
      colors =
        listOf(
          primary.copy(alpha = 0.42f),
          MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
          primary.copy(alpha = 0.20f),
        ),
      start = Offset((0.5f - tiltX * 0.5f) * 600f, (0.5f - tiltY * 0.5f) * 200f),
      end = Offset((0.5f + tiltX * 0.5f) * 600f, (0.5f + tiltY * 0.5f) * 200f),
    )

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.70f else 0.86f),
    border = BorderStroke(1.dp, rimHighlight),
    modifier = modifier.fillMaxWidth().testTag("page1_steps_card"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(15.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(modifier = Modifier.size(52.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
          val stroke = 4.5.dp.toPx()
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
          if (animatedProgress > 0f) {
            drawArc(
              color = primary,
              startAngle = -90f,
              sweepAngle = (animatedProgress.coerceAtLeast(0.04f) * 360f).coerceAtMost(360f),
              useCenter = false,
              topLeft = Offset(pad, pad),
              size = arcSize,
              style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
          }
        }
        Icon(
          imageVector = Icons.Outlined.DirectionsWalk,
          contentDescription = "Daily steps ring",
          tint = primary,
          modifier = Modifier.size(20.dp),
        )
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "DAILY MOVEMENT",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Surface(
            shape = CircleShape,
            color =
              if (hasPermission && hasHardwareSensor) primary.copy(alpha = 0.14f)
              else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
          ) {
            Text(
              text =
                when {
                  !hasHardwareSensor -> "NO STEP SENSOR"
                  !hasPermission -> "PERMISSION"
                  else -> percentLabel
                },
              style = MaterialTheme.typography.labelSmall,
              color =
                if (hasPermission && hasHardwareSensor) primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
          }
        }

        when {
          !hasHardwareSensor -> {
            Text(
              text = "Step counter sensor unavailable on this device",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          !hasPermission -> {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Allow Activity permission",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(modifier = Modifier.width(8.dp))
              OutlinedButton(
                onClick = {
                  launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
                  onRequestPermission()
                },
                shape = CircleShape,
                border = BorderStroke(0.9.dp, primary.copy(alpha = 0.55f)),
                colors =
                  ButtonDefaults.outlinedButtonColors(
                    containerColor = primary.copy(alpha = 0.12f),
                    contentColor = primary,
                  ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier =
                  Modifier.minimumInteractiveComponentSize().testTag("page1_steps_permission_button"),
              ) {
                Text("Enable", style = MaterialTheme.typography.labelSmall)
              }
            }
          }
          else -> {
            Row(
              verticalAlignment = Alignment.Bottom,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = formattedSteps,
                style =
                  MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.SemiBold,
                  ),
                color = MaterialTheme.colorScheme.onBackground,
              )
              Text(
                text = "/ $formattedGoal steps",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 3.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun CompassBarometerStrip(
  snapshot: CompassBarometerSnapshot,
  barometerTrend: BarometerTrend,
  tiltX: Float = 0f,
  tiltY: Float = 0f,
  modifier: Modifier = Modifier,
) {
  val isDark = LocalLauncherIsDark.current
  val primary = MaterialTheme.colorScheme.primary
  val rimHighlight =
    Brush.linearGradient(
      colors =
        listOf(
          primary.copy(alpha = 0.36f),
          MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
          primary.copy(alpha = 0.18f),
        ),
      start = Offset((0.5f - tiltX * 0.5f) * 600f, (0.5f - tiltY * 0.5f) * 200f),
      end = Offset((0.5f + tiltX * 0.5f) * 600f, (0.5f + tiltY * 0.5f) * 200f),
    )

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.70f else 0.86f),
    border = BorderStroke(1.dp, rimHighlight),
    modifier = modifier.fillMaxWidth().testTag("page2_sensors_strip"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(15.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "FIELD SENSORS",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "OFFLINE TELEMETRY",
          style = GeistMonoNumericStyle,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        // Compass cell
        Surface(
          shape = RoundedCornerShape(11.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
          border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
          modifier = Modifier.weight(1f).testTag("page2_compass_tile"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            val deg = snapshot.azimuthDegrees
            if (snapshot.hasCompassHardware && deg != null) {
              Canvas(modifier = Modifier.size(18.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                  color = primary.copy(alpha = 0.35f),
                  radius = size.minDimension * 0.45f,
                  style = Stroke(width = 1.2.dp.toPx()),
                )
                rotate(degrees = -deg, pivot = center) {
                  val needle =
                    Path().apply {
                      moveTo(center.x, center.y - size.minDimension * 0.36f)
                      lineTo(center.x - 2.6.dp.toPx(), center.y)
                      lineTo(center.x + 2.6.dp.toPx(), center.y)
                      close()
                    }
                  drawPath(path = needle, color = primary)
                }
              }
            } else {
              Icon(
                imageVector =
                  if (snapshot.hasCompassHardware) Icons.Outlined.CompassCalibration
                  else Icons.Outlined.Explore,
                contentDescription = "Compass",
                tint = primary,
                modifier = Modifier.size(16.dp),
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Compass",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              val compassCopy =
                when {
                  !snapshot.hasCompassHardware -> "No sensor"
                  deg == null -> "Calibrating"
                  else -> "${snapshot.cardinalLabel} · ${deg.roundToInt().toString().padStart(3, '0')}°"
                }
              Text(
                text = compassCopy,
                style = GeistMonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        // Barometer cell
        Surface(
          shape = RoundedCornerShape(11.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
          border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
          modifier = Modifier.weight(1f).testTag("page2_barometer_tile"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Speed,
              contentDescription = "Barometer",
              tint = Color(0xFF4FB3FF),
              modifier = Modifier.size(16.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Barometer",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              val hpa = snapshot.pressureHpa
              val pressureCopy =
                when {
                  !snapshot.hasBarometerHardware -> "No barometer"
                  hpa == null -> "Sampling"
                  else -> "${hpa.roundToInt()} hPa · ${barometerTrend.label}"
                }
              Text(
                text = pressureCopy,
                style = GeistMonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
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
internal fun DeskStandClockOverlay(
  formattedTime: String,
  amPmLabel: String,
  formattedDate: String,
  weather: WeatherInfo,
  batteryPercent: Int?,
  isCharging: Boolean,
  isFocusModeActive: Boolean,
  focusTimerEndMillis: Long,
  currentTimeMillis: Long,
  nextEvent: CalendarEventPreview?,
  launcherHaptics: LauncherHaptics,
  onDismiss: () -> Unit,
  temperatureUnit: com.example.model.TemperatureUnit = com.example.model.TemperatureUnit.CELSIUS,
) {
  BackHandler {
    launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
    onDismiss()
  }

  // Subtle minute-based pixel shift (-4..+4 dp) for OLED burn-in safety on desk stands
  val minuteTick = ((currentTimeMillis / 60_000L) % 9L).toInt() - 4
  val driftX = (minuteTick % 3) * 3
  val driftY = (minuteTick / 3) * 3

  val remainingFocusMin =
    if (focusTimerEndMillis > currentTimeMillis) {
      (((focusTimerEndMillis - currentTimeMillis) / 60_000L) + 1L).coerceAtLeast(1L)
    } else null

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(Color(0xFF06070B))
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(horizontal = 24.dp, vertical = 20.dp)
        .testTag("desk_clock_overlay"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.18f)),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Bolt,
            contentDescription = null,
            tint = if (isCharging) MaterialTheme.colorScheme.primary else Color(0xFFB5BAC9),
            modifier = Modifier.size(14.dp),
          )
          Text(
            text =
              when {
                isCharging && batteryPercent != null -> "CHARGING · $batteryPercent%"
                isCharging -> "CHARGING STAND"
                batteryPercent != null -> "DESK CLOCK · $batteryPercent%"
                else -> "DESK CLOCK"
              },
            style = GeistMonoNumericStyle.copy(fontSize = 11.sp),
            color = Color(0xFFE6E9F2),
          )
        }
      }

      Surface(
        onClick = {
          launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
          onDismiss()
        },
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.18f)),
        modifier = Modifier.minimumInteractiveComponentSize().testTag("desk_clock_dismiss_button"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Close,
            contentDescription = "Exit Desk Clock",
            tint = Color(0xFFE6E9F2),
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = "Exit",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFE6E9F2),
          )
        }
      }
    }

    Column(
      modifier =
        Modifier
          .align(Alignment.Center)
          .offset(x = driftX.dp, y = driftY.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = formattedTime,
          style =
            MaterialTheme.typography.displayLarge.copy(
              fontFamily = JetBrainsMonoFamily,
              fontSize = 76.sp,
              fontWeight = FontWeight.Light,
              letterSpacing = (-2).sp,
            ),
          color = Color(0xFFF3F5FA),
        )
        if (amPmLabel.isNotBlank()) {
          Text(
            text = amPmLabel,
            style =
              MaterialTheme.typography.titleMedium.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Normal,
              ),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 14.dp),
          )
        }
      }

      Text(
        text = formattedDate,
        style = MaterialTheme.typography.titleMedium.copy(fontFamily = PlusJakartaSansFamily),
        color = Color(0xFFB5BAC9),
      )

      Spacer(modifier = Modifier.height(8.dp))

      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = CircleShape,
          color = Color.White.copy(alpha = 0.06f),
          border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = if (weather.isDay) Icons.Outlined.WbSunny else Icons.Outlined.NightsStay,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = "${temperatureUnit.formatShort(weather.temperatureCelsius)} · ${weather.conditionLabel}",
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFFE6E9F2),
            )
          }
        }

        if (isFocusModeActive || remainingFocusMin != null) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.SelfImprovement,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text =
                  if (remainingFocusMin != null) "Focus · ${remainingFocusMin}m left"
                  else "Focus active",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }

      if (nextEvent != null) {
        Spacer(modifier = Modifier.height(4.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.CalendarToday,
            contentDescription = null,
            tint = Color(0xFF9EA5B8),
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = "${nextEvent.title} · ${formatRelativeEventTime(nextEvent, currentTimeMillis)}",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF9EA5B8),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}
