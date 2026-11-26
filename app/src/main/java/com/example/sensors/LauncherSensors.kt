package com.example.sensors

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.BatteryManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.BarometerTrend
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class CompassBarometerSnapshot(
  val azimuthDegrees: Float? = null,
  val cardinalLabel: String = "--",
  val pressureHpa: Float? = null,
  val hasCompassHardware: Boolean = false,
  val hasBarometerHardware: Boolean = false,
)

data class DeskStandSnapshot(
  val isCharging: Boolean = false,
  val isProppedOnStand: Boolean = false,
)

object SensorMath {

  /**
   * Flip-to-Focus: phone is face down (negative Z gravity) and proximity sensor is occluded.
   */
  fun isFaceDown(
    zGravity: Float,
    proximityNear: Boolean,
    gravityThreshold: Float = -8.2f,
  ): Boolean = proximityNear && zGravity <= gravityThreshold

  /**
   * Adaptive coastal dim %:
   * - Dark room (< 25 lux): gently deepen dim (+12..+18%) to cut night glare
   * - Dim room (25..150 lux): +5..+11%
   * - Bright daylight (> 800 lux): pull dim down subtly (-8..-14%) for outdoor legibility
   */
  fun computeAdaptiveDimPercent(
    baseDimPercent: Int,
    lux: Float?,
  ): Int {
    val clampedBase = baseDimPercent.coerceIn(0, 85)
    if (lux == null || lux.isNaN() || lux < 0f) return clampedBase
    val delta =
      when {
        lux < 10f -> 18
        lux < 40f -> 12
        lux < 150f -> 6
        lux < 600f -> 0
        lux < 2_500f -> -6
        else -> -12
      }
    return (clampedBase + delta).coerceIn(0, 88)
  }

  /**
   * Shake impulse detector comparing g-force spike against threshold with cooldown debounce.
   */
  fun detectShakeImpulse(
    ax: Float,
    ay: Float,
    az: Float,
    prevTriggerNs: Long,
    nowNs: Long,
    gThreshold: Float = 2.45f,
    cooldownNs: Long = 950_000_000L,
  ): Boolean {
    if (prevTriggerNs > 0L && (nowNs - prevTriggerNs) < cooldownNs) return false
    val gX = ax / SensorManager.GRAVITY_EARTH
    val gY = ay / SensorManager.GRAVITY_EARTH
    val gZ = az / SensorManager.GRAVITY_EARTH
    val gForce = sqrt(gX * gX + gY * gY + gZ * gZ)
    return gForce >= gThreshold
  }

  /**
   * Computes today's step count from the cumulative since-reboot hardware TYPE_STEP_COUNTER value.
   * Handles new day rollover as well as device reboot (where currentRaw < savedBaselineRaw).
   */
  fun computeStepsDeltaToday(
    currentRawSteps: Int,
    savedDate: String?,
    savedBaselineRaw: Int?,
    todayDate: String,
  ): Triple<String, Int, Int> {
    val safeRaw = currentRawSteps.coerceAtLeast(0)
    if (savedDate != todayDate || savedBaselineRaw == null) {
      return Triple(todayDate, safeRaw, 0)
    }
    return if (safeRaw < savedBaselineRaw) {
      // Device rebooted mid-day and hardware step counter reset to 0
      Triple(todayDate, 0, safeRaw)
    } else {
      Triple(todayDate, savedBaselineRaw, (safeRaw - savedBaselineRaw).coerceAtLeast(0))
    }
  }

  /**
   * Computes compass azimuth [0, 360) from gravity & geomagnetic vectors cleanly without Android native JNI deps.
   */
  fun computeAzimuthDegrees(
    gravity: FloatArray,
    geomagnetic: FloatArray,
  ): Float? {
    if (gravity.size < 3 || geomagnetic.size < 3) return null
    val ax = gravity[0].toDouble()
    val ay = gravity[1].toDouble()
    val az = gravity[2].toDouble()

    val normA = sqrt(ax * ax + ay * ay + az * az)
    if (normA < 0.1) return null

    // East = Geomagnetic x Gravity
    val ex = geomagnetic[1] * az - geomagnetic[2] * ay
    val ey = geomagnetic[2] * ax - geomagnetic[0] * az
    val ez = geomagnetic[0] * ay - geomagnetic[1] * ax
    val normE = sqrt(ex * ex + ey * ey + ez * ez)
    if (normE < 0.1) return null

    val invE = 1.0 / normE
    val eX = ex * invE
    val eY = ey * invE
    val eZ = ez * invE

    val invA = 1.0 / normA
    val gX = ax * invA
    val gY = ay * invA
    val gZ = az * invA

    // North = Gravity x East
    val nX = gY * eZ - gZ * eY
    val nY = gZ * eX - gX * eZ

    val azimuthRad = atan2(eY, nY)
    val deg = ((azimuthRad * 180.0 / PI) + 360.0) % 360.0
    return deg.toFloat()
  }

