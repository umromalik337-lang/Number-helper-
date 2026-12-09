package com.example.ui.components

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.automation.AutomationSnapshot
import com.example.automation.AutomationState
import com.example.ui.theme.NumberItemStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchAddNumbersSheet(
  onDismiss: () -> Unit,
  onConfirm: (rawText: String, replaceExisting: Boolean) -> Unit,
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var rawInput by remember { mutableStateOf("") }
  val parsedPreview = remember(rawInput) { AutomationState.parseNumbersInput(rawInput) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .navigationBarsPadding()
          .padding(bottom = 20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.add_numbers_title),
          style = MaterialTheme.typography.titleLarge,
        )
        TextButton(
          onClick = {
            val clipboard =
              context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clipText =
              clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
            if (clipText.isNotBlank()) {
              rawInput = if (rawInput.isBlank()) clipText else "$rawInput\n$clipText"
            }
          },
          modifier = Modifier.testTag("paste_clipboard_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.ContentPaste,
            contentDescription = "Paste from clipboard",
          )
          Spacer(Modifier.width(6.dp))
          Text("Paste")
        }
      }

      Text(
        text = "Enter one number per line, or separate with commas or spaces.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      OutlinedTextField(
        value = rawInput,
        onValueChange = { rawInput = it },
        modifier = Modifier.fillMaxWidth().height(160.dp).testTag("batch_numbers_input"),
        placeholder = { Text("1001\n1002\n1003") },
        textStyle = NumberItemStyle,
        shape = RoundedCornerShape(16.dp),
      )

      Text(
        text =
          if (parsedPreview.isEmpty()) "0 items detected"
          else "${parsedPreview.size} item${if (parsedPreview.size == 1) "" else "s"} ready",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OutlinedButton(
          onClick = {
            onConfirm(rawInput, true)
            onDismiss()
          },
          enabled = parsedPreview.isNotEmpty(),
          modifier = Modifier.weight(1f).height(48.dp).testTag("replace_queue_button"),
        ) {
          Text("Replace Queue")
        }
        Button(
          onClick = {
            onConfirm(rawInput, false)
            onDismiss()
          },
          enabled = parsedPreview.isNotEmpty(),
          modifier = Modifier.weight(1f).height(48.dp).testTag("append_queue_button"),
        ) {
          Text("Append")
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SequenceGeneratorSheet(
  onDismiss: () -> Unit,
  onGenerate:
    (
      start: Long,
      count: Int,
      step: Long,
      padLength: Int,
      prefix: String,
      suffix: String,
      replaceExisting: Boolean,
    ) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var startInput by remember { mutableStateOf("1001") }
  var countInput by remember { mutableStateOf("20") }
  var stepInput by remember { mutableStateOf("1") }
  var padInput by remember { mutableStateOf("0") }
  var prefix by remember { mutableStateOf("") }
  var suffix by remember { mutableStateOf("") }

  val startValue = startInput.toLongOrNull() ?: 1L
  val countValue = (countInput.toIntOrNull() ?: 10).coerceIn(1, 500)
  val stepValue = stepInput.toLongOrNull() ?: 1L
  val padValue = (padInput.toIntOrNull() ?: 0).coerceIn(0, 12)

  val previewItems =
    remember(startValue, countValue, stepValue, padValue, prefix, suffix) {
      AutomationState.generateSequence(
          start = startValue,
          count = countValue.coerceAtMost(4),
          step = stepValue,
          padLength = padValue,
          prefix = prefix,
          suffix = suffix,
        )
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .navigationBarsPadding()
          .padding(bottom = 20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.AutoAwesome,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = stringResource(R.string.sequence_generator_title),
          style = MaterialTheme.typography.titleLarge,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OutlinedTextField(
          value = startInput,
          onValueChange = { startInput = it.filter { ch -> ch.isDigit() || ch == '-' } },
          label = { Text("Start") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("sequence_start_input"),
        )
        OutlinedTextField(
          value = countInput,
          onValueChange = { countInput = it.filter { ch -> ch.isDigit() } },
          label = { Text("Count (max 500)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("sequence_count_input"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OutlinedTextField(
          value = stepInput,
          onValueChange = { stepInput = it.filter { ch -> ch.isDigit() || ch == '-' } },
          label = { Text("Step") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("sequence_step_input"),
        )
        OutlinedTextField(
          value = padInput,
          onValueChange = { padInput = it.filter { ch -> ch.isDigit() } },
          label = { Text("Zero-pad digits") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("sequence_pad_input"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OutlinedTextField(
          value = prefix,
          onValueChange = { prefix = it },
          label = { Text("Prefix (optional)") },
          placeholder = { Text("ORD-") },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("sequence_prefix_input"),
        )
        OutlinedTextField(
          value = suffix,
          onValueChange = { suffix = it },
          label = { Text("Suffix (optional)") },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("sequence_suffix_input"),
        )
      }

      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(12.dp)) {
          Text(
            text = "Preview ($countValue items)",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(6.dp))
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            previewItems.forEach { sample ->
              Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(8.dp),
              ) {
                Text(
                  text = sample,
                  style = NumberItemStyle,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
              }
            }
            if (countValue > previewItems.size) {
              Text(
                text = "…",
                style = NumberItemStyle,
                modifier = Modifier.align(Alignment.CenterVertically),
              )
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OutlinedButton(
          onClick = {
            onGenerate(startValue, countValue, stepValue, padValue, prefix, suffix, true)
            onDismiss()
          },
          modifier = Modifier.weight(1f).height(48.dp).testTag("sequence_replace_button"),
        ) {
          Text("Replace Queue")
        }
        Button(
          onClick = {
            onGenerate(startValue, countValue, stepValue, padValue, prefix, suffix, false)
            onDismiss()
          },
          modifier = Modifier.weight(1f).height(48.dp).testTag("sequence_append_button"),
        ) {
          Text("Append")
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AutomationSettingsSheet(
  snapshot: AutomationSnapshot,
  onDismiss: () -> Unit,
  onSelectAutoAdvance: (Int) -> Unit,
  onToggleLoop: (Boolean) -> Unit,
  onToggleCollapsedOverlay: (Boolean) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val intervals = remember { listOf(0, 2, 3, 5, 10) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .navigationBarsPadding()
          .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(
        text = stringResource(R.string.automation_settings_title),
        style = MaterialTheme.typography.titleLarge,
      )

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Timer,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = "Auto-Advance Interval",
            style = MaterialTheme.typography.titleMedium,
          )
        }
        Text(
          text = "Automatically copy the next number on a timer after pressing Start.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          intervals.forEach { sec ->
            FilterChip(
              selected = snapshot.autoAdvanceSeconds == sec,
              onClick = { onSelectAutoAdvance(sec) },
              label = { Text(if (sec == 0) "Manual Tap" else "${sec}s") },
              modifier = Modifier.testTag("interval_chip_$sec"),
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f).padding(end = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Loop,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Column {
            Text("Loop Queue", style = MaterialTheme.typography.titleMedium)
            Text(
              "Wrap back to #1 after reaching the last number",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Switch(
          checked = snapshot.loopQueue,
          onCheckedChange = onToggleLoop,
          modifier = Modifier.testTag("loop_queue_switch"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f).padding(end = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.PictureInPictureAlt,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Column {
            Text("Compact Floating Pill", style = MaterialTheme.typography.titleMedium)
            Text(
              "Shrink the floating widget to a minimal Next pill",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Switch(
          checked = snapshot.isOverlayCollapsed,
          onCheckedChange = onToggleCollapsedOverlay,
          modifier = Modifier.testTag("compact_overlay_switch"),
        )
      }
    }
  }
}
