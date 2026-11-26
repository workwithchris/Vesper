package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.AppRepository
import com.example.model.AdaptiveIconShape
import com.example.model.AppIconShapeProfile
import com.example.model.AppInfo
import com.example.ui.theme.LocalAdaptiveIconShape
import com.example.ui.theme.LocalLauncherIsDark
import com.example.ui.theme.LocalRespectIndividualShapes
import com.example.util.LauncherHapticEvent
import com.example.util.rememberLauncherHaptics
import kotlinx.coroutines.launch

val SquircleShape: Shape =
  GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    moveTo(w * 0.5f, 0f)
    cubicTo(w * 0.915f, 0f, w, h * 0.085f, w, h * 0.5f)
    cubicTo(w, h * 0.915f, w * 0.915f, h, w * 0.5f, h)
    cubicTo(w * 0.085f, h, 0f, h * 0.915f, 0f, h * 0.5f)
    cubicTo(0f, h * 0.085f, w * 0.085f, 0f, w * 0.5f, 0f)
    close()
  }

@Composable
fun rememberSystemAdaptiveIconShape(): Shape {
  val rawMaskPath = remember { AppRepository.readSystemAdaptiveIconMaskPath() }
  return remember(rawMaskPath) {
    if (rawMaskPath == null || rawMaskPath.isEmpty) {
      SquircleShape
    } else {
      GenericShape { size, _ ->
        val srcBounds = android.graphics.RectF()
        rawMaskPath.computeBounds(srcBounds, true)
        if (srcBounds.width() > 1f && srcBounds.height() > 1f && size.width > 1f && size.height > 1f) {
          val matrix = android.graphics.Matrix()
          matrix.setRectToRect(
            srcBounds,
            android.graphics.RectF(0f, 0f, size.width, size.height),
            android.graphics.Matrix.ScaleToFit.FILL,
          )
          val scaled = android.graphics.Path()
          rawMaskPath.transform(matrix, scaled)
          addPath(scaled.asComposePath())
          close()
        } else {
          val w = size.width
          val h = size.height
          moveTo(w * 0.5f, 0f)
          cubicTo(w * 0.915f, 0f, w, h * 0.085f, w, h * 0.5f)
          cubicTo(w, h * 0.915f, w * 0.915f, h, w * 0.5f, h)
          cubicTo(w * 0.085f, h, 0f, h * 0.915f, 0f, h * 0.5f)
          cubicTo(0f, h * 0.085f, w * 0.085f, 0f, w * 0.5f, 0f)
          close()
        }
      }
    }
  }
}

fun AdaptiveIconShape.toComposeShape(systemMask: Shape): Shape =
  when (this) {
    AdaptiveIconShape.SYSTEM -> systemMask
    AdaptiveIconShape.ROUNDED_SQUARE -> RoundedCornerShape(24)
    AdaptiveIconShape.SQUIRCLE -> SquircleShape
    AdaptiveIconShape.CIRCLE -> CircleShape
    AdaptiveIconShape.TEARDROP ->
      RoundedCornerShape(
        topStartPercent = 50,
        topEndPercent = 50,
        bottomStartPercent = 50,
        bottomEndPercent = 14,
      )
  }

fun AdaptiveIconShape.toComposeShape(): Shape = toComposeShape(SquircleShape)

