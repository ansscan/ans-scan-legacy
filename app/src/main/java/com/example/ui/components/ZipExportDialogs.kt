package com.example.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ZipExportProgressState
import com.example.model.ZipExportResult
import com.example.util.ArabicUtils

@Composable
fun ZipProgressDialog(
  progress: ZipExportProgressState,
  onContinueInBackground: () -> Unit = {},
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (!progress.isRunning) return

  val progressFraction =
    if (progress.totalDocs > 0) {
      (progress.currentDoc.toFloat() / progress.totalDocs.toFloat()).coerceIn(0f, 1f)
    } else 0f

  AlertDialog(
    onDismissRequest = { /* Modal during export */ },
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Outlined.FolderZip,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = stringResource(R.string.export_zip_progress_title),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
      }
    },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        LinearProgressIndicator(
          progress = { progressFraction },
          modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
          color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
          text =
            stringResource(
              R.string.export_zip_progress_doc,
              progress.currentDoc,
              progress.totalDocs,
              progress.currentDocName,
            ),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = onContinueInBackground,
        modifier = Modifier.height(48.dp).testTag("zip_progress_background_button"),
      ) {
        Text(text = stringResource(R.string.bg_continue_in_background))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onCancel,
        modifier = Modifier.height(48.dp).testTag("zip_progress_cancel_button"),
      ) {
        Text(text = stringResource(R.string.cancel))
      }
    },
    modifier = modifier.testTag("zip_progress_dialog"),
  )
}

@Composable
fun ZipResultDialog(
  result: ZipExportResult,
  onShare: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val formattedSize = ArabicUtils.formatFileSize(context, result.fileSizeBytes)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
          modifier = Modifier.size(36.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Outlined.CheckCircle,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(22.dp),
            )
          }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = stringResource(R.string.export_zip_result_title),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
      }
    },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        Text(
          text =
            stringResource(
              if (result.savedToDownloads) R.string.export_zip_saved_downloads
              else R.string.export_zip_result_desc
            ),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))

        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            Text(
              text = "${result.displayName}.zip",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = stringResource(R.string.export_zip_result_stats, formattedSize, result.docCount),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }

        if (result.skippedLockedCount > 0) {
          Spacer(modifier = Modifier.height(10.dp))
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text =
                  stringResource(
                    R.string.export_zip_skipped_locked_note,
                    result.skippedLockedCount,
                  ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onShare,
        modifier = Modifier.height(48.dp).testTag("zip_result_share_button"),
      ) {
        Icon(
          imageVector = Icons.Outlined.Share,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = stringResource(R.string.export_zip_share_button))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.height(48.dp).testTag("zip_result_done_button"),
      ) {
        Text(text = stringResource(R.string.done_action))
      }
    },
    modifier = modifier.testTag("zip_result_dialog"),
  )
}

@Composable
fun ZipLockedSkipDialog(
  lockedCount: Int,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Outlined.Lock,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
          modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = stringResource(R.string.export_zip_locked_title),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
      }
    },
    text = {
      Text(
        text = stringResource(R.string.export_zip_locked_message, lockedCount),
        style = MaterialTheme.typography.bodyMedium,
      )
    },
    confirmButton = {
      Button(
        onClick = onConfirm,
        modifier = Modifier.height(48.dp).testTag("zip_locked_confirm_button"),
      ) {
        Text(text = stringResource(R.string.export_zip_skip_locked))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.height(48.dp).testTag("zip_locked_cancel_button"),
      ) {
        Text(text = stringResource(R.string.cancel))
      }
    },
    modifier = modifier.testTag("zip_locked_skip_dialog"),
  )
}
