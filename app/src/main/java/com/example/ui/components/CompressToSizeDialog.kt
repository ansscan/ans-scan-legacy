package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PdfSizeCompressor
import com.example.model.CompressPdfProgressState
import com.example.model.CompressPdfResult
import com.example.model.ScannedDocument
import com.example.util.ArabicUtils
import kotlin.math.roundToLong

@Composable
fun CompressTargetSizeDialog(
  document: ScannedDocument,
  onDismiss: () -> Unit,
  onStartCompress: (targetBytes: Long) -> Unit,
  defaultTargetBytes: Long? = null,
) {
  val presetsMb = listOf(1f, 2f, 5f, 10f)
  val initialPreset =
    remember(defaultTargetBytes) {
      if (defaultTargetBytes == null || defaultTargetBytes <= 0L) 1
      else {
        val mb = defaultTargetBytes.toDouble() / (1024.0 * 1024.0)
        val idx = presetsMb.indexOfFirst { kotlin.math.abs(it - mb) < 0.05 }
        if (idx >= 0) idx else 1
      }
    }
  val initialCustom =
    remember(defaultTargetBytes) {
      if (defaultTargetBytes == null || defaultTargetBytes <= 0L) ""
      else {
        val mb = defaultTargetBytes.toDouble() / (1024.0 * 1024.0)
        if (presetsMb.any { kotlin.math.abs(it - mb) < 0.05 }) ""
        else String.format(java.util.Locale.US, "%.1f", mb)
      }
    }
  var selectedPresetIdx by remember(defaultTargetBytes) { mutableIntStateOf(initialPreset) }
  var customText by remember(defaultTargetBytes) { mutableStateOf(initialCustom) }
  var validationError by remember { mutableStateOf<String?>(null) }
  val invalidMsg = stringResource(R.string.compress_size_invalid_target)

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Outlined.Compress,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = { Text(stringResource(R.string.compress_size_dialog_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = document.name,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = stringResource(R.string.compress_size_presets_label),
          style = MaterialTheme.typography.labelLarge,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          val labels = listOf(
            R.string.compress_size_preset_1,
            R.string.compress_size_preset_2,
            R.string.compress_size_preset_5,
            R.string.compress_size_preset_10,
          )
          labels.forEachIndexed { idx, resId ->
            FilterChip(
              selected = customText.isBlank() && selectedPresetIdx == idx,
              onClick = {
                selectedPresetIdx = idx
                customText = ""
                validationError = null
              },
              label = { Text(stringResource(resId), maxLines = 1) },
              modifier = Modifier.weight(1f).height(48.dp).testTag("compress_preset_${presetsMb[idx].toInt()}"),
            )
          }
        }
        OutlinedTextField(
          value = customText,
          onValueChange = {
            customText = it
            validationError = null
          },
          label = { Text(stringResource(R.string.compress_size_custom_label)) },
          placeholder = { Text(stringResource(R.string.compress_size_custom_hint)) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          isError = validationError != null,
          supportingText = validationError?.let { msg -> { Text(msg) } },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("compress_custom_mb_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val targetMb =
            if (customText.isNotBlank()) {
              ArabicUtils.normalizeDigits(customText)
                .replace('٫', '.')
                .replace(',', '.')
                .trim()
                .toDoubleOrNull()
            } else {
              presetsMb[selectedPresetIdx].toDouble()
            }
          if (targetMb == null || targetMb < 0.1 || targetMb > 250.0) {
            validationError = invalidMsg
          } else {
            val bytes = (targetMb * 1024.0 * 1024.0).roundToLong().coerceAtLeast(100_000L)
            onStartCompress(bytes)
          }
        },
        modifier = Modifier.height(48.dp).testTag("compress_start_button"),
      ) {
        Text(stringResource(R.string.compress_size_start_button))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.height(48.dp).testTag("compress_cancel_button"),
      ) {
        Text(stringResource(R.string.cancel))
      }
    },
    modifier = Modifier.testTag("compress_target_dialog"),
  )
}

@Composable
fun CompressProgressDialog(
  progress: CompressPdfProgressState,
  onContinueInBackground: () -> Unit = {},
  onCancel: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = {},
    title = { Text(stringResource(R.string.compress_size_progress_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text =
            stringResource(
              R.string.compress_size_progress_pass,
              progress.pass.coerceAtLeast(1),
              progress.maxPasses.coerceAtLeast(1),
              progress.currentPage.coerceAtLeast(1),
              progress.totalPages.coerceAtLeast(1),
            ),
          style = MaterialTheme.typography.bodyMedium,
        )
        val frac =
          ((progress.pass - 1).coerceAtLeast(0).toFloat() +
            progress.currentPage.toFloat() / progress.totalPages.coerceAtLeast(1).toFloat()) /
            progress.maxPasses.coerceAtLeast(1).toFloat()
        LinearProgressIndicator(
          progress = { frac.coerceIn(0.05f, 1f) },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = onContinueInBackground,
        modifier = Modifier.height(48.dp).testTag("compress_progress_background_button"),
      ) {
        Text(stringResource(R.string.bg_continue_in_background))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onCancel,
        modifier = Modifier.height(48.dp).testTag("compress_progress_cancel_button"),
      ) {
        Text(stringResource(R.string.cancel))
      }
    },
    modifier = Modifier.testTag("compress_progress_dialog"),
  )
}

@Composable
fun CompressResultDialog(
  result: CompressPdfResult,
  onSaveToDownloads: () -> Unit,
  onShare: () -> Unit,
  onDismiss: () -> Unit,
  onDiscardSmallest: () -> Unit,
) {
  val context = LocalContext.current
  val targetLabel = remember(result.targetBytes) { PdfSizeCompressor.formatSizeLabel(context, result.targetBytes) }
  val actualLabel = remember(result.actualBytes) { PdfSizeCompressor.formatSizeLabel(context, result.actualBytes) }

  AlertDialog(
    onDismissRequest = { if (result.reachedTarget) onDismiss() else onDiscardSmallest() },
    icon = {
      Icon(
        imageVector = if (result.reachedTarget) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
        contentDescription = null,
        tint = if (result.reachedTarget) MaterialTheme.colorScheme.primary else Color(0xFFFBBF24),
      )
    },
    title = {
      Text(
        text =
          stringResource(
            if (result.reachedTarget) R.string.compress_size_success_title
            else R.string.compress_size_unreachable_title
          )
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = result.displayName,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text =
            if (result.reachedTarget) {
              stringResource(
                R.string.compress_size_success_summary,
                targetLabel,
                actualLabel,
                result.pageCount,
              )
            } else {
              stringResource(
                R.string.compress_size_unreachable_summary,
                targetLabel,
                result.pageCount,
                actualLabel,
              )
            },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (result.savedToDownloads) {
          Text(
            text = stringResource(R.string.compress_size_saved_downloads, actualLabel),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        Spacer(Modifier.height(2.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = onShare,
            modifier = Modifier.weight(1f).height(48.dp).testTag("compress_result_share_button"),
          ) {
            Text(
              text =
                stringResource(
                  if (result.reachedTarget) R.string.share
                  else R.string.compress_size_share_smallest_button
                ),
              maxLines = 1,
            )
          }
          OutlinedButton(
            onClick = onSaveToDownloads,
            enabled = !result.savedToDownloads,
            modifier = Modifier.weight(1f).height(48.dp).testTag("compress_result_save_button"),
          ) {
            Text(
              text =
                if (result.reachedTarget) stringResource(R.string.save_to_downloads)
                else stringResource(R.string.compress_size_save_smallest_button, actualLabel),
              maxLines = 1,
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = { if (result.reachedTarget) onDismiss() else onDiscardSmallest() },
        modifier = Modifier.height(48.dp).testTag("compress_result_close_button"),
      ) {
        Text(
          stringResource(
            if (result.reachedTarget) R.string.close
            else R.string.compress_size_discard_button
          )
        )
      }
    },
    modifier = Modifier.testTag("compress_result_dialog"),
  )
}