@Composable
fun FramedAppIcon(
  app: AppInfo,
  modifier: Modifier = Modifier,
  frameSize: Dp = 38.dp,
  adaptiveShape: AdaptiveIconShape = LocalAdaptiveIconShape.current,
  respectIndividualShapes: Boolean = LocalRespectIndividualShapes.current,
) {
  val systemMask = rememberSystemAdaptiveIconShape()
  val resolvedShape: Shape? =
    remember(app.shapeProfile, respectIndividualShapes, adaptiveShape, systemMask) {
      if (!respectIndividualShapes) {
        adaptiveShape.toComposeShape(systemMask)
      } else {
        when (app.shapeProfile) {
          AppIconShapeProfile.SYSTEM_ADAPTIVE -> adaptiveShape.toComposeShape(systemMask)
          AppIconShapeProfile.CIRCULAR -> CircleShape
          AppIconShapeProfile.ROUNDED_RECT -> RoundedCornerShape(24)
          AppIconShapeProfile.CUSTOM_SILHOUETTE -> null
        }
      }
    }
  val isDark = LocalLauncherIsDark.current
  val iconTint = MaterialTheme.colorScheme.onBackground.copy(alpha = if (isDark) 0.94f else 0.90f)

  val clipModifier =
    if (resolvedShape != null) {
      Modifier.clip(resolvedShape)
    } else {
      Modifier
    }

  Box(
    modifier =
      modifier
        .size(frameSize)
        .then(clipModifier)
        .padding(2.dp),
    contentAlignment = Alignment.Center,
  ) {
    if (app.icon != null) {
      Image(
        bitmap = app.icon,
        contentDescription = app.label,
        contentScale = ContentScale.Fit,
        colorFilter = ColorFilter.tint(iconTint),
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Icon(
        imageVector = Icons.Outlined.Android,
        contentDescription = app.label,
        tint = iconTint,
        modifier = Modifier.size(frameSize * 0.62f),
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppListRow(
  app: AppInfo,
  showLabel: Boolean,
  hapticEnabled: Boolean,
  onTap: () -> Unit,
  modifier: Modifier = Modifier,
  iconSize: Dp = 38.dp,
  verticalPadding: Dp = 6.dp,
  horizontalGap: Dp = 12.dp,
  showDivider: Boolean = false,
  showDailyLaunchCount: Boolean = false,
  badgeCount: Int = 0,
  reorderMode: Boolean = false,
  canMoveUp: Boolean = false,
  canMoveDown: Boolean = false,
  onMoveUp: (() -> Unit)? = null,
  onMoveDown: (() -> Unit)? = null,
  adaptiveShape: AdaptiveIconShape = LocalAdaptiveIconShape.current,
  swipeRightLabel: String? = null,
  onSwipeRightAction: (() -> Unit)? = null,
  onSwipeLongRightTimedFocus: (() -> Unit)? = null,
  menuContent: @Composable (dismiss: () -> Unit) -> Unit,
) {
  var menuExpanded by remember { mutableStateOf(false) }
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val coroutineScope = rememberCoroutineScope()
  val launcherHaptics = rememberLauncherHaptics(hapticEnabled)
  val density = LocalDensity.current

  val pressScale = remember { Animatable(1f) }
  val tapBounceScale = remember { Animatable(1f) }
  val swipeOffsetPx = remember { Animatable(0f) }
  val swipeEnabled = !reorderMode && (onSwipeRightAction != null || onSwipeLongRightTimedFocus != null)
  val shortThresholdPx = with(density) { 64.dp.toPx() }
  val longThresholdPx = with(density) { 132.dp.toPx() }
  val maxSlidePx = with(density) { 164.dp.toPx() }
  var crossedShort by remember { mutableStateOf(false) }
  var crossedLong by remember { mutableStateOf(false) }

  LaunchedEffect(isPressed) {
    if (isPressed) {
      pressScale.animateTo(
        targetValue = 0.92f,
        animationSpec =
          spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh,
          ),
      )
    } else {
      pressScale.animateTo(
        targetValue = 1f,
        animationSpec =
          spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
          ),
      )
    }
  }

  val swipeGestureModifier =
    if (swipeEnabled) {
      Modifier.pointerInput(app.componentKey, swipeRightLabel, onSwipeRightAction, onSwipeLongRightTimedFocus) {
        detectHorizontalDragGestures(
          onHorizontalDrag = { change, dragAmount ->
            val next = (swipeOffsetPx.value + dragAmount).coerceIn(0f, maxSlidePx)
            // Only consume rightward gestures or active rebound so left-swipe still paginates Home
            if (dragAmount > 0f || swipeOffsetPx.value > 0f) {
              change.consume()
              coroutineScope.launch { swipeOffsetPx.snapTo(next) }
              val nowLong = onSwipeLongRightTimedFocus != null && next >= longThresholdPx
              val nowShort = next >= shortThresholdPx
              if (nowLong && !crossedLong) {
                crossedLong = true
                launcherHaptics.trigger(LauncherHapticEvent.CONFIRM_ACTION)
              } else if (nowShort && !crossedShort) {
                crossedShort = true
                launcherHaptics.trigger(LauncherHapticEvent.SCRUBBER_TICK)
              } else if (!nowShort) {
                crossedShort = false
                crossedLong = false
              }
            }
          },
          onDragEnd = {
            val finalOffset = swipeOffsetPx.value
            crossedShort = false
            crossedLong = false
            coroutineScope.launch {
              swipeOffsetPx.animateTo(
                targetValue = 0f,
                animationSpec =
                  spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                  ),
              )
            }
            when {
              finalOffset >= longThresholdPx && onSwipeLongRightTimedFocus != null -> {
                launcherHaptics.trigger(LauncherHapticEvent.APP_LAUNCH)
                onSwipeLongRightTimedFocus()
              }
              finalOffset >= shortThresholdPx -> {
                launcherHaptics.trigger(LauncherHapticEvent.APP_LAUNCH)
                (onSwipeRightAction ?: onSwipeLongRightTimedFocus)?.invoke()
              }
            }
          },
          onDragCancel = {
            crossedShort = false
            crossedLong = false
            coroutineScope.launch { swipeOffsetPx.animateTo(0f) }
          },
        )
      }
    } else {
      Modifier
    }

  Box(modifier = modifier.fillMaxWidth()) {
    if (swipeEnabled && swipeOffsetPx.value > 6f) {
      val isLongZone =
        (onSwipeRightAction == null && onSwipeLongRightTimedFocus != null) ||
          (onSwipeLongRightTimedFocus != null && swipeOffsetPx.value >= longThresholdPx)
      val revealLabel =
        if (isLongZone) "5m Focus" else (swipeRightLabel ?: "Quick launch")
      val revealReady = swipeOffsetPx.value >= shortThresholdPx
      Surface(
        shape = RoundedCornerShape(10.dp),
        color =
          if (revealReady) MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
          else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border =
          BorderStroke(
            width = 1.dp,
            color =
              if (revealReady) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
              else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
          ),
        modifier =
          Modifier
            .align(Alignment.CenterStart)
            .padding(vertical = 2.dp)
            .testTag("swipe_reveal_${app.packageName}"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Icon(
            imageVector = if (isLongZone) Icons.Outlined.Timer else Icons.Outlined.Bolt,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = revealLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    val accessibilityActions =
      remember(swipeRightLabel, onSwipeRightAction, onSwipeLongRightTimedFocus) {
        buildList {
          if (onSwipeRightAction != null) {
            add(
              CustomAccessibilityAction(label = swipeRightLabel ?: "Quick launch shortcut") {
                onSwipeRightAction()
                true
              }
            )
          }
          if (onSwipeLongRightTimedFocus != null) {
            add(
              CustomAccessibilityAction(label = "Launch with 5 minute focus timer") {
                onSwipeLongRightTimedFocus()
                true
              }
            )
          }
        }
      }

    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .then(swipeGestureModifier)
            .graphicsLayer { translationX = swipeOffsetPx.value }
            .clip(RoundedCornerShape(10.dp))
            .semantics {
              if (accessibilityActions.isNotEmpty()) {
                customActions = accessibilityActions
              }
            }
            .combinedClickable(
              interactionSource = interactionSource,
              indication = LocalIndication.current,
              enabled = !reorderMode,
              onClick = {
                launcherHaptics.trigger(LauncherHapticEvent.APP_LAUNCH)
                coroutineScope.launch {
                  tapBounceScale.snapTo(0.91f)
                  tapBounceScale.animateTo(
                    targetValue = 1.0f,
                    animationSpec =
                      spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                      ),
                  )
                }
                onTap()
              },
              onLongClick = {
                launcherHaptics.trigger(LauncherHapticEvent.LONG_PRESS)
                menuExpanded = true
              },
            )
            .padding(vertical = verticalPadding, horizontal = 4.dp)
            .testTag("app_row_${app.packageName}"),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(contentAlignment = Alignment.TopEnd) {
          FramedAppIcon(
            app = app,
            frameSize = iconSize,
            adaptiveShape = adaptiveShape,
            modifier =
              Modifier.graphicsLayer {
                val combinedScale = pressScale.value * tapBounceScale.value
                scaleX = combinedScale
                scaleY = combinedScale
              },
          )
          if (badgeCount > 0) {
            UnreadBadgePill(
              count = badgeCount,
              modifier = Modifier.testTag("unread_badge_${app.packageName}"),
            )
          }
        }

        if (showLabel) {
          Spacer(modifier = Modifier.width(horizontalGap))
          Text(
            text = app.label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )

          if (reorderMode) {
            IconButton(
              onClick = {
                launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
                onMoveUp?.invoke()
              },
              enabled = canMoveUp,
              modifier =
                Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("reorder_up_${app.packageName}"),
            ) {
              Icon(
                imageVector = Icons.Outlined.KeyboardArrowUp,
                contentDescription = "Move ${app.label} up",
                tint =
                  if (canMoveUp) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
              )
            }
            IconButton(
              onClick = {
                launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
                onMoveDown?.invoke()
              },
              enabled = canMoveDown,
              modifier =
                Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("reorder_down_${app.packageName}"),
            ) {
              Icon(
                imageVector = Icons.Outlined.KeyboardArrowDown,
                contentDescription = "Move ${app.label} down",
                tint =
                  if (canMoveDown) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
              )
            }
          } else {
            if (app.isWorkProfile) {
              Spacer(modifier = Modifier.width(8.dp))
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline),
              ) {
                Text(
                  text = "WORK",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp).testTag("work_badge_${app.packageName}"),
                )
              }
            }

            if (showDailyLaunchCount && app.dailyLaunchCount > 0) {
              Spacer(modifier = Modifier.width(8.dp))
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline),
              ) {
                Text(
                  text = "${app.dailyLaunchCount}×",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp).testTag("launch_count_${app.packageName}"),
                )
              }
            }
          }
        }
      }

      if (showDivider) {
        HorizontalDivider(
          color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
          thickness = 0.8.dp,
        )
      }
    }

    DropdownMenu(
      expanded = menuExpanded,
      onDismissRequest = { menuExpanded = false },
      modifier =
        Modifier
          .background(MaterialTheme.colorScheme.surface)
          .border(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline,
            shape = RoundedCornerShape(10.dp),
          ),
    ) {
      menuContent { menuExpanded = false }
    }
  }
}