  fun formatCardinalDirection(degrees: Float): String {
    val normalized = ((degrees % 360f) + 360f) % 360f
    val index = ((normalized + 22.5f) / 45f).toInt() % 8
    return when (index) {
      0 -> "N"
      1 -> "NE"
      2 -> "E"
      3 -> "SE"
      4 -> "S"
      5 -> "SW"
      6 -> "W"
      else -> "NW"
    }
  }

  fun classifyPressureTrend(
    currentHpa: Float,
    previousHpa: Float?,
    thresholdHpa: Float = 0.7f,
  ): BarometerTrend {
    if (previousHpa == null) return BarometerTrend.STEADY
    val delta = currentHpa - previousHpa
    return when {
      delta >= thresholdHpa -> BarometerTrend.RISING
      delta <= -thresholdHpa -> BarometerTrend.FALLING
      else -> BarometerTrend.STEADY
    }
  }

  /**
   * Detects when phone is charging and propped upright or angled on a desk stand (not lying flat).
   */
  fun isDeskStandPosture(
    gx: Float,
    gy: Float,
    gz: Float,
    isCharging: Boolean,
  ): Boolean {
    if (!isCharging) return false
    val mag = sqrt(gx * gx + gy * gy + gz * gz)
    if (mag < 5f) return false
    val normZ = abs(gz / mag)
    val uprightPortraitOrLandscape = (gy / mag) >= 0.42f || abs(gx / mag) >= 0.55f
    return uprightPortraitOrLandscape && normZ <= 0.88f
  }
}

fun hasActivityRecognitionPermission(context: Context): Boolean {
  return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) ==
      PackageManager.PERMISSION_GRANTED
  } else {
    true
  }
}

fun findFlashCameraId(context: Context): Pair<CameraManager?, String?> {
  val hasFlash =
    runCatching { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH) }
      .getOrDefault(false)
  if (!hasFlash) return null to null
  val cameraManager =
    runCatching { context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager }.getOrNull()
      ?: return null to null
  val flashId =
    runCatching {
      cameraManager.cameraIdList.firstOrNull { id ->
        cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
      }
    }.getOrNull()
  return cameraManager to flashId
}

@Composable
fun rememberTorchState(): Pair<Boolean, () -> Boolean> {
  val context = LocalContext.current
  val (cameraManager, flashCameraId) = remember(context) { findFlashCameraId(context) }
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

  val toggleAction: () -> Boolean = remember(cameraManager, flashCameraId, torchOn) {
    {
      if (cameraManager != null && flashCameraId != null) {
        val next = !torchOn
        runCatching {
          cameraManager.setTorchMode(flashCameraId, next)
          torchOn = next
          true
        }.getOrDefault(false)
      } else {
        false
      }
    }
  }
  return torchOn to toggleAction
}

@Composable
fun rememberAmbientLuxState(enabled: Boolean): Float? {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var smoothedLux by remember(enabled) { mutableStateOf<Float?>(null) }

  DisposableEffect(enabled, context, lifecycleOwner) {
    if (!enabled) {
      smoothedLux = null
      onDispose {}
    } else {
      val sensorManager =
        runCatching { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }.getOrNull()
      val lightSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)
      if (sensorManager == null || lightSensor == null) {
        onDispose {}
      } else {
        val listener =
          object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
              val reading = event.values.firstOrNull() ?: return
              val prev = smoothedLux
              smoothedLux =
                if (prev == null) reading
                else if (abs(reading - prev) < 3f) prev
                else prev * 0.7f + reading * 0.3f
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
          }

        fun register() {
          runCatching {
            sensorManager.registerListener(listener, lightSensor, SensorManager.SENSOR_DELAY_NORMAL)
          }
        }

        fun unregister() {
          runCatching { sensorManager.unregisterListener(listener) }
        }

        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
          register()
        }
        val observer = LifecycleEventObserver { _, event ->
          when (event) {
            Lifecycle.Event.ON_RESUME -> register()
            Lifecycle.Event.ON_PAUSE -> unregister()
            else -> Unit
          }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
          lifecycleOwner.lifecycle.removeObserver(observer)
          unregister()
        }
      }
    }
  }

  return smoothedLux
}

