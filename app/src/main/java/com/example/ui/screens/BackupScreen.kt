package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.RestorePage
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BackupArchiveManager
import com.example.data.BackupPreviewSummary
import com.example.data.BackupRestoreMode
import com.example.ui.BackupUiState
import com.example.util.ArabicUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(
  backupState: BackupUiState,
  lastBackupEpochMs: Long,
  onBackClick: () -> Unit,
  onCreateBackupSubmit: (password: String) -> Unit,
  onPickRestoreFileClick: () -> Unit,
  onSubmitRestorePassword: (password: String) -> Unit,
  onDismissRestorePassword: () -> Unit,
  onApplyRestore: (BackupRestoreMode) -> Unit,
  onDismissPreview: () -> Unit,
  onCancelOperation: () -> Unit,
  onShareCreatedBackup: (filePath: String, displayName: String) -> Unit,
  onDismissError: () -> Unit,
) {
  val context = LocalContext.current
  var showCreatePasswordDialog by remember { mutableStateOf(false) }
  var showReplaceConfirmDialog by remember { mutableStateOf(false) }

  BackHandler {
    if (backupState.isRunning) {
      onCancelOperation()
    } else {
      onBackClick()
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(stringResource(R.string.backup_title)) },
        navigationIcon = {
          IconButton(
            onClick = {
              if (backupState.isRunning) onCancelOperation() else onBackClick()
            },
            modifier = Modifier.testTag("backup_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.navigate_back),
            )
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
          ),
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).testTag("backup_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Last backup status + local-only honest note
        item {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth().testTag("backup_status_card"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Shield,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text =
                    if (lastBackupEpochMs > 0L) {
                      stringResource(
                        R.string.backup_last_date_format,
                        ArabicUtils.formatArabicDateTime(lastBackupEpochMs),
                      )
                    } else {
                      stringResource(R.string.backup_never_created)
                    },
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.testTag("backup_last_date_text"),
                )
              }
              Text(
                text = stringResource(R.string.backup_local_only_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("backup_local_only_note"),
              )
            }
          }
        }

        // Running progress card
        if (backupState.isRunning) {
          item {
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth().testTag("backup_progress_card"),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Text(
                  text = backupState.statusText.ifBlank { stringResource(R.string.working_indicator) },
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                if (backupState.progress > 0f && backupState.progress < 1f) {
                  LinearProgressIndicator(
                    progress = { backupState.progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(8.dp).testTag("backup_progress_bar"),
                  )
                } else {
                  LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(8.dp).testTag("backup_progress_bar"),
                  )
                }
                OutlinedButton(
                  onClick = onCancelOperation,
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("backup_cancel_button"),
                ) {
                  Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(stringResource(R.string.cancel))
                }
              }
            }
          }
        }

        // Error card
        backupState.errorText?.let { err ->
          item {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
              modifier = Modifier.fillMaxWidth().testTag("backup_error_card"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.ErrorOutline,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                )
                Text(
                  text = err,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.weight(1f),
                )
                IconButton(
                  onClick = onDismissError,
                  modifier = Modifier.testTag("backup_dismiss_error_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.close),
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }
        }

        // Created backup result card
        backupState.lastCreatedFilePath?.let { path ->
          val displayName = backupState.lastCreatedDisplayName ?: "Ans scan backup.ansbak"
          item {
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth().testTag("backup_success_card"),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                  )
                  Text(
                    text = stringResource(R.string.backup_success_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
                Text(
                  text = displayName,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = ArabicUtils.formatFileSize(context, backupState.lastCreatedSizeBytes),
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.primary,
                  fontWeight = FontWeight.SemiBold,
                )
                if (backupState.savedToPublicDownloads) {
                  Text(
                    text = stringResource(R.string.backup_saved_downloads),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Button(
                  onClick = { onShareCreatedBackup(path, displayName) },
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("backup_share_button"),
                ) {
                  Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(stringResource(R.string.backup_share_button))
                }
              }
            }
          }
        }

        // Restore Preview Card (shown after decrypting & verifying archive, before applying)
        backupState.previewSummary?.let { summary ->
          item {
            BackupPreviewCard(
              summary = summary,
              enabled = !backupState.isRunning,
              onMergeClick = { onApplyRestore(BackupRestoreMode.MERGE) },
              onReplaceClick = { showReplaceConfirmDialog = true },
              onDismissClick = onDismissPreview,
            )
          }
        }

        // Create backup card
        item {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
            modifier = Modifier.fillMaxWidth().testTag("backup_create_card"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Backup,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = stringResource(R.string.backup_create_title),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
              Text(
                text = stringResource(R.string.backup_create_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Button(
                onClick = { showCreatePasswordDialog = true },
                enabled = !backupState.isRunning,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("backup_create_button"),
              ) {
                Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.backup_create_button))
              }
            }
          }
        }

        // Restore from backup card
        item {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
            modifier = Modifier.fillMaxWidth().testTag("backup_restore_card"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.RestorePage,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = stringResource(R.string.backup_restore_title),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
              Text(
                text = stringResource(R.string.backup_restore_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              OutlinedButton(
                onClick = onPickRestoreFileClick,
                enabled = !backupState.isRunning,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("backup_restore_button"),
              ) {
                Icon(Icons.Outlined.RestorePage, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.backup_restore_button))
              }
            }
          }
        }
      }
    }
  }

  if (showCreatePasswordDialog) {
    BackupSetPasswordDialog(
      onDismiss = { showCreatePasswordDialog = false },
      onConfirm = { pw ->
        showCreatePasswordDialog = false
        onCreateBackupSubmit(pw)
      },
    )
  }

  if (backupState.pendingRestoreUri != null && !backupState.isRunning && backupState.previewSummary == null) {
    BackupEnterPasswordDialog(
      errorText = backupState.restorePasswordError,
      onDismiss = onDismissRestorePassword,
      onConfirm = onSubmitRestorePassword,
    )
  }

  if (showReplaceConfirmDialog) {
    AlertDialog(
      onDismissRequest = { showReplaceConfirmDialog = false },
      icon = {
        Icon(
          imageVector = Icons.Outlined.DeleteForever,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
        )
      },
      title = {
        Text(
          text = stringResource(R.string.backup_replace_confirm_title),
          style = MaterialTheme.typography.titleLarge,
        )
      },
      text = {
        Text(
          text = stringResource(R.string.backup_replace_confirm_message),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showReplaceConfirmDialog = false
            onApplyRestore(BackupRestoreMode.REPLACE_ALL)
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
          modifier = Modifier.testTag("backup_replace_confirm_button"),
        ) {
          Text(stringResource(R.string.backup_replace_confirm_button))
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showReplaceConfirmDialog = false },
          modifier = Modifier.testTag("backup_replace_cancel_button"),
        ) {
          Text(stringResource(R.string.cancel))
        }
      },
    )
  }
}