@Composable
fun UnreadBadgePill(
  count: Int,
  modifier: Modifier = Modifier,
) {
  val label = if (count > 9) "9+" else count.toString()
  Surface(
    shape = CircleShape,
    color = MaterialTheme.colorScheme.primary,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.background),
    modifier = modifier,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onPrimary,
      modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp),
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppGridTile(
  app: AppInfo,
  showLabel: Boolean,
  hapticEnabled: Boolean,
  onTap: () -> Unit,
  modifier: Modifier = Modifier,
  iconSize: Dp = 44.dp,
  showDailyLaunchCount: Boolean = false,
  badgeCount: Int = 0,
  adaptiveShape: AdaptiveIconShape = LocalAdaptiveIconShape.current,
  menuContent: @Composable (dismiss: () -> Unit) -> Unit,
) {
  var menuExpanded by remember { mutableStateOf(false) }
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val coroutineScope = rememberCoroutineScope()
  val launcherHaptics = rememberLauncherHaptics(hapticEnabled)

  val pressScale = remember { Animatable(1f) }
  val tapBounceScale = remember { Animatable(1f) }

  LaunchedEffect(isPressed) {
    if (isPressed) {
      pressScale.animateTo(
        targetValue = 0.92f,
        animationSpec =
          spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh,
          ),
      )
    } else {
      pressScale.animateTo(
        targetValue = 1f,
        animationSpec =
          spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
          ),
      )
    }
  }

  Box(modifier = modifier) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .combinedClickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            onClick = {
              launcherHaptics.trigger(LauncherHapticEvent.APP_LAUNCH)
              coroutineScope.launch {
                tapBounceScale.snapTo(0.91f)
                tapBounceScale.animateTo(
                  targetValue = 1.0f,
                  animationSpec =
                    spring(
                      dampingRatio = Spring.DampingRatioMediumBouncy,
                      stiffness = Spring.StiffnessMediumLow,
                    ),
                )
              }
              onTap()
            },
            onLongClick = {
              launcherHaptics.trigger(LauncherHapticEvent.LONG_PRESS)
              menuExpanded = true
            },
          )
          .minimumInteractiveComponentSize()
          .padding(horizontal = 4.dp, vertical = 8.dp)
          .testTag("app_tile_${app.packageName}"),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Box(contentAlignment = Alignment.TopEnd) {
        FramedAppIcon(
          app = app,
          frameSize = iconSize,
          adaptiveShape = adaptiveShape,
          modifier =
            Modifier.graphicsLayer {
              val combinedScale = pressScale.value * tapBounceScale.value
              scaleX = combinedScale
              scaleY = combinedScale
            },
        )
        if (badgeCount > 0) {
          UnreadBadgePill(
            count = badgeCount,
            modifier = Modifier.testTag("unread_badge_${app.packageName}"),
          )
        } else if (showDailyLaunchCount && app.dailyLaunchCount > 0) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline),
          ) {
            Text(
              text = "${app.dailyLaunchCount}×",
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
              color = MaterialTheme.colorScheme.primary,
              modifier =
                Modifier
                  .padding(horizontal = 4.dp, vertical = 1.dp)
                  .testTag("launch_count_${app.packageName}"),
            )
          }
        } else if (app.isWorkProfile) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline),
          ) {
            Text(
              text = "W",
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
              color = MaterialTheme.colorScheme.primary,
              modifier =
                Modifier
                  .padding(horizontal = 4.dp, vertical = 1.dp)
                  .testTag("work_badge_${app.packageName}"),
            )
          }
        }
      }

      if (showLabel) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = app.label,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    DropdownMenu(
      expanded = menuExpanded,
      onDismissRequest = { menuExpanded = false },
      modifier =
        Modifier
          .background(MaterialTheme.colorScheme.surface)
          .border(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline,
            shape = RoundedCornerShape(10.dp),
          ),
    ) {
      menuContent { menuExpanded = false }
    }
  }
}