@Composable
fun rememberFlipToFocusEffect(
  enabled: Boolean,
  onFaceDownChanged: (Boolean) -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val latestCallback by rememberUpdatedState(onFaceDownChanged)

  DisposableEffect(enabled, context, lifecycleOwner) {
    if (!enabled) {
      latestCallback(false)
      onDispose {}
    } else {
      val sensorManager =
        runCatching { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }.getOrNull()
      val proximity = sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
      val gravity =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
          ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

      if (sensorManager == null || proximity == null || gravity == null) {
        onDispose {}
      } else {
        var proximityNear = false
        var lastZGravity = 0f
        var currentlyFaceDown = false
        val nearThreshold = (proximity.maximumRange * 0.5f).coerceAtMost(4.5f)
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        var pendingStateChange: Runnable? = null

        fun scheduleFaceDownState(targetFaceDown: Boolean) {
          pendingStateChange?.let(mainHandler::removeCallbacks)
          if (targetFaceDown == currentlyFaceDown) {
            pendingStateChange = null
            return
          }
          val delayMs = if (targetFaceDown) 1_200L else 300L
          val runnable =
            Runnable {
              currentlyFaceDown = targetFaceDown
              latestCallback(targetFaceDown)
            }
          pendingStateChange = runnable
          mainHandler.postDelayed(runnable, delayMs)
        }

        val listener =
          object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
              when (event.sensor.type) {
                Sensor.TYPE_PROXIMITY -> {
                  proximityNear = (event.values.firstOrNull() ?: Float.MAX_VALUE) < nearThreshold
                }
                Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER -> {
                  if (event.values.size >= 3) {
                    lastZGravity = event.values[2]
                  }
                }
              }
              val nextFaceDown = SensorMath.isFaceDown(lastZGravity, proximityNear)
              scheduleFaceDownState(nextFaceDown)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
          }

        fun register() {
          runCatching {
            sensorManager.registerListener(listener, proximity, SensorManager.SENSOR_DELAY_NORMAL)
            sensorManager.registerListener(listener, gravity, SensorManager.SENSOR_DELAY_NORMAL)
          }
        }

        fun unregister() {
          pendingStateChange?.let(mainHandler::removeCallbacks)
          pendingStateChange = null
          runCatching { sensorManager.unregisterListener(listener) }
        }

        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
          register()
        }
        val observer = LifecycleEventObserver { _, event ->
          when (event) {
            Lifecycle.Event.ON_RESUME -> register()
            Lifecycle.Event.ON_PAUSE -> unregister()
            else -> Unit
          }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
          lifecycleOwner.lifecycle.removeObserver(observer)
          unregister()
          latestCallback(false)
        }
      }
    }
  }
}

@Composable
fun rememberShakeGestureEffect(
  enabled: Boolean,
  onShake: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val latestOnShake by rememberUpdatedState(onShake)

  DisposableEffect(enabled, context, lifecycleOwner) {
    if (!enabled) {
      onDispose {}
    } else {
      val sensorManager =
        runCatching { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }.getOrNull()
      val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
      if (sensorManager == null || accel == null) {
        onDispose {}
      } else {
        var lastTriggerNs = 0L
        val listener =
          object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
              if (event.values.size < 3) return
              val nowNs = event.timestamp
              if (
                SensorMath.detectShakeImpulse(
                  ax = event.values[0],
                  ay = event.values[1],
                  az = event.values[2],
                  prevTriggerNs = lastTriggerNs,
                  nowNs = nowNs,
                )
              ) {
                lastTriggerNs = nowNs
                latestOnShake()
              }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
          }

        fun register() {
          runCatching {
            sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
          }
        }

        fun unregister() {
          runCatching { sensorManager.unregisterListener(listener) }
        }

        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
          register()
        }
        val observer = LifecycleEventObserver { _, event ->
          when (event) {
            Lifecycle.Event.ON_RESUME -> register()
            Lifecycle.Event.ON_PAUSE -> unregister()
            else -> Unit
          }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
          lifecycleOwner.lifecycle.removeObserver(observer)
          unregister()
        }
      }
    }
  }
}

