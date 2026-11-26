package com.example.media

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Privacy-first in-memory registry of active unread notification counts per package.
 * Never persists, logs, or reads message body text — only tracks package counts in RAM.
 */
object NotificationBadgeRegistry {
  private val _counts = MutableStateFlow<Map<String, Int>>(emptyMap())
  val counts: StateFlow<Map<String, Int>> = _counts.asStateFlow()

  internal fun updateFromActiveNotifications(notifications: Array<StatusBarNotification>?) {
    if (notifications == null) {
      _counts.value = emptyMap()
      return
    }
    val map = mutableMapOf<String, Int>()
    for (sbn in notifications) {
      val notification = sbn.notification ?: continue
      val flags = notification.flags
      val isOngoing = (flags and Notification.FLAG_ONGOING_EVENT) != 0
      val isForeground = (flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
      val isGroupSummary = (flags and Notification.FLAG_GROUP_SUMMARY) != 0
      if (isOngoing || isForeground || isGroupSummary) continue
      val pkg = sbn.packageName ?: continue
      map[pkg] = (map[pkg] ?: 0) + 1
    }
    _counts.value = map
  }

  internal fun clear() {
    _counts.value = emptyMap()
  }
}

/**
 * Standard Android NotificationListenerService used solely on-device to read active
 * MediaSession playback controls and compute unread package badge counts.
 */
class LauncherNotificationListenerService : NotificationListenerService() {

  override fun onListenerConnected() {
    super.onListenerConnected()
    refreshBadges()
  }

  override fun onNotificationPosted(sbn: StatusBarNotification?) {
    super.onNotificationPosted(sbn)
    refreshBadges()
  }

  override fun onNotificationRemoved(sbn: StatusBarNotification?) {
    super.onNotificationRemoved(sbn)
    refreshBadges()
  }

  override fun onListenerDisconnected() {
    super.onListenerDisconnected()
    NotificationBadgeRegistry.clear()
  }

  private fun refreshBadges() {
    val active = runCatching { activeNotifications }.getOrNull()
    NotificationBadgeRegistry.updateFromActiveNotifications(active)
  }
}

@Immutable
data class NowPlayingState(
  val isActive: Boolean = false,
  val title: String = "",
  val artist: String = "",
  val packageName: String? = null,
  val isPlaying: Boolean = false,
  val hasListenerAccess: Boolean = false,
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
  val onOpenAccessSettings: () -> Unit,
)

fun hasNotificationListenerAccess(context: Context): Boolean {
  val enabledListeners =
    runCatching {
      Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
    }.getOrNull().orEmpty()
  val component = ComponentName(context, LauncherNotificationListenerService::class.java)
  return enabledListeners.contains(component.flattenToString()) ||
    enabledListeners.contains(component.flattenToShortString())
}

fun openNotificationListenerSettings(context: Context) {
  runCatching {
    context.startActivity(
      Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
      }
    )
  }
}

private fun extractScaledAlbumArt(meta: MediaMetadata?): ImageBitmap? {
  if (meta == null) return null
  val raw =
    meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
      ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
      ?: meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
      ?: return null
  return runCatching {
    val target = 96
    val scaled =
      if (raw.width > target || raw.height > target) {
        Bitmap.createScaledBitmap(raw, target, target, true)
      } else {
        raw
      }
    scaled.asImageBitmap()
  }.getOrNull()
}

