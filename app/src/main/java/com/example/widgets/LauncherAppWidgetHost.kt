package com.example.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Bundle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

class LauncherAppWidgetHostManager(private val context: Context) {
  val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(context.applicationContext)
  val appWidgetHost: AppWidgetHost = AppWidgetHost(context.applicationContext, APPWIDGET_HOST_ID)

  fun startListening() {
    runCatching { appWidgetHost.startListening() }
  }

  fun stopListening() {
    runCatching { appWidgetHost.stopListening() }
  }

  fun allocateId(): Int = appWidgetHost.allocateAppWidgetId()

  fun deleteId(appWidgetId: Int) {
    runCatching { appWidgetHost.deleteAppWidgetId(appWidgetId) }
  }

  fun getProviderInfo(appWidgetId: Int): AppWidgetProviderInfo? =
    runCatching { appWidgetManager.getAppWidgetInfo(appWidgetId) }.getOrNull()

  fun createHostView(appWidgetId: Int): AppWidgetHostView? {
    val info = getProviderInfo(appWidgetId) ?: return null
    return runCatching {
      appWidgetHost.createView(context.applicationContext, appWidgetId, info).apply {
        setAppWidget(appWidgetId, info)
        val minW = (info.minWidth / context.resources.displayMetrics.density).toInt().coerceAtLeast(180)
        val minH = (info.minHeight / context.resources.displayMetrics.density).toInt().coerceIn(80, 260)
        val options =
          Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, minW)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 360)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, minH)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 280)
          }
        updateAppWidgetOptions(options)
      }
    }.getOrNull()
  }

  companion object {
    const val APPWIDGET_HOST_ID = 0x56455350 // "VESP"
  }
}

@Composable
fun rememberAppWidgetHostManager(): LauncherAppWidgetHostManager {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val manager = remember(context.applicationContext) { LauncherAppWidgetHostManager(context) }

  DisposableEffect(manager, lifecycleOwner) {
    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
      manager.startListening()
    }
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_START -> manager.startListening()
        Lifecycle.Event.ON_STOP -> manager.stopListening()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      manager.stopListening()
    }
  }
  return manager
}

@Composable
fun PinnedAndroidWidgetCard(
  appWidgetId: Int,
  hostManager: LauncherAppWidgetHostManager,
  onRemove: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val providerInfo = remember(appWidgetId, hostManager) { hostManager.getProviderInfo(appWidgetId) }
  val widgetLabel =
    remember(providerInfo) {
      providerInfo?.loadLabel(context.packageManager)?.trim().orEmpty().ifEmpty { "Pinned Widget" }
    }
  val minHeightDp =
    remember(providerInfo, context) {
      val px = providerInfo?.minHeight ?: 0
      val dp = if (px > 0) (px / context.resources.displayMetrics.density).toInt() else 120
      dp.coerceIn(96, 260).dp
    }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
    modifier = modifier.fillMaxWidth().testTag("pinned_widget_card_$appWidgetId"),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Outlined.Widgets,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = widgetLabel,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(
          onClick = { onRemove(appWidgetId) },
          modifier = Modifier.minimumInteractiveComponentSize().size(32.dp).testTag("remove_widget_$appWidgetId"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Close,
            contentDescription = "Remove $widgetLabel widget",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
        }
      }

      if (providerInfo != null) {
        Box(
          modifier = Modifier.fillMaxWidth().heightIn(min = minHeightDp, max = 280.dp),
          contentAlignment = Alignment.Center,
        ) {
          AndroidView(
            factory = { ctx ->
              hostManager.createHostView(appWidgetId)
                ?: android.widget.FrameLayout(ctx)
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = minHeightDp, max = 280.dp),
          )
        }
      } else {
        Text(
          text = "Widget unavailable — tap × to remove.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
        )
      }
    }
  }
}
