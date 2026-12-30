package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FolderPathHelper
import com.example.model.StorageStats
import com.example.util.ArabicUtils

@Composable
fun TextInputDialog(
  title: String,
  label: String,
  initialValue: String,
  confirmLabel: String,
  errorText: String? = null,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var text by remember(initialValue) { mutableStateOf(initialValue) }
  var localError by remember(errorText) { mutableStateOf(errorText) }
  val emptyError = stringResource(R.string.name_cannot_be_empty)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = text,
          onValueChange = {
            text = it
            localError = null
          },
          label = { Text(label) },
          singleLine = true,
          isError = localError != null,
          supportingText = localError?.let { msg -> { Text(msg) } },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("dialog_text_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (text.trim().isEmpty()) {
            localError = emptyError
          } else {
            onConfirm(text.trim())
          }
        },
        modifier = Modifier.testTag("dialog_confirm_button"),
      ) {
        Text(confirmLabel)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.cancel))
      }
    },
  )
}

@Composable
fun ConfirmActionDialog(
  title: String,
  message: String,
  confirmLabel: String,
  isDestructive: Boolean = true,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      if (isDestructive) {
        Icon(
          imageVector = Icons.Rounded.DeleteOutline,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
        )
      }
    },
    title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
    text = { Text(text = message, style = MaterialTheme.typography.bodyMedium) },
    confirmButton = {
      Button(
        onClick = onConfirm,
        colors =
          if (isDestructive) {
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            )
          } else {
            ButtonDefaults.buttonColors()
          },
        modifier = Modifier.testTag("confirm_dialog_button"),
      ) {
        Text(confirmLabel)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.cancel))
      }
    },
  )
}

@Composable
fun ChooseFolderDialog(
  folders: List<String>,
  currentFolder: String?,
  onDismiss: () -> Unit,
  onSelectFolder: (String?) -> Unit,
  titleText: String? = null,
  rootLabelText: String? = null,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = titleText ?: stringResource(R.string.choose_folder_title),
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        FolderPickRow(
          label = rootLabelText ?: stringResource(R.string.uncategorized_folder),
          selected = currentFolder == null,
          isAll = true,
          onClick = { onSelectFolder(null) },
        )
        if (folders.isNotEmpty()) {
          HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        }
        folders.forEach { folder ->
          FolderPickRow(
            label = FolderPathHelper.displayBreadcrumb(folder),
            selected = currentFolder == folder,
            isAll = false,
            onClick = { onSelectFolder(folder) },
          )
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.height(48.dp).testTag("choose_folder_close_button"),
      ) {
        Text(stringResource(R.string.close))
      }
    },
  )
}

@Composable
private fun FolderPickRow(
  label: String,
  selected: Boolean,
  isAll: Boolean,
  onClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = if (isAll) Icons.Outlined.FolderOpen else Icons.Outlined.Folder,
        contentDescription = null,
        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.width(12.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.weight(1f),
      )
      if (selected) {
        Icon(
          imageVector = Icons.Rounded.Check,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}

@Composable
fun AboutDialog(
  versionName: String,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(44.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.DocumentScanner,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.padding(10.dp),
          )
        }
        Column {
          Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
          )
          Text(
            text = stringResource(R.string.about_version, versionName),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = stringResource(R.string.about_description),
          style = MaterialTheme.typography.bodyMedium,
        )
        HorizontalDivider()
        Text(
          text = stringResource(R.string.about_font_credit),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      Button(onClick = onDismiss) {
        Text(stringResource(R.string.close))
      }
    },
  )
}

@Composable
fun StorageInfoDialog(
  stats: StorageStats,
  onDismiss: () -> Unit,
  onClearExportsRequest: () -> Unit,
) {
  val context = LocalContext.current
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = stringResource(R.string.storage_info),
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StatRow(
          label = stringResource(R.string.storage_documents_label),
          value = stats.documentCount.toString(),
        )
        StatRow(
          label = stringResource(R.string.storage_pages_label),
          value = stats.totalPages.toString(),
        )
        HorizontalDivider()
        StatRow(
          label = stringResource(R.string.storage_library_size_label),
          value = ArabicUtils.formatFileSize(context, stats.libraryBytes),
        )
        StatRow(
          label = stringResource(R.string.storage_exports_size_label),
          value = ArabicUtils.formatFileSize(context, stats.exportsBytes),
        )
        HorizontalDivider()
        StatRow(
          label = stringResource(R.string.storage_total_label),
          value = ArabicUtils.formatFileSize(context, stats.totalBytes),
          emphasize = true,
        )
        if (stats.exportsBytes > 0L) {
          Spacer(modifier = Modifier.height(6.dp))
          OutlinedButton(
            onClick = onClearExportsRequest,
            modifier = Modifier.fillMaxWidth().testTag("clear_exports_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.DeleteOutline,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.clear_exports_button))
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = onDismiss) {
        Text(stringResource(R.string.close))
      }
    },
  )
}

@Composable
private fun StatRow(
  label: String,
  value: String,
  emphasize: Boolean = false,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = if (emphasize) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
      color = if (emphasize) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = if (emphasize) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
      fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Medium,
      color = if (emphasize) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
    )
  }
}

@Composable
fun SpaceWarningDialog(
  freeBytes: Long,
  onDismiss: () -> Unit,
  onContinue: () -> Unit,
) {
  val freeMb = com.example.util.DeviceSpaceHelper.formatMb(freeBytes)
  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("space_warning_dialog"),
    title = { Text(text = stringResource(R.string.space_warning_title)) },
    text = { Text(text = stringResource(R.string.space_warning_message, freeMb)) },
    confirmButton = {
      Button(
        onClick = onContinue,
        modifier = Modifier.height(48.dp).testTag("space_warning_continue_button"),
      ) {
        Text(stringResource(R.string.space_warning_continue))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.height(48.dp).testTag("space_warning_cancel_button"),
      ) {
        Text(stringResource(R.string.cancel))
      }
    },
  )
}