@Composable
fun AlphabetScrubberRail(
  activeLetter: Char?,
  hapticEnabled: Boolean,
  onLetterSelected: (Char) -> Unit,
  onScrubEnd: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val letters = remember { ('A'..'Z').toList() }
  var railHeightPx by remember { mutableIntStateOf(1) }
  var lastReported by remember { mutableStateOf<Char?>(null) }
  val launcherHaptics = rememberLauncherHaptics(hapticEnabled)
  val accentColor = MaterialTheme.colorScheme.primary

  fun resolveLetter(offsetY: Float): Char {
    val fraction = (offsetY / railHeightPx.coerceAtLeast(1)).coerceIn(0f, 0.9999f)
    val index = (fraction * letters.size).toInt().coerceIn(0, letters.lastIndex)
    return letters[index]
  }

  BoxWithConstraints(
    modifier = modifier.fillMaxHeight().width(24.dp),
  ) {
    val step =
      when {
        maxHeight < 260.dp -> 3
        maxHeight < 400.dp -> 2
        else -> 1
      }
    val visibleLetters = remember(step) { letters.filterIndexed { index, _ -> index % step == 0 } }

    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .onSizeChanged { railHeightPx = it.height }
          .pointerInput(launcherHaptics) {
            detectTapGestures { offset ->
              val letter = resolveLetter(offset.y)
              launcherHaptics.trigger(LauncherHapticEvent.SCRUBBER_TICK)
              onLetterSelected(letter)
            }
          }
          .pointerInput(launcherHaptics) {
            detectVerticalDragGestures(
              onDragStart = { offset ->
                val letter = resolveLetter(offset.y)
                lastReported = letter
                launcherHaptics.trigger(LauncherHapticEvent.SCRUBBER_TICK)
                onLetterSelected(letter)
              },
              onVerticalDrag = { change, _ ->
                change.consume()
                val letter = resolveLetter(change.position.y)
                if (letter != lastReported) {
                  lastReported = letter
                  launcherHaptics.trigger(LauncherHapticEvent.SCRUBBER_TICK)
                  onLetterSelected(letter)
                }
              },
              onDragEnd = {
                lastReported = null
                onScrubEnd()
              },
              onDragCancel = {
                lastReported = null
                onScrubEnd()
              },
            )
          }
          .padding(vertical = 8.dp)
          .testTag("alphabet_scrubber"),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Box(
        modifier =
          Modifier
            .width(3.dp)
            .height(14.dp)
            .clip(CircleShape)
            .background(accentColor)
      )

      visibleLetters.forEach { letter ->
        val isActive = activeLetter == letter
        Text(
          text = letter.toString(),
          style = MaterialTheme.typography.labelSmall,
          fontSize = 10.sp,
          lineHeight = 11.sp,
          fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
          color =
            if (isActive) accentColor
            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
        )
      }
    }
  }
}

