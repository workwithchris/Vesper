package com.example.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.StickyNoteColor
import com.example.model.StickyNoteItem
import com.example.ui.theme.DangerRed
import com.example.ui.theme.GeistMonoNumericStyle
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.MathEvaluator
import com.example.util.SmartSearchEngine

@Composable
internal fun StickyNoteEditorDialog(
  existingNote: StickyNoteItem?,
  onSave: (existingId: String?, text: String, color: StickyNoteColor, isPinned: Boolean) -> Unit,
  onDelete: ((String) -> Unit)?,
  onDismiss: () -> Unit,
) {
  var text by remember(existingNote) { mutableStateOf(existingNote?.text.orEmpty()) }
  var selectedColor by remember(existingNote) {
    mutableStateOf(existingNote?.color ?: StickyNoteColor.AMBER)
  }
  var isPinned by remember(existingNote) { mutableStateOf(existingNote?.isPinned ?: false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(16.dp),
    containerColor = MaterialTheme.colorScheme.surface,
    title = {
      Text(if (existingNote == null) "New sticky note" else "Edit sticky note")
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = text,
          onValueChange = { if (it.length <= 160) text = it },
          minLines = 3,
          maxLines = 5,
          placeholder = { Text("Door code, grocery list, quick reminder...") },
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = selectedColor.tintColor,
              unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            ),
          modifier = Modifier.fillMaxWidth().testTag("sticky_note_input"),
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "NOTE TINT",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            StickyNoteColor.entries.forEach { swatch ->
              val selected = swatch == selectedColor
              Box(
                modifier =
                  Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable { selectedColor = swatch }
                    .semantics { contentDescription = "${swatch.label} note color" }
                    .testTag("sticky_note_color_${swatch.name.lowercase()}"),
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier =
                    Modifier
                      .size(if (selected) 32.dp else 26.dp)
                      .clip(CircleShape)
                      .background(swatch.tintColor)
                      .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.onBackground else Color.Transparent,
                        shape = CircleShape,
                      ),
                  contentAlignment = Alignment.Center,
                ) {
                  if (selected) {
                    Icon(
                      imageVector = Icons.Outlined.Check,
                      contentDescription = null,
                      tint = Color.Black,
                      modifier = Modifier.size(14.dp),
                    )
                  }
                }
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.PushPin,
              contentDescription = null,
              tint =
                if (isPinned) selectedColor.tintColor
                else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = "Pin to front",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }
          Switch(
            checked = isPinned,
            onCheckedChange = { isPinned = it },
            modifier = Modifier.testTag("sticky_note_pin_switch"),
          )
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = { onSave(existingNote?.id, text, selectedColor, isPinned) },
        enabled = text.isNotBlank(),
        modifier = Modifier.testTag("sticky_note_save_button"),
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      Row {
        if (existingNote != null && onDelete != null) {
          TextButton(
            onClick = { onDelete(existingNote.id) },
            modifier = Modifier.testTag("sticky_note_delete_button"),
          ) {
            Text("Delete", color = DangerRed)
          }
        }
        TextButton(onClick = onDismiss) { Text("Cancel") }
      }
    },
    modifier = Modifier.testTag("sticky_note_editor_dialog"),
  )
}

@Composable
internal fun DailyTaskAddDialog(
  onAddTask: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var title by remember { mutableStateOf("") }
  val quickPresets = remember { listOf("Hydrate", "Stretch 5m", "Inbox zero", "Review plan") }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(16.dp),
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text("Add checklist item") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = title,
          onValueChange = { if (it.length <= 64) title = it },
          singleLine = true,
          placeholder = { Text("e.g. Call dentist at 3pm") },
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = MaterialTheme.colorScheme.primary,
              unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            ),
          modifier = Modifier.fillMaxWidth().testTag("daily_task_input"),
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          quickPresets.forEach { preset ->
            OutlinedButton(
              onClick = { title = preset },
              shape = CircleShape,
              border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
            ) {
              Text(text = preset, style = MaterialTheme.typography.labelSmall)
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = { onAddTask(title) },
        enabled = title.isNotBlank(),
        modifier = Modifier.testTag("daily_task_save_button"),
      ) {
        Text("Add")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
    modifier = Modifier.testTag("daily_task_add_dialog"),
  )
}

@Composable
internal fun QuickCalculatorDialog(
  onDismiss: () -> Unit,
) {
  var expression by remember { mutableStateOf("") }
  var copiedFeedback by remember { mutableStateOf(false) }
  val clipboardManager = LocalClipboardManager.current
  val evaluated =
    remember(expression) {
      MathEvaluator.evaluateToString(expression)
        ?: SmartSearchEngine.evaluateUnitConversion(expression)
    }
  val presets =
    remember {
      listOf("20% of 150", "100 km to mi", "72 f to c", "5 kg to lb")
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(16.dp),
    containerColor = MaterialTheme.colorScheme.surface,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.Calculate,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Text("Quick calc & units")
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = expression,
          onValueChange = {
            expression = it
            copiedFeedback = false
          },
          singleLine = true,
          placeholder = { Text("e.g. (48 + 12) * 1.15 or 10 km to mi") },
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = MaterialTheme.colorScheme.primary,
              unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            ),
          modifier = Modifier.fillMaxWidth().testTag("quick_calc_input"),
        )

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          border =
            BorderStroke(
              1.dp,
              if (evaluated != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
              else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
            ),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = if (copiedFeedback) "COPIED" else "RESULT",
                style = MaterialTheme.typography.labelSmall,
                color =
                  if (copiedFeedback) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = evaluated ?: "Enter math or conversion",
                style =
                  if (evaluated != null) {
                    MaterialTheme.typography.titleLarge.copy(
                      fontFamily = JetBrainsMonoFamily,
                      fontWeight = FontWeight.SemiBold,
                    )
                  } else {
                    GeistMonoNumericStyle.copy(fontSize = 13.sp)
                  },
                color =
                  if (evaluated != null) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("quick_calc_result"),
              )
            }
            if (evaluated != null) {
              IconButton(
                onClick = {
                  clipboardManager.setText(AnnotatedString(evaluated))
                  copiedFeedback = true
                },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("quick_calc_copy_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.ContentCopy,
                  contentDescription = "Copy result",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          presets.forEach { sample ->
            OutlinedButton(
              onClick = {
                expression = sample
                copiedFeedback = false
              },
              shape = CircleShape,
              border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
            ) {
              Text(text = sample, style = MaterialTheme.typography.labelSmall)
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Done") }
    },
    modifier = Modifier.testTag("quick_calc_dialog"),
  )
}
