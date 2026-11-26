package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

enum class BreathingPhase(val label: String, val cue: String) {
  INHALE("Inhale", "Breathe in gently"),
  HOLD_IN("Hold", "Pause softly"),
  EXHALE("Exhale", "Release slowly"),
  HOLD_OUT("Rest", "Stay quiet"),
}

data class BreathingPhaseState(
  val phase: BreathingPhase,
  val secondsRemainingInPhase: Int,
  val phaseProgress: Float,
  val circleScale: Float,
  val cycleNumber: Int,
)

object BoxBreathingEngine {
  const val PHASE_DURATION_MS = 4_000L
  const val CYCLE_DURATION_MS = PHASE_DURATION_MS * 4L

  /**
   * Pure 4-4-4-4 box breathing calculator for deterministic UI rendering & unit tests.
   */
  fun computePhase(elapsedMillis: Long): BreathingPhaseState {
    val safeElapsed = elapsedMillis.coerceAtLeast(0L)
    val cycleNumber = (safeElapsed / CYCLE_DURATION_MS).toInt() + 1
    val cycleOffset = safeElapsed % CYCLE_DURATION_MS
    val phaseIndex = (cycleOffset / PHASE_DURATION_MS).toInt().coerceIn(0, 3)
    val offsetInPhase = cycleOffset % PHASE_DURATION_MS
    val progress = (offsetInPhase.toFloat() / PHASE_DURATION_MS.toFloat()).coerceIn(0f, 1f)
    val secondsLeft = (((PHASE_DURATION_MS - offsetInPhase + 999L) / 1000L).toInt()).coerceIn(1, 4)

    val phase =
      when (phaseIndex) {
        0 -> BreathingPhase.INHALE
        1 -> BreathingPhase.HOLD_IN
        2 -> BreathingPhase.EXHALE
        else -> BreathingPhase.HOLD_OUT
      }

    // Smooth ease-in-out curve for breathing circle expansion/contraction
    val eased = progress * progress * (3f - 2f * progress)
    val scale =
      when (phase) {
        BreathingPhase.INHALE -> 0.72f + 0.36f * eased
        BreathingPhase.HOLD_IN -> 1.08f
        BreathingPhase.EXHALE -> 1.08f - 0.36f * eased
        BreathingPhase.HOLD_OUT -> 0.72f
      }

    return BreathingPhaseState(
      phase = phase,
      secondsRemainingInPhase = secondsLeft,
      phaseProgress = progress,
      circleScale = scale,
      cycleNumber = cycleNumber,
    )
  }
}

/**
 * Generates soft acoustic singing-bowl chimes via PCM AudioTrack without requiring media files.
 * Respects device ringer mode so it never disturbs silent mode.
 */
object FocusChimePlayer {
  private val scope = CoroutineScope(Dispatchers.Default)

  fun playStartChime(context: Context, enabled: Boolean) {
    if (!enabled || isDeviceSilent(context)) return
    scope.launch {
      playHarmonicNotes(
        notes = listOf(432.0 to 360, 648.0 to 520),
        volumeScale = 0.24,
      )
    }
  }

  fun playEndChime(context: Context, enabled: Boolean) {
    if (!enabled || isDeviceSilent(context)) return
    scope.launch {
      playHarmonicNotes(
        notes = listOf(528.0 to 420, 396.0 to 620),
        volumeScale = 0.26,
      )
    }
  }

  private fun isDeviceSilent(context: Context): Boolean {
    val audioManager =
      runCatching { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()
        ?: return false
    return audioManager.ringerMode == AudioManager.RINGER_MODE_SILENT
  }

  private fun playHarmonicNotes(
    notes: List<Pair<Double, Int>>,
    volumeScale: Double,
  ) {
    val sampleRate = 22_050
    val totalSamples = notes.sumOf { (_, ms) -> (sampleRate * ms) / 1000 }
    if (totalSamples <= 0) return

    val pcm = ShortArray(totalSamples)
    var writePos = 0
    for ((freqHz, durationMs) in notes) {
      val count = (sampleRate * durationMs) / 1000
      for (i in 0 until count) {
        val t = i.toDouble() / sampleRate.toDouble()
        val norm = i.toDouble() / count.toDouble()
        // Smooth bell attack (25ms) + exponential decay
        val attack = (t / 0.025).coerceIn(0.0, 1.0)
        val decay = exp(-3.4 * norm)
        val fundamental = sin(2.0 * PI * freqHz * t)
        val overtone = 0.28 * sin(2.0 * PI * (freqHz * 2.0) * t)
        val sample = (fundamental + overtone) * attack * decay * volumeScale
        pcm[writePos++] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
      }
    }

    runCatching {
      val track =
        AudioTrack.Builder()
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
              .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
              .build()
          )
          .setAudioFormat(
            AudioFormat.Builder()
              .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
              .setSampleRate(sampleRate)
              .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
              .build()
          )
          .setBufferSizeInBytes(pcm.size * 2)
          .setTransferMode(AudioTrack.MODE_STATIC)
          .build()
      track.write(pcm, 0, pcm.size)
      track.play()
      Thread.sleep((notes.sumOf { it.second } + 80).toLong())
      track.stop()
      track.release()
    }
  }
}
