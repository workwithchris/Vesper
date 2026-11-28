package com.example.util

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object FocusTimerAlertManager {
  private const val TAG = "FocusTimerAlertManager"
  const val CHANNEL_ID = "vesper_focus_timers"
  const val EXTRA_TITLE = "extra_focus_title"
  const val EXTRA_BODY = "extra_focus_body"
  const val EXTRA_PLAY_CHIME = "extra_play_chime"
  private const val REQUEST_CODE_ALARM = 4109
  private const val NOTIFICATION_ID = 4109

  fun hasNotificationPermission(context: Context): Boolean {
    val notificationsEnabled =
      runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }
        .getOrDefault(true)
    if (!notificationsEnabled) return false
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  fun ensureNotificationChannel(context: Context) {
    val manager =
      context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
    if (manager.getNotificationChannel(CHANNEL_ID) != null) return
    val channel =
      NotificationChannel(
        CHANNEL_ID,
        context.getString(R.string.focus_notification_channel_name),
        NotificationManager.IMPORTANCE_DEFAULT,
      ).apply {
        description = context.getString(R.string.focus_notification_channel_desc)
        enableVibration(true)
      }
    manager.createNotificationChannel(channel)
  }

  fun scheduleCompletionAlert(
    context: Context,
    triggerAtMillis: Long,
    durationMinutes: Int,
    timedAppLabel: String?,
    playChime: Boolean,
  ) {
    if (triggerAtMillis <= System.currentTimeMillis()) return
    ensureNotificationChannel(context)
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    val title =
      if (timedAppLabel.isNullOrBlank()) {
        context.getString(R.string.focus_timer_done_title)
      } else {
        context.getString(R.string.timed_focus_done_title)
      }
    val body =
      if (timedAppLabel.isNullOrBlank()) {
        context.getString(R.string.focus_timer_done_body)
      } else {
        context.getString(R.string.timed_focus_done_body, durationMinutes, timedAppLabel)
      }
    val pendingIntent = buildPendingIntent(context, title, body, playChime)
    runCatching {
      alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    }
  }

  fun cancelCompletionAlert(context: Context) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    val pendingIntent = buildPendingIntent(context, "", "", false)
    runCatching { alarmManager.cancel(pendingIntent) }
    runCatching { NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) }
  }

  private fun buildPendingIntent(
    context: Context,
    title: String,
    body: String,
    playChime: Boolean,
  ): PendingIntent {
    val intent =
      Intent(context, FocusTimerReceiver::class.java).apply {
        putExtra(EXTRA_TITLE, title)
        putExtra(EXTRA_BODY, body)
        putExtra(EXTRA_PLAY_CHIME, playChime)
      }
    return PendingIntent.getBroadcast(
      context,
      REQUEST_CODE_ALARM,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  /**
   * Posts the focus completion notification when permitted (API 33+ POST_NOTIFICATIONS granted,
   * or older SDKs with system notifications enabled). Falls back to an in-app/system Toast cue
   * when permission is denied or notifications are disabled.
   *
   * @return true if the system notification was posted, false if the fallback path was used.
   */
  internal fun postCompletionNotification(
    context: Context,
    title: String,
    body: String,
  ): Boolean {
    val resolvedTitle = title.ifBlank { context.getString(R.string.focus_timer_done_title) }
    val resolvedBody = body.ifBlank { context.getString(R.string.focus_timer_done_body) }
    val notificationManager = NotificationManagerCompat.from(context)

    val canPostNotification =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED && notificationManager.areNotificationsEnabled()
      } else {
        notificationManager.areNotificationsEnabled()
      }

    if (!canPostNotification) {
      triggerFallbackAlert(context, resolvedTitle, resolvedBody)
      return false
    }

    ensureNotificationChannel(context)
    val openHomeIntent =
      Intent(context, MainActivity::class.java).apply {
        action = Intent.ACTION_MAIN
        addCategory(Intent.CATEGORY_HOME)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val contentIntent =
      PendingIntent.getActivity(
        context,
        REQUEST_CODE_ALARM + 1,
        openHomeIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val notification =
      NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(resolvedTitle)
        .setContentText(resolvedBody)
        .setAutoCancel(true)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setContentIntent(contentIntent)
        .build()

    return try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
          PackageManager.PERMISSION_GRANTED
      ) {
        triggerFallbackAlert(context, resolvedTitle, resolvedBody)
        false
      } else {
        notificationManager.notify(NOTIFICATION_ID, notification)
        true
      }
    } catch (e: SecurityException) {
      Log.w(TAG, "POST_NOTIFICATIONS denied at runtime; using fallback alert", e)
      triggerFallbackAlert(context, resolvedTitle, resolvedBody)
      false
    }
  }

  private fun triggerFallbackAlert(
    context: Context,
    title: String,
    body: String,
  ) {
    val appContext = context.applicationContext ?: context
    val message = "$title — $body"
    runCatching {
      Handler(Looper.getMainLooper()).post {
        runCatching {
          Toast.makeText(appContext, message, Toast.LENGTH_LONG).show()
        }
      }
    }
  }
}

class FocusTimerReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val title = intent.getStringExtra(FocusTimerAlertManager.EXTRA_TITLE).orEmpty()
    val body = intent.getStringExtra(FocusTimerAlertManager.EXTRA_BODY).orEmpty()
    val playChime = intent.getBooleanExtra(FocusTimerAlertManager.EXTRA_PLAY_CHIME, true)
    val notificationPosted = FocusTimerAlertManager.postCompletionNotification(context, title, body)
    if (playChime || !notificationPosted) {
      FocusChimePlayer.playEndChime(context, enabled = true)
    }
  }
}