@Composable
fun rememberDailyStepsSensorEffect(
  enabled: Boolean,
  hasPermission: Boolean,
  onRawStepTotal: (Int) -> Unit,
): Boolean {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val latestOnStep by rememberUpdatedState(onRawStepTotal)

  val sensorManager =
    remember(context) {
      runCatching { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }.getOrNull()
    }
  val stepSensor = remember(sensorManager) { sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) }

  DisposableEffect(enabled, hasPermission, sensorManager, stepSensor, lifecycleOwner) {
    if (!enabled || !hasPermission || sensorManager == null || stepSensor == null) {
      onDispose {}
    } else {
      val listener =
        object : SensorEventListener {
          override fun onSensorChanged(event: SensorEvent) {
            val raw = event.values.firstOrNull()?.roundToInt() ?: return
            latestOnStep(raw)
          }

          override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

      fun register() {
        runCatching {
          sensorManager.registerListener(listener, stepSensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
      }

      fun unregister() {
        runCatching { sensorManager.unregisterListener(listener) }
      }

      if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
        register()
      }
      val observer = LifecycleEventObserver { _, event ->
        when (event) {
          Lifecycle.Event.ON_RESUME -> register()
          Lifecycle.Event.ON_PAUSE -> unregister()
          else -> Unit
        }
      }
      lifecycleOwner.lifecycle.addObserver(observer)
      onDispose {
        lifecycleOwner.lifecycle.removeObserver(observer)
        unregister()
      }
    }
  }

  return stepSensor != null
}

@Composable
fun rememberCompassAndBarometerState(
  enabled: Boolean,
  onPressureSample: (Float) -> Unit = {},
): CompassBarometerSnapshot {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val latestPressureCallback by rememberUpdatedState(onPressureSample)

  val sensorManager =
    remember(context) {
      runCatching { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }.getOrNull()
    }
  val accel = remember(sensorManager) { sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }
  val mag = remember(sensorManager) { sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) }
  val pressure = remember(sensorManager) { sensorManager?.getDefaultSensor(Sensor.TYPE_PRESSURE) }

  var azimuthDegrees by remember(enabled) { mutableStateOf<Float?>(null) }
  var pressureHpa by remember(enabled) { mutableStateOf<Float?>(null) }

  val hasCompass = accel != null && mag != null
  val hasBarometer = pressure != null

  DisposableEffect(enabled, sensorManager, accel, mag, pressure, lifecycleOwner) {
    if (!enabled || sensorManager == null || (!hasCompass && !hasBarometer)) {
      azimuthDegrees = null
      pressureHpa = null
      onDispose {}
    } else {
      val gravity = FloatArray(3)
      val geomagnetic = FloatArray(3)
      var hasGravity = false
      var hasGeo = false
      var lastPressureReportMs = 0L

      val listener =
        object : SensorEventListener {
          override fun onSensorChanged(event: SensorEvent) {
            when (event.sensor.type) {
              Sensor.TYPE_ACCELEROMETER -> {
                if (event.values.size >= 3) {
                  val alpha = 0.8f
                  gravity[0] = alpha * gravity[0] + (1f - alpha) * event.values[0]
                  gravity[1] = alpha * gravity[1] + (1f - alpha) * event.values[1]
                  gravity[2] = alpha * gravity[2] + (1f - alpha) * event.values[2]
                  hasGravity = true
                }
              }
              Sensor.TYPE_MAGNETIC_FIELD -> {
                if (event.values.size >= 3) {
                  val alpha = 0.8f
                  geomagnetic[0] = alpha * geomagnetic[0] + (1f - alpha) * event.values[0]
                  geomagnetic[1] = alpha * geomagnetic[1] + (1f - alpha) * event.values[1]
                  geomagnetic[2] = alpha * geomagnetic[2] + (1f - alpha) * event.values[2]
                  hasGeo = true
                }
              }
              Sensor.TYPE_PRESSURE -> {
                val hpa = event.values.firstOrNull() ?: return
                pressureHpa = hpa
                val now = System.currentTimeMillis()
                if (now - lastPressureReportMs >= 5_000L) {
                  lastPressureReportMs = now
                  latestPressureCallback(hpa)
                }
              }
            }
            if (hasGravity && hasGeo) {
              val rawDeg = SensorMath.computeAzimuthDegrees(gravity, geomagnetic)
              if (rawDeg != null) {
                val prev = azimuthDegrees
                azimuthDegrees =
                  if (prev == null) rawDeg
                  else {
                    val delta = ((rawDeg - prev + 540f) % 360f) - 180f
                    if (abs(delta) < 1.5f) prev else ((prev + delta * 0.28f) + 360f) % 360f
                  }
              }
            }
          }

          override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

      fun register() {
        runCatching {
          if (accel != null && mag != null) {
            sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
            sensorManager.registerListener(listener, mag, SensorManager.SENSOR_DELAY_UI)
          }
          if (pressure != null) {
            sensorManager.registerListener(listener, pressure, SensorManager.SENSOR_DELAY_NORMAL)
          }
        }
      }

      fun unregister() {
        runCatching { sensorManager.unregisterListener(listener) }
      }

      if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
        register()
      }
      val observer = LifecycleEventObserver { _, event ->
        when (event) {
          Lifecycle.Event.ON_RESUME -> register()
          Lifecycle.Event.ON_PAUSE -> unregister()
          else -> Unit
        }
      }
      lifecycleOwner.lifecycle.addObserver(observer)
      onDispose {
        lifecycleOwner.lifecycle.removeObserver(observer)
        unregister()
      }
    }
  }

  return CompassBarometerSnapshot(
    azimuthDegrees = azimuthDegrees,
    cardinalLabel = azimuthDegrees?.let(SensorMath::formatCardinalDirection) ?: "--",
    pressureHpa = pressureHpa,
    hasCompassHardware = hasCompass,
    hasBarometerHardware = hasBarometer,
  )
}

