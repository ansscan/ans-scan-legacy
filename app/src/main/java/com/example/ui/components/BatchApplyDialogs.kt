package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BgJobProgress
import com.example.data.PdfSizeCompressor
import com.example.model.BatchApplyCategory
import com.example.model.BatchApplyOperation
import com.example.model.BatchApplyProgressState
import com.example.model.BatchApplyResult
import com.example.model.BatchRotateDirection
import com.example.model.ScanFilter
import com.example.util.ArabicUtils
import kotlin.math.roundToLong

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BatchApplyOptionsDialog(
  selectedCount: Int,
  onDismiss: () -> Unit,
  onStartOperation: (BatchApplyOperation) -> Unit,
) {
  var category by remember { mutableStateOf(BatchApplyCategory.FILTER) }
  var chosenFilter by remember { mutableStateOf(ScanFilter.ENHANCE) }
  var chosenRotate by remember { mutableStateOf(BatchRotateDirection.RIGHT_90) }
  val presetsMb = listOf(1f, 2f, 5f, 10f)
  var selectedPresetIdx by remember { mutableIntStateOf(1) }
  var customMbText by remember { mutableStateOf("") }
  var validationError by remember { mutableStateOf<String?>(null) }
  val invalidTargetMsg = stringResource(R.string.compress_size_invalid_target)

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Outlined.Tune,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = {
      Text(
        text = stringResource(R.string.batch_apply_dialog_title, selectedCount),
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          BatchApplyCategory.entries.forEach { cat ->
            FilterChip(
              selected = category == cat,
              onClick = {
                category = cat
                validationError = null
              },
              label = { Text(stringResource(cat.labelRes), maxLines = 1) },
              modifier =
                Modifier.weight(1f)
                  .height(48.dp)
                  .testTag("batch_apply_cat_${cat.name.lowercase()}"),
            )
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        when (category) {
          BatchApplyCategory.FILTER -> {
            Text(
              text = stringResource(R.string.batch_apply_pick_filter_label),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ScanFilter.entries.forEach { filter ->
                FilterChip(
                  selected = chosenFilter == filter,
                  onClick = { chosenFilter = filter },
                  label = { Text(stringResource(filter.labelRes), maxLines = 1) },
                  modifier =
                    Modifier.height(48.dp)
                      .testTag("batch_apply_filter_${filter.name.lowercase()}"),
                )
              }
            }
          }

          BatchApplyCategory.ROTATE -> {
            Text(
              text = stringResource(R.string.batch_apply_pick_rotate_label),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              BatchRotateDirection.entries.forEach { dir ->
                FilterChip(
                  selected = chosenRotate == dir,
                  onClick = { chosenRotate = dir },
                  label = { Text(stringResource(dir.labelRes), maxLines = 1) },
                  modifier =
                    Modifier.height(48.dp)
                      .testTag("batch_apply_rotate_${dir.name.lowercase()}"),
                )
              }
            }
          }

          BatchApplyCategory.COMPRESS -> {
            Text(
              text = stringResource(R.string.compress_size_presets_label),
              style = MaterialTheme.typography.labelLarge,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              val labels =
                listOf(
                  R.string.compress_size_preset_1,
                  R.string.compress_size_preset_2,
                  R.string.compress_size_preset_5,
                  R.string.compress_size_preset_10,
                )
              labels.forEachIndexed { idx, resId ->
                FilterChip(
                  selected = customMbText.isBlank() && selectedPresetIdx == idx,
                  onClick = {
                    selectedPresetIdx = idx
                    customMbText = ""
                    validationError = null
                  },
                  label = { Text(stringResource(resId), maxLines = 1) },
                  modifier =
                    Modifier.weight(1f)
                      .height(48.dp)
                      .testTag("batch_apply_compress_preset_${presetsMb[idx].toInt()}"),
                )
              }
            }
            OutlinedTextField(
              value = customMbText,
              onValueChange = {
                customMbText = it
                validationError = null
              },
              label = { Text(stringResource(R.string.compress_size_custom_label)) },
              placeholder = { Text(stringResource(R.string.compress_size_custom_hint)) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              isError = validationError != null,
              supportingText = validationError?.let { msg -> { Text(msg) } },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().testTag("batch_apply_custom_mb_input"),
            )
            Text(
              text = stringResource(R.string.batch_apply_compress_note),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          when (category) {
            BatchApplyCategory.FILTER -> onStartOperation(BatchApplyOperation.ApplyFilter(chosenFilter))
            BatchApplyCategory.ROTATE -> onStartOperation(BatchApplyOperation.RotatePages(chosenRotate))
            BatchApplyCategory.COMPRESS -> {
              val targetMb =
                if (customMbText.isNotBlank()) {
                  ArabicUtils.normalizeDigits(customMbText)
                    .replace('٫', '.')
                    .replace(',', '.')
                    .trim()
                    .toDoubleOrNull()
                } else {
                  presetsMb[selectedPresetIdx].toDouble()
                }
              if (targetMb == null || targetMb < 0.1 || targetMb > 250.0) {
                validationError = invalidTargetMsg
              } else {
                val bytes = (targetMb * 1024.0 * 1024.0).roundToLong().coerceAtLeast(100_000L)
                onStartOperation(BatchApplyOperation.CompressToSize(bytes))
              }
            }
          }
        },
        modifier = Modifier.height(48.dp).testTag("batch_apply_start_button"),
      ) {
        Text(stringResource(R.string.batch_apply_start_button))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.height(48.dp).testTag("batch_apply_cancel_button"),
      ) {
        Text(stringResource(R.string.cancel))
      }
    },
    modifier = Modifier.testTag("batch_apply_options_dialog"),
  )
}

@Composable
fun BatchApplyProgressDialog(
  progress: BatchApplyProgressState,
  onContinueInBackground: () -> Unit,
  onCancel: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = {},
    title = { Text(stringResource(R.string.batch_apply_progress_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (progress.currentDocName.isNotBlank()) {
          Text(
            text = progress.currentDocName,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Text(
          text =
            stringResource(
              R.string.batch_apply_progress_count,
              progress.doneCount.coerceAtMost(progress.totalCount),
              progress.totalCount.coerceAtLeast(1),
            ),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val frac =
          (progress.doneCount.toFloat() / progress.totalCount.coerceAtLeast(1).toFloat())
            .coerceIn(0.04f, 1f)
        LinearProgressIndicator(
          progress = { frac },
          modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp)),
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = onContinueInBackground,
        modifier = Modifier.height(48.dp).testTag("batch_apply_background_button"),
      ) {
        Text(stringResource(R.string.bg_continue_in_background))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onCancel,
        modifier = Modifier.height(48.dp).testTag("batch_apply_progress_cancel_button"),
      ) {
        Text(stringResource(R.string.cancel))
      }
    },
    modifier = Modifier.testTag("batch_apply_progress_dialog"),
  )
}

@Composable
fun BatchApplyResultDialog(
  result: BatchApplyResult,
  onSaveAllToDownloads: () -> Unit,
  onShareAll: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val allSucceeded = result.failures.isEmpty()

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = if (allSucceeded) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
        contentDescription = null,
        tint = if (allSucceeded) MaterialTheme.colorScheme.primary else Color(0xFFFBBF24),
      )
    },
    title = { Text(stringResource(R.string.batch_apply_result_title)) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text =
            stringResource(
              R.string.batch_apply_summary_headline,
              result.successCount,
              result.totalCount,
            ),
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          color =
            if (allSucceeded) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.testTag("batch_apply_summary_headline"),
        )
        Text(
          text = result.operationLabel,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (allSucceeded) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = stringResource(R.string.batch_apply_all_succeeded),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(12.dp),
            )
          }
        } else {
          Text(
            text = stringResource(R.string.batch_apply_failures_header, result.failures.size),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.error,
          )
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            result.failures.forEach { failure ->
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth().testTag("batch_apply_failure_${failure.docId}"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.Top,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp),
                  )
                  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                      text = failure.docName,
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.SemiBold,
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = failure.reason,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }

        if (result.outputFiles.isNotEmpty()) {
          val totalSize = result.outputFiles.sumOf { it.sizeBytes }
          Text(
            text = PdfSizeCompressor.formatSizeLabel(context, totalSize),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          if (result.savedToDownloadsCount > 0) {
            Text(
              text =
                stringResource(
                  R.string.batch_apply_saved_downloads_count,
                  result.savedToDownloadsCount,
                  result.outputFiles.size,
                ),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = onShareAll,
              modifier = Modifier.weight(1f).height(48.dp).testTag("batch_apply_share_all_button"),
            ) {
              Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text(stringResource(R.string.batch_apply_share_all), maxLines = 1)
            }
            OutlinedButton(
              onClick = onSaveAllToDownloads,
              enabled = result.savedToDownloadsCount == 0,
              modifier =
                Modifier.weight(1f)
                  .height(48.dp)
                  .testTag("batch_apply_save_all_button"),
            ) {
              Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text(
                stringResource(R.string.batch_apply_save_all_downloads),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.height(48.dp).testTag("batch_apply_result_close_button"),
      ) {
        Text(stringResource(R.string.close))
      }
    },
    modifier = Modifier.testTag("batch_apply_result_dialog"),
  )
}

@Composable
fun BackgroundJobBanner(
  progress: BgJobProgress,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
    modifier = modifier.fillMaxWidth().testTag("background_job_banner"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = progress.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = progress.detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        TextButton(
          onClick = onCancel,
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
          modifier = Modifier.height(48.dp).testTag("background_job_cancel_button"),
        ) {
          Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text(stringResource(R.string.bg_running_banner_cancel))
        }
      }
      if (!progress.indeterminate && progress.total > 0) {
        LinearProgressIndicator(
          progress = { (progress.current.toFloat() / progress.total.toFloat()).coerceIn(0f, 1f) },
          modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)),
        )
      } else {
        LinearProgressIndicator(
          modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)),
        )
      }
    }
  }
}
