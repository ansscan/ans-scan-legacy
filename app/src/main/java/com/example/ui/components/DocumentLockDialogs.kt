package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DocumentLockHelper
import kotlinx.coroutines.delay

@Composable
fun SetDocumentLockDialog(
  title: String,
  isBusy: Boolean,
  onDismiss: () -> Unit,
  onConfirm: (password: String) -> Unit,
) {
  var password by remember { mutableStateOf("") }
  var confirmPassword by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }
  var showConfirm by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  val minLenError = stringResource(R.string.lock_min_length_error)
  val mismatchError = stringResource(R.string.lock_mismatch_error)

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    icon = {
      Icon(
        imageVector = Icons.Outlined.Lock,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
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
          enabled = !isBusy,
          visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          trailingIcon = {
            IconButton(
              onClick = { showPassword = !showPassword },
              modifier = Modifier.testTag("lock_toggle_password_visibility"),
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
          modifier = Modifier.fillMaxWidth().testTag("lock_password_input"),
        )

        OutlinedTextField(
          value = confirmPassword,
          onValueChange = {
            confirmPassword = it
            errorText = null
          },
          label = { Text(stringResource(R.string.lock_confirm_password_label)) },
          singleLine = true,
          enabled = !isBusy,
          visualTransformation = if (showConfirm) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          trailingIcon = {
            IconButton(
              onClick = { showConfirm = !showConfirm },
              modifier = Modifier.testTag("lock_toggle_confirm_visibility"),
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
          modifier = Modifier.fillMaxWidth().testTag("lock_confirm_password_input"),
        )

        Text(
          text = stringResource(R.string.lock_honest_note),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.testTag("lock_honest_note_text"),
        )
      }
    },
    confirmButton = {
      Button(
        enabled = !isBusy,
        onClick = {
          when {
            password.length < DocumentLockHelper.MIN_PASSWORD_LENGTH -> errorText = minLenError
            password != confirmPassword -> errorText = mismatchError
            else -> onConfirm(password)
          }
        },
        modifier = Modifier.testTag("lock_confirm_button"),
      ) {
        if (isBusy) {
          CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.onPrimary,
          )
          Spacer(modifier = Modifier.width(8.dp))
        }
        Text(stringResource(R.string.lock_confirm_button))
      }
    },
    dismissButton = {
      TextButton(
        enabled = !isBusy,
        onClick = onDismiss,
        modifier = Modifier.testTag("lock_cancel_button"),
      ) {
        Text(stringResource(R.string.cancel))
      }
    },
  )
}

@Composable
fun PasswordVerifyDialog(
  title: String,
  subtitle: String? = null,
  confirmLabel: String,
  isRemoveMode: Boolean,
  isBusy: Boolean,
  errorText: String?,
  failedAttempts: Int,
  lockoutUntilEpochMs: Long,
  onClearError: () -> Unit,
  onSubmit: (password: String) -> Unit,
  onForgotPasswordClick: () -> Unit,
  onDismiss: () -> Unit,
  showBiometricButton: Boolean = false,
  onBiometricClick: (() -> Unit)? = null,
) {
  var password by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }
  var nowMs by remember(lockoutUntilEpochMs) { mutableLongStateOf(System.currentTimeMillis()) }

  val remainingSeconds = ((lockoutUntilEpochMs - nowMs + 999L) / 1000L).coerceAtLeast(0L)
  val isLockedOut = remainingSeconds > 0L

  LaunchedEffect(lockoutUntilEpochMs) {
    while (System.currentTimeMillis() < lockoutUntilEpochMs) {
      nowMs = System.currentTimeMillis()
      delay(250L)
    }
    nowMs = System.currentTimeMillis()
  }

  // Clear password field after a wrong attempt finishes so typing again is effortless
  LaunchedEffect(failedAttempts) {
    if (failedAttempts > 0) {
      password = ""
    }
  }

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    icon = {
      Icon(
        imageVector = if (isRemoveMode) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!subtitle.isNullOrBlank()) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        if (showBiometricButton && onBiometricClick != null && !isRemoveMode && !isLockedOut) {
          FilledTonalButton(
            onClick = onBiometricClick,
            enabled = !isBusy,
            shape = RoundedCornerShape(14.dp),
            modifier =
              Modifier.fillMaxWidth()
                .height(48.dp)
                .testTag("verify_biometric_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Fingerprint,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.biometric_unlock_button))
          }
          Spacer(modifier = Modifier.height(4.dp))
        }

        OutlinedTextField(
          value = password,
          onValueChange = {
            password = it
            if (errorText != null) onClearError()
          },
          label = { Text(stringResource(R.string.lock_password_label)) },
          singleLine = true,
          enabled = !isBusy && !isLockedOut,
          visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          trailingIcon = {
            IconButton(
              onClick = { showPassword = !showPassword },
              enabled = !isLockedOut,
              modifier = Modifier.testTag("verify_toggle_password_visibility"),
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
          isError = errorText != null || isLockedOut,
          supportingText = {
            when {
              isLockedOut -> {
                Text(
                  text = stringResource(R.string.unlock_lockout_message, remainingSeconds.toInt()),
                  color = MaterialTheme.colorScheme.error,
                )
              }
              errorText != null -> {
                val left = (DocumentLockHelper.MAX_FAILED_ATTEMPTS - failedAttempts).coerceAtLeast(0)
                Column {
                  Text(text = errorText, color = MaterialTheme.colorScheme.error)
                  if (left > 0 && failedAttempts > 0) {
                    Text(
                      text = stringResource(
                        R.string.unlock_attempts_remaining,
                        left,
                        DocumentLockHelper.MAX_FAILED_ATTEMPTS,
                      ),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("verify_password_input"),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Start,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(
            onClick = onForgotPasswordClick,
            enabled = !isBusy,
            modifier = Modifier.height(48.dp).testTag("forgot_password_button"),
          ) {
            Text(
              text = stringResource(R.string.forgot_password_action),
              style = MaterialTheme.typography.labelMedium,
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        enabled = !isBusy && !isLockedOut && password.isNotEmpty(),
        onClick = { onSubmit(password) },
        modifier = Modifier.testTag("verify_password_confirm_button"),
      ) {
        if (isBusy) {
          CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.onPrimary,
          )
          Spacer(modifier = Modifier.width(8.dp))
        }
        Text(confirmLabel)
      }
    },
    dismissButton = {
      TextButton(
        enabled = !isBusy,
        onClick = onDismiss,
        modifier = Modifier.testTag("verify_password_cancel_button"),
      ) {
        Text(stringResource(R.string.cancel))
      }
    },
  )
}

@Composable
fun ForgotPasswordDialog(
  documentName: String,
  onDeleteDocument: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Outlined.DeleteOutline,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.error,
      )
    },
    title = {
      Text(
        text = stringResource(R.string.forgot_password_title),
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = documentName,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = stringResource(R.string.forgot_password_message),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = onDeleteDocument,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
        modifier = Modifier.testTag("forgot_password_delete_button"),
      ) {
        Text(stringResource(R.string.forgot_password_delete_button))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("forgot_password_cancel_button"),
      ) {
        Text(stringResource(R.string.cancel))
      }
    },
  )
}