@Composable
fun rememberDeskStandChargingState(enabled: Boolean): DeskStandSnapshot {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var isCharging by remember { mutableStateOf(false) }
  var isPropped by remember(enabled) { mutableStateOf(false) }

  DisposableEffect(enabled, context) {
    if (!enabled) {
      isCharging = false
      onDispose {}
    } else {
      fun parsePlugged(intent: Intent?): Boolean {
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        return plugged != 0 ||
          status == BatteryManager.BATTERY_STATUS_CHARGING ||
          status == BatteryManager.BATTERY_STATUS_FULL
      }
      val receiver =
        object : BroadcastReceiver() {
          override fun onReceive(ctx: Context?, intent: Intent?) {
            isCharging = parsePlugged(intent)
          }
        }
      val sticky =
        ContextCompat.registerReceiver(
          context,
          receiver,
          IntentFilter(Intent.ACTION_BATTERY_CHANGED),
          ContextCompat.RECEIVER_EXPORTED,
        )
      isCharging = parsePlugged(sticky)
      onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
  }

  DisposableEffect(enabled, isCharging, context, lifecycleOwner) {
    if (!enabled || !isCharging) {
      isPropped = false
      onDispose {}
    } else {
      val sensorManager =
        runCatching { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }.getOrNull()
      val gravity =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
          ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
      if (sensorManager == null || gravity == null) {
        onDispose {}
      } else {
        val listener =
          object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
              if (event.values.size < 3) return
              isPropped =
                SensorMath.isDeskStandPosture(
                  gx = event.values[0],
                  gy = event.values[1],
                  gz = event.values[2],
                  isCharging = isCharging,
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
          }

        fun register() {
          runCatching {
            sensorManager.registerListener(listener, gravity, SensorManager.SENSOR_DELAY_NORMAL)
          }
        }

        fun unregister() {
          runCatching { sensorManager.unregisterListener(listener) }
        }

        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
          register()
        }
        val observer = LifecycleEventObserver { _, event ->
          when (event) {
            Lifecycle.Event.ON_RESUME -> register()
            Lifecycle.Event.ON_PAUSE -> unregister()
            else -> Unit
          }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
          lifecycleOwner.lifecycle.removeObserver(observer)
          unregister()
        }
      }
    }
  }

  return DeskStandSnapshot(
    isCharging = isCharging,
    isProppedOnStand = isPropped,
  )
}
