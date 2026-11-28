package com.example.media

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay

@Immutable
data class NowPlayingState(
  val isActive: Boolean = false,
  val title: String = "",
  val artist: String = "",
  val packageName: String? = null,
  val isPlaying: Boolean = false,
  val albumArt: ImageBitmap? = null,
  val durationMs: Long = 0L,
  val positionMs: Long = 0L,
  val playbackSpeed: Float = 1f,
  val lastPositionUpdateElapsedMs: Long = 0L,
)

class NowPlayingController(
  val state: NowPlayingState,
  val onPlayPause: () -> Unit,
  val onSkipNext: () -> Unit,
  val onSkipPrevious: () -> Unit,
  val onOpenMediaApp: () -> Unit,
)

private data class ResolvedMusicApp(
  val packageName: String,
  val label: String,
)

private fun resolveDefaultMusicApp(context: Context): ResolvedMusicApp? {
  val musicIntent =
    Intent(Intent.ACTION_MAIN).apply {
      addCategory(Intent.CATEGORY_APP_MUSIC)
    }
  val pm = context.packageManager
  val resolved =
    runCatching {
      pm.resolveActivity(musicIntent, 0)
        ?: pm.queryIntentActivities(musicIntent, 0).firstOrNull()
    }.getOrNull() ?: return null
  val pkg = resolved.activityInfo?.packageName?.takeIf { it.isNotBlank() } ?: return null
  val label = runCatching { resolved.loadLabel(pm)?.toString() }.getOrNull().orEmpty()
  return ResolvedMusicApp(packageName = pkg, label = label.ifBlank { "Music" })
}

private fun dispatchMediaKey(audioManager: AudioManager?, keyCode: Int) {
  if (audioManager == null) return
  val now = SystemClock.uptimeMillis()
  runCatching {
    audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
    audioManager.dispatchMediaKeyEvent(KeyEvent(now, now + 15L, KeyEvent.ACTION_UP, keyCode, 0))
  }
}

/**
 * Zero-permission media playback controller powered by Android [AudioManager].
 * Avoids BIND_NOTIFICATION_LISTENER_SERVICE so the APK stays privacy-minimal and passes
 * Google Play Protect Enhanced Fraud Protection cleanly.
 */
@Composable
fun rememberNowPlayingController(enabled: Boolean): NowPlayingController {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val audioManager = remember(context) {
    runCatching { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()
  }
  val defaultMusicApp = remember(context) { resolveDefaultMusicApp(context) }

  var isResumed by remember(lifecycleOwner) {
    mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
  }
  var isMusicActive by remember(enabled) {
    mutableStateOf(enabled && runCatching { audioManager?.isMusicActive == true }.getOrDefault(false))
  }
  var lastActiveElapsedMs by remember { mutableLongStateOf(0L) }
  var pollTrigger by remember { mutableLongStateOf(0L) }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> isResumed = true
        Lifecycle.Event.ON_PAUSE -> isResumed = false
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(enabled, isResumed, pollTrigger) {
    if (!enabled) {
      isMusicActive = false
      lastActiveElapsedMs = 0L
      return@LaunchedEffect
    }
    while (isResumed) {
      val active = runCatching { audioManager?.isMusicActive == true }.getOrDefault(false)
      isMusicActive = active
      if (active) {
        lastActiveElapsedMs = SystemClock.elapsedRealtime()
      }
      delay(1_500L)
    }
  }

  val recentlyPaused =
    !isMusicActive &&
      lastActiveElapsedMs > 0L &&
      (SystemClock.elapsedRealtime() - lastActiveElapsedMs) <= 20_000L

  val nowPlaying =
    remember(enabled, isMusicActive, recentlyPaused, defaultMusicApp) {
      val visible = enabled && (isMusicActive || recentlyPaused)
      if (!visible) {
        NowPlayingState()
      } else {
        val subtitle =
          when {
            defaultMusicApp != null && isMusicActive -> "${defaultMusicApp.label} · Playing"
            defaultMusicApp != null -> "${defaultMusicApp.label} · Paused"
            isMusicActive -> "Audio active · Tap to open"
            else -> "Paused · Tap to resume"
          }
        NowPlayingState(
          isActive = true,
          title = if (isMusicActive) "Now Playing" else "Playback Paused",
          artist = subtitle,
          packageName = defaultMusicApp?.packageName,
          isPlaying = isMusicActive,
        )
      }
    }

  return remember(nowPlaying, audioManager, context, defaultMusicApp) {
    NowPlayingController(
      state = nowPlaying,
      onPlayPause = {
        dispatchMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        lastActiveElapsedMs = SystemClock.elapsedRealtime()
        isMusicActive = !isMusicActive
        pollTrigger++
      },
      onSkipNext = {
        dispatchMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_NEXT)
        lastActiveElapsedMs = SystemClock.elapsedRealtime()
        pollTrigger++
      },
      onSkipPrevious = {
        dispatchMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        lastActiveElapsedMs = SystemClock.elapsedRealtime()
        pollTrigger++
      },
      onOpenMediaApp = {
        val pkg = defaultMusicApp?.packageName
        val launchIntent =
          if (!pkg.isNullOrBlank()) {
            context.packageManager.getLaunchIntentForPackage(pkg)
          } else {
            null
          }
            ?: Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_APP_MUSIC) }
        runCatching {
          launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          context.startActivity(launchIntent)
        }
      },
    )
  }
}