@Composable
private fun BackupPreviewCard(
  summary: BackupPreviewSummary,
  enabled: Boolean,
  onMergeClick: () -> Unit,
  onReplaceClick: () -> Unit,
  onDismissClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
    modifier = Modifier.fillMaxWidth().testTag("backup_preview_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = stringResource(R.string.backup_preview_title),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        IconButton(
          onClick = onDismissClick,
          enabled = enabled,
          modifier = Modifier.testTag("backup_preview_close_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.close),
          )
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
      PreviewStatRow(
        label = stringResource(R.string.backup_preview_date_label),
        value = ArabicUtils.formatArabicDateTime(summary.createdAtEpochMs),
      )
      PreviewStatRow(
        label = stringResource(R.string.backup_preview_docs_label),
        value = summary.documentCount.toString(),
      )
      PreviewStatRow(
        label = stringResource(R.string.backup_preview_pages_label),
        value = summary.pageCount.toString(),
      )
      if (summary.trashCount > 0) {
        PreviewStatRow(
          label = stringResource(R.string.backup_preview_trash_label),
          value = summary.trashCount.toString(),
        )
      }
      if (summary.signaturesCount > 0) {
        PreviewStatRow(
          label = stringResource(R.string.backup_preview_signatures_label),
          value = summary.signaturesCount.toString(),
        )
      }
      if (summary.dictTermCount > 0) {
        PreviewStatRow(
          label = stringResource(R.string.backup_preview_dict_label),
          value = summary.dictTermCount.toString(),
        )
      }
      Spacer(modifier = Modifier.height(4.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        FilledTonalButton(
          onClick = onMergeClick,
          enabled = enabled,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).height(48.dp).testTag("backup_restore_merge_button"),
        ) {
          Text(stringResource(R.string.backup_restore_merge_button), maxLines = 1)
        }
        OutlinedButton(
          onClick = onReplaceClick,
          enabled = enabled,
          colors =
            ButtonDefaults.outlinedButtonColors(
              contentColor = MaterialTheme.colorScheme.error,
            ),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).height(48.dp).testTag("backup_restore_replace_button"),
        ) {
          Text(stringResource(R.string.backup_restore_replace_button), maxLines = 1)
        }
      }
    }
  }
}