@Composable
fun FavoriteAppsPickerDialog(
  allApps: List<AppInfo>,
  currentFavorites: List<AppInfo>,
  onSave: (List<AppInfo>) -> Unit,
  onDismiss: () -> Unit,
  title: String = "Favorite apps",
  subtitle: String = "Reorder selected favorites or add more apps below.",
) {
  val launcherHaptics = rememberLauncherHaptics()
  var filterQuery by remember { mutableStateOf("") }
  var orderedSelectedKeys by remember(currentFavorites) {
    mutableStateOf(currentFavorites.map { it.componentKey })
  }
  val appByKey = remember(allApps) { allApps.associateBy { it.componentKey } }
  val selectedKeySet = remember(orderedSelectedKeys) { orderedSelectedKeys.toSet() }
  val selectedOrderedApps =
    remember(orderedSelectedKeys, appByKey) {
      orderedSelectedKeys.mapNotNull { appByKey[it] }
    }
  val unselectedFilteredApps =
    remember(allApps, selectedKeySet, filterQuery) {
      val trimmed = filterQuery.trim()
      allApps
        .filter { it.componentKey !in selectedKeySet }
        .filter { trimmed.isEmpty() || it.label.contains(trimmed, ignoreCase = true) }
    }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = Modifier.fillMaxWidth().heightIn(max = 580.dp),
    ) {
      Column(modifier = Modifier.padding(18.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
          value = filterQuery,
          onValueChange = { filterQuery = it },
          singleLine = true,
          placeholder = { Text("Find an app to add") },
          leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
          trailingIcon = {
            if (filterQuery.isNotEmpty()) {
              IconButton(onClick = { filterQuery = "" }) {
                Icon(Icons.Outlined.Close, contentDescription = "Clear filter")
              }
            }
          },
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = MaterialTheme.colorScheme.primary,
              unfocusedBorderColor = MaterialTheme.colorScheme.outline,
              focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
              unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyColumn(
          modifier = Modifier.weight(1f, fill = false),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          if (selectedOrderedApps.isNotEmpty()) {
            item(key = "header_selected_order", contentType = "header") {
              Text(
                text = "SELECTED ORDER (${selectedOrderedApps.size})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(vertical = 4.dp),
              )
            }
            items(
              items = selectedOrderedApps,
              key = { "selected_${it.componentKey}" },
              contentType = { "selected_app" },
            ) { app ->
              val index = orderedSelectedKeys.indexOf(app.componentKey)
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                modifier = Modifier.fillMaxWidth().animateItem(),
              ) {
                Row(
                  modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  FramedAppIcon(
                    app = app,
                    frameSize = 36.dp,
                  )
                  Spacer(modifier = Modifier.width(12.dp))
                  Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  IconButton(
                    onClick = {
                      if (index > 0) {
                        launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
                        val mutable = orderedSelectedKeys.toMutableList()
                        val item = mutable.removeAt(index)
                        mutable.add(index - 1, item)
                        orderedSelectedKeys = mutable
                      }
                    },
                    enabled = index > 0,
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.KeyboardArrowUp,
                      contentDescription = "Move up",
                    )
                  }
                  IconButton(
                    onClick = {
                      if (index in 0 until orderedSelectedKeys.lastIndex) {
                        launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
                        val mutable = orderedSelectedKeys.toMutableList()
                        val item = mutable.removeAt(index)
                        mutable.add(index + 1, item)
                        orderedSelectedKeys = mutable
                      }
                    },
                    enabled = index in 0 until orderedSelectedKeys.lastIndex,
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.KeyboardArrowDown,
                      contentDescription = "Move down",
                    )
                  }
                  IconButton(
                    onClick = {
                      launcherHaptics.trigger(LauncherHapticEvent.SUBTLE_TAP)
                      orderedSelectedKeys = orderedSelectedKeys - app.componentKey
                    },
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Close,
                      contentDescription = "Remove favorite",
                    )
                  }
                }
              }
            }
          }

          if (unselectedFilteredApps.isNotEmpty()) {
            item(key = "header_add_apps", contentType = "header") {
              Text(
                text = "ADD APPS",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
              )
            }
            items(
              items = unselectedFilteredApps,
              key = { "unselected_${it.componentKey}" },
              contentType = { "unselected_app" },
            ) { app ->
              Surface(
                onClick = {
                  launcherHaptics.trigger(LauncherHapticEvent.TOGGLE_SWITCH)
                  orderedSelectedKeys = orderedSelectedKeys + app.componentKey
                },
                shape = RoundedCornerShape(8.dp),
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  FramedAppIcon(
                    app = app,
                    frameSize = 36.dp,
                  )
                  Spacer(modifier = Modifier.width(12.dp))
                  Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "Add to favorites",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                  )
                }
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          TextButton(onClick = onDismiss) {
            Text("Cancel")
          }
          Spacer(modifier = Modifier.width(8.dp))
          TextButton(
            onClick = {
              launcherHaptics.trigger(LauncherHapticEvent.CONFIRM_ACTION)
              onSave(selectedOrderedApps)
            }
          ) {
            Text("Save", color = MaterialTheme.colorScheme.primary)
          }
        }
      }
    }
  }
}

@Composable
fun MinimalDropdownItem(
  text: String,
  icon: @Composable () -> Unit,
  onClick: () -> Unit,
) {
  DropdownMenuItem(
    text = {
      Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
    },
    leadingIcon = icon,
    onClick = onClick,
  )
}
