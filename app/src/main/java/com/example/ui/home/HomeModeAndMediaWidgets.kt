package com.example.ui.home

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.media.NowPlayingController
import com.example.model.HomeMode
import com.example.util.BoxBreathingEngine
import com.example.util.BreathingPhase
import com.example.util.LauncherHapticEvent
import com.example.util.LauncherHaptics
import com.example.util.rememberLauncherHaptics
import kotlinx.coroutines.delay

@Composable
fun NowPlayingGlassStrip(
  controller: NowPlayingController,
  launcherHaptics: LauncherHaptics,
  modifier: Modifier = Modifier,
) {
  val state = controller.state
  if (!state.isActive) return

  var nowElapsedMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
  LaunchedEffect(state.isActive, state.isPlaying, state.durationMs, state.lastPositionUpdateElapsedMs) {
    nowElapsedMs = SystemClock.elapsedRealtime()
    while (state.isActive && state.isPlaying && state.durationMs > 0L) {
      delay(1000L)
      nowElapsedMs = SystemClock.elapsedRealtime()
    }
  }

  val progressFraction =
    remember(
      state.durationMs,
      state.positionMs,
      state.isPlaying,
      state.playbackSpeed,
      state.lastPositionUpdateElapsedMs,
      nowElapsedMs,
    ) {
      if (state.durationMs <= 0L) {
        null
      } else {
        val elapsedDelta =
          if (state.isPlaying && state.lastPositionUpdateElapsedMs > 0L) {
            ((nowElapsedMs - state.lastPositionUpdateElapsedMs).coerceAtLeast(0L) *
              state.playbackSpeed.coerceAtLeast(0.5f)).toLong()
          } else {
            0L
          }
        val estimatedPos = (state.positionMs + elapsedDelta).coerceIn(0L, state.durationMs)
        (estimatedPos.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
      }
    }

  val primary = MaterialTheme.colorScheme.primary
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
    border = BorderStroke(1.dp, primary.copy(alpha = 0.24f)),
    modifier = modifier.fillMaxWidth().testTag("home_now_playing_pill"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clickable(
              role = Role.Button,
              onClickLabel = "Open media player",
              onClick = {
                launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
                controller.onOpenMediaApp()
              },
            )
            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier
              .size(36.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(primary.copy(alpha = 0.14f)),
          contentAlignment = Alignment.Center,
        ) {
          if (state.albumArt != null) {
            Image(
              bitmap = state.albumArt,
              contentDescription = "Album artwork for ${state.title}",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize().testTag("now_playing_album_art"),
            )
          } else {
            Icon(
              imageVector = Icons.Rounded.MusicNote,
              contentDescription = "Now playing",
              tint = primary,
              modifier = Modifier.size(18.dp),
            )
          }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = state.title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (state.artist.isNotBlank()) {
            Text(
              text = state.artist,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        IconButton(
          onClick = {
            launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
            controller.onSkipPrevious()
          },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("now_playing_prev_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.SkipPrevious,
            contentDescription = "Previous track",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
          )
        }
        IconButton(
          onClick = {
            launcherHaptics.trigger(LauncherHapticEvent.CONFIRM_ACTION)
            controller.onPlayPause()
          },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("now_playing_play_pause_button"),
        ) {
          Icon(
            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (state.isPlaying) "Pause" else "Play",
            tint = primary,
            modifier = Modifier.size(22.dp),
          )
        }
        IconButton(
          onClick = {
            launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
            controller.onSkipNext()
          },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("now_playing_next_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.SkipNext,
            contentDescription = "Next track",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
          )
        }
      }

      if (progressFraction != null) {
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .height(2.5.dp)
              .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
              .testTag("now_playing_progress_bar"),
        ) {
          Box(
            modifier =
              Modifier
                .fillMaxWidth(progressFraction)
                .height(2.5.dp)
                .background(primary),
          )
        }
      }
    }
  }
}

fun homeModeIcon(mode: HomeMode): ImageVector =
  when (mode) {
    HomeMode.DEFAULT -> Icons.Rounded.Tune
    HomeMode.DEEP_WORK -> Icons.Rounded.WorkOutline
    HomeMode.CALM -> Icons.Rounded.SelfImprovement
    HomeMode.WEEKEND -> Icons.Rounded.Weekend
  }

@Composable
fun HomeModeSelectorPill(
  effectiveMode: HomeMode,
  isAutoScheduled: Boolean,
  isWindDownActive: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val primary = MaterialTheme.colorScheme.primary
  val activeTint =
    when {
      isWindDownActive -> primary
      effectiveMode != HomeMode.DEFAULT -> primary
      else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

  Surface(
    shape = RoundedCornerShape(999.dp),
    color =
      if (effectiveMode != HomeMode.DEFAULT || isWindDownActive) {
        primary.copy(alpha = 0.14f)
      } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
      },
    border =
      BorderStroke(
        width = 1.dp,
        color =
          if (effectiveMode != HomeMode.DEFAULT || isWindDownActive) {
            primary.copy(alpha = 0.35f)
          } else {
            MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
          },
      ),
    modifier =
      modifier
        .clip(RoundedCornerShape(999.dp))
        .clickable(role = Role.Button, onClick = onClick)
        .testTag("home_mode_chip"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        imageVector = if (isWindDownActive) Icons.Rounded.NightsStay else homeModeIcon(effectiveMode),
        contentDescription = "Switch Home mode",
        tint = activeTint,
        modifier = Modifier.size(13.dp),
      )
      Text(
        text =
          when {
            isWindDownActive && effectiveMode == HomeMode.DEFAULT -> "Wind-Down"
            isAutoScheduled -> "${effectiveMode.label} · Auto"
            else -> effectiveMode.label
          },
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = activeTint,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun HomeModeRowCard(
  effectiveMode: HomeMode,
  manualMode: HomeMode,
  autoSwitchEnabled: Boolean,
  onSelectMode: (HomeMode) -> Unit,
  onToggleAutoSwitch: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val primary = MaterialTheme.colorScheme.primary
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
    modifier = modifier.fillMaxWidth().testTag("page1_home_modes_card"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "HOME MODES",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
            color = primary,
          )
          Text(
            text =
              if (autoSwitchEnabled && manualMode == HomeMode.DEFAULT) {
                "Auto-switching · ${effectiveMode.label}"
              } else {
                effectiveMode.subtitle
              },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "Auto",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Switch(
            checked = autoSwitchEnabled,
            onCheckedChange = onToggleAutoSwitch,
            modifier = Modifier.testTag("page1_auto_mode_switch"),
          )
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        HomeMode.entries.forEach { mode ->
          val selected = effectiveMode == mode
          Surface(
            shape = RoundedCornerShape(10.dp),
            color =
              if (selected) primary.copy(alpha = 0.18f)
              else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            border =
              BorderStroke(
                width = 1.dp,
                color = if (selected) primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
              ),
            modifier =
              Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(role = Role.Button) { onSelectMode(mode) }
                .testTag("home_mode_option_${mode.name.lowercase()}"),
          ) {
            Column(
              modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Icon(
                imageVector = homeModeIcon(mode),
                contentDescription = mode.label,
                tint = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = mode.label,
                style =
                  MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                  ),
                color = if (selected) primary else MaterialTheme.colorScheme.onSurface,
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
fun HomeModePickerDialog(
  effectiveMode: HomeMode,
  manualMode: HomeMode,
  autoSwitchEnabled: Boolean,
  onSelectMode: (HomeMode) -> Unit,
  onToggleAutoSwitch: (Boolean) -> Unit,
  onCustomizeModeFavorites: ((HomeMode) -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  val primary = MaterialTheme.colorScheme.primary
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
      modifier = Modifier.fillMaxWidth().testTag("home_mode_picker_dialog"),
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Home Mode",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("home_mode_picker_close"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Close",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        HomeMode.entries.forEach { mode ->
          val selected = effectiveMode == mode
          Surface(
            shape = RoundedCornerShape(12.dp),
            color =
              if (selected) primary.copy(alpha = 0.14f)
              else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border =
              BorderStroke(
                width = 1.dp,
                color = if (selected) primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
              ),
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button) {
                  onSelectMode(mode)
                  onDismiss()
                }
                .testTag("dialog_home_mode_${mode.name.lowercase()}"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = homeModeIcon(mode),
                contentDescription = mode.label,
                tint = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = mode.label,
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                  color = if (selected) primary else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = mode.subtitle,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (selected && manualMode == HomeMode.DEFAULT && autoSwitchEnabled) {
                Text(
                  text = "AUTO",
                  style = MaterialTheme.typography.labelSmall,
                  color = primary,
                )
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Auto-switch by schedule",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Work 9–5 · Calm evenings · Weekend Sat–Sun",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = autoSwitchEnabled,
            onCheckedChange = onToggleAutoSwitch,
            modifier = Modifier.testTag("dialog_auto_home_mode_switch"),
          )
        }

        if (onCustomizeModeFavorites != null && effectiveMode != HomeMode.DEFAULT) {
          TextButton(
            onClick = {
              onDismiss()
              onCustomizeModeFavorites(effectiveMode)
            },
            modifier = Modifier.align(Alignment.End).testTag("customize_mode_favorites_button"),
          ) {
            Text("Edit ${effectiveMode.label} favorites")
          }
        }
      }
    }
  }
}

@Composable
fun BoxBreathingModalDialog(
  hapticsEnabled: Boolean,
  onDismiss: () -> Unit,
) {
  val launcherHaptics = rememberLauncherHaptics(hapticsEnabled)
  var elapsedMillis by remember { mutableLongStateOf(0L) }
  var lastPhase by remember { mutableStateOf<BreathingPhase?>(null) }

  LaunchedEffect(Unit) {
    val startMs = System.currentTimeMillis()
    while (true) {
      elapsedMillis = System.currentTimeMillis() - startMs
      delay(40L)
    }
  }

  val state = remember(elapsedMillis) { BoxBreathingEngine.computePhase(elapsedMillis) }
  LaunchedEffect(state.phase) {
    if (lastPhase != null && lastPhase != state.phase) {
      launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
    }
    lastPhase = state.phase
  }

  val primary = MaterialTheme.colorScheme.primary
  val outline = MaterialTheme.colorScheme.outline

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, primary.copy(alpha = 0.35f)),
      modifier = Modifier.fillMaxWidth().testTag("box_breathing_dialog"),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Air,
              contentDescription = null,
              tint = primary,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = "4·4·4·4 BOX BREATHING",
              style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
              color = primary,
            )
          }
          Text(
            text = "Cycle ${state.cycleNumber}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Box(
          modifier = Modifier.size(184.dp),
          contentAlignment = Alignment.Center,
        ) {
          Canvas(modifier = Modifier.size(184.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension * 0.44f
            val currentR = maxR * state.circleScale

            // Outer box track
            val boxInset = 10.dp.toPx()
            drawRoundRect(
              color = outline.copy(alpha = 0.35f),
              topLeft = Offset(boxInset, boxInset),
              size = Size(size.width - boxInset * 2f, size.height - boxInset * 2f),
              cornerRadius = CornerRadius(24.dp.toPx()),
              style = Stroke(width = 1.5.dp.toPx()),
            )

            // Soft radial glow
            drawCircle(
              brush =
                Brush.radialGradient(
                  colors = listOf(primary.copy(alpha = 0.24f), Color.Transparent),
                  center = center,
                  radius = currentR * 1.25f,
                ),
              radius = currentR * 1.25f,
              center = center,
            )

            // Phase progress arc
            val startAngle =
              when (state.phase) {
                BreathingPhase.INHALE -> -90f
                BreathingPhase.HOLD_IN -> 0f
                BreathingPhase.EXHALE -> 90f
                BreathingPhase.HOLD_OUT -> 180f
              }
            drawArc(
              color = primary,
              startAngle = startAngle,
              sweepAngle = 90f * state.phaseProgress,
              useCenter = false,
              topLeft = Offset(center.x - currentR, center.y - currentR),
              size = Size(currentR * 2f, currentR * 2f),
              style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
            )

            // Inner breathing ring
            drawCircle(
              color = primary.copy(alpha = 0.45f),
              radius = currentR,
              center = center,
              style = Stroke(width = 1.5.dp.toPx()),
            )
          }

          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = state.phase.label,
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.testTag("box_breathing_phase_label"),
            )
            Text(
              text = "${state.secondsRemainingInPhase}s",
              style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
              color = primary,
            )
          }
        }

        Text(
          text = state.phase.cue,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(2.dp))
        Button(
          onClick = {
            launcherHaptics.trigger(LauncherHapticEvent.CONFIRM_ACTION)
            onDismiss()
          },
          shape = RoundedCornerShape(10.dp),
          colors = ButtonDefaults.buttonColors(containerColor = primary),
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("box_breathing_done_button"),
        ) {
          Text(
            text = "Finish session",
            color = MaterialTheme.colorScheme.onPrimary,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }
  }
}