@Composable
private fun PreviewStatRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

@Composable
private fun BackupSetPasswordDialog(
  onDismiss: () -> Unit,
  onConfirm: (password: String) -> Unit,
) {
  var password by remember { mutableStateOf("") }
  var confirmPassword by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }
  var showConfirm by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  val minLenError = stringResource(R.string.backup_password_min_length_error)
  val mismatchError = stringResource(R.string.backup_password_mismatch_error)

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Outlined.Lock,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = {
      Text(
        text = stringResource(R.string.backup_password_dialog_title),
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = password,
          onValueChange = {
            password = it
            errorText = null
          },
          label = { Text(stringResource(R.string.lock_password_label)) },
          singleLine = true,
          visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          trailingIcon = {
            IconButton(
              onClick = { showPassword = !showPassword },
              modifier = Modifier.testTag("backup_create_toggle_pw1"),
            ) {
              Icon(
                imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                contentDescription =
                  stringResource(
                    if (showPassword) R.string.lock_hide_password else R.string.lock_show_password
                  ),
              )
            }
          },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("backup_create_password_input"),
        )
        OutlinedTextField(
          value = confirmPassword,
          onValueChange = {
            confirmPassword = it
            errorText = null
          },
          label = { Text(stringResource(R.string.lock_confirm_password_label)) },
          singleLine = true,
          visualTransformation = if (showConfirm) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          trailingIcon = {
            IconButton(
              onClick = { showConfirm = !showConfirm },
              modifier = Modifier.testTag("backup_create_toggle_pw2"),
            ) {
              Icon(
                imageVector = if (showConfirm) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                contentDescription =
                  stringResource(
                    if (showConfirm) R.string.lock_hide_password else R.string.lock_show_password
                  ),
              )
            }
          },
          isError = errorText != null,
          supportingText = errorText?.let { msg -> { Text(msg) } },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("backup_create_confirm_input"),
        )
        Text(
          text = stringResource(R.string.backup_password_never_stored_note),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          when {
            password.length < BackupArchiveManager.MIN_PASSWORD_LENGTH -> errorText = minLenError
            password != confirmPassword -> errorText = mismatchError
            else -> onConfirm(password)
          }
        },
        modifier = Modifier.testTag("backup_create_password_confirm_button"),
      ) {
        Text(stringResource(R.string.backup_create_button))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("backup_create_password_cancel_button"),
      ) {
        Text(stringResource(R.string.cancel))
      }
    },
  )
}

@Composable
private fun BackupEnterPasswordDialog(
  errorText: String?,
  onDismiss: () -> Unit,
  onConfirm: (password: String) -> Unit,
) {
  var password by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Outlined.RestorePage,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = {
      Text(
        text = stringResource(R.string.backup_restore_password_title),
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = stringResource(R.string.backup_restore_password_hint),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = password,
          onValueChange = { password = it },
          label = { Text(stringResource(R.string.lock_password_label)) },
          singleLine = true,
          visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          trailingIcon = {
            IconButton(
              onClick = { showPassword = !showPassword },
              modifier = Modifier.testTag("backup_restore_toggle_pw"),
            ) {
              Icon(
                imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                contentDescription =
                  stringResource(
                    if (showPassword) R.string.lock_hide_password else R.string.lock_show_password
                  ),
              )
            }
          },
          isError = errorText != null,
          supportingText = errorText?.let { msg -> { Text(msg, color = MaterialTheme.colorScheme.error) } },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("backup_restore_password_input"),
        )
      }
    },
    confirmButton = {
      Button(
        enabled = password.isNotEmpty(),
        onClick = { onConfirm(password) },
        modifier = Modifier.testTag("backup_restore_password_confirm_button"),
      ) {
        Text(stringResource(R.string.backup_restore_unlock_button))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("backup_restore_password_cancel_button"),
      ) {
        Text(stringResource(R.string.cancel))
      }
    },
  )
}