@Composable
fun rememberNowPlayingController(enabled: Boolean): NowPlayingController {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var activeController by remember { mutableStateOf<MediaController?>(null) }
  var nowPlaying by remember(enabled) {
    mutableStateOf(
      NowPlayingState(hasListenerAccess = hasNotificationListenerAccess(context))
    )
  }

  DisposableEffect(enabled, context, lifecycleOwner) {
    if (!enabled) {
      activeController = null
      nowPlaying = NowPlayingState(hasListenerAccess = hasNotificationListenerAccess(context))
      onDispose {}
    } else {
      val manager =
        runCatching {
          context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        }.getOrNull()
      val component = ComponentName(context, LauncherNotificationListenerService::class.java)
      var currentObserved: MediaController? = null

      fun snapshotFromController(controller: MediaController?, hasAccess: Boolean): NowPlayingState {
        if (controller == null) return NowPlayingState(hasListenerAccess = hasAccess)
        val meta = controller.metadata
        val title =
          meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: ""
        val artist =
          meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""
        val playbackState = controller.playbackState
        val playback = playbackState?.state ?: PlaybackState.STATE_NONE
        val playing = playback == PlaybackState.STATE_PLAYING || playback == PlaybackState.STATE_BUFFERING
        val visible =
          title.isNotBlank() &&
            playback != PlaybackState.STATE_NONE &&
            playback != PlaybackState.STATE_STOPPED
        val duration = (meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
        val position = (playbackState?.position ?: 0L).coerceAtLeast(0L)
        val speed = playbackState?.playbackSpeed ?: if (playing) 1f else 0f
        val updatedAt = playbackState?.lastPositionUpdateTime ?: 0L
        return NowPlayingState(
          isActive = visible,
          title = title,
          artist = artist,
          packageName = controller.packageName,
          isPlaying = playing,
          hasListenerAccess = hasAccess,
          albumArt = extractScaledAlbumArt(meta),
          durationMs = duration,
          positionMs = position,
          playbackSpeed = speed,
          lastPositionUpdateElapsedMs = updatedAt,
        )
      }

      val controllerCallback =
        object : MediaController.Callback() {
          override fun onPlaybackStateChanged(state: PlaybackState?) {
            nowPlaying = snapshotFromController(currentObserved, hasAccess = true)
          }

          override fun onMetadataChanged(metadata: MediaMetadata?) {
            nowPlaying = snapshotFromController(currentObserved, hasAccess = true)
          }

          override fun onSessionDestroyed() {
            currentObserved = null
            activeController = null
            nowPlaying = NowPlayingState(hasListenerAccess = hasNotificationListenerAccess(context))
          }
        }

      fun bindToBestController(controllers: List<MediaController>?) {
        val chosen =
          controllers
            ?.firstOrNull { c ->
              val st = c.playbackState?.state
              st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_BUFFERING
            }
            ?: controllers?.firstOrNull { c ->
              val title =
                c.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                  ?: c.metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
              !title.isNullOrBlank()
            }

        if (currentObserved?.sessionToken != chosen?.sessionToken) {
          runCatching { currentObserved?.unregisterCallback(controllerCallback) }
          currentObserved = chosen
          activeController = chosen
          runCatching { chosen?.registerCallback(controllerCallback) }
        }
        nowPlaying = snapshotFromController(chosen, hasAccess = true)
      }

      val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
          bindToBestController(controllers)
        }

      var listenerRegistered = false

      fun registerSessions() {
        val access = hasNotificationListenerAccess(context)
        if (!access || manager == null) {
          currentObserved = null
          activeController = null
          nowPlaying = NowPlayingState(hasListenerAccess = access)
          return
        }
        runCatching {
          if (!listenerRegistered) {
            manager.addOnActiveSessionsChangedListener(sessionsListener, component)
            listenerRegistered = true
          }
          bindToBestController(manager.getActiveSessions(component))
        }.onFailure {
          nowPlaying = NowPlayingState(hasListenerAccess = false)
        }
      }

      fun unregisterSessions() {
        runCatching { currentObserved?.unregisterCallback(controllerCallback) }
        currentObserved = null
        activeController = null
        if (listenerRegistered && manager != null) {
          runCatching { manager.removeOnActiveSessionsChangedListener(sessionsListener) }
          listenerRegistered = false
        }
      }

      if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
        registerSessions()
      }
      val observer = LifecycleEventObserver { _, event ->
        when (event) {
          Lifecycle.Event.ON_RESUME -> registerSessions()
          Lifecycle.Event.ON_PAUSE -> unregisterSessions()
          else -> Unit
        }
      }
      lifecycleOwner.lifecycle.addObserver(observer)
      onDispose {
        lifecycleOwner.lifecycle.removeObserver(observer)
        unregisterSessions()
      }
    }
  }

  return remember(nowPlaying, activeController, context) {
    NowPlayingController(
      state = nowPlaying,
      onPlayPause = {
        val ctrl = activeController
        if (ctrl != null) {
          runCatching {
            if (nowPlaying.isPlaying) ctrl.transportControls.pause()
            else ctrl.transportControls.play()
          }
        }
      },
      onSkipNext = {
        runCatching { activeController?.transportControls?.skipToNext() }
      },
      onSkipPrevious = {
        runCatching { activeController?.transportControls?.skipToPrevious() }
      },
      onOpenMediaApp = {
        val pkg = nowPlaying.packageName
        if (!pkg.isNullOrBlank()) {
          runCatching {
            context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
              addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }?.let(context::startActivity)
          }
        }
      },
      onOpenAccessSettings = { openNotificationListenerSettings(context) },
    )
  }
}
