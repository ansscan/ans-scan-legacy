package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.FolderSpecial
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AutoNamingHelper
import com.example.data.AutoNamingPreferences
import com.example.data.FolderPathHelper
import com.example.model.AfterScanAction
import com.example.model.AutoNamingMode
import com.example.model.DefaultExportFormat
import com.example.model.ExportResolution
import com.example.model.PageOrientation
import com.example.model.ScanFilter
import com.example.model.StorageStats
import com.example.util.ArabicUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MeTab(
  versionName: String,
  stats: StorageStats,
  hasApiKey: Boolean,
  dictionaryEnabled: Boolean,
  dictionaryTermsCount: Int,
  lastBackupEpochMs: Long,
  biometricEnrolled: Boolean,
  biometricEnabled: Boolean,
  afterScanAction: AfterScanAction,
  openOnCamera: Boolean,
  inspectionMode: Boolean,
  defaultFolder: String?,
  autoNamingMode: AutoNamingMode,
  autoNamingDefaultType: String,
  defaultFilter: ScanFilter?,
  defaultExportResolution: ExportResolution,
  defaultExportFormat: DefaultExportFormat,
  defaultCompressBytes: Long?,
  defaultPageOrientation: PageOrientation,
  onOpenDictionaryClick: () -> Unit,
  onOpenBackupClick: () -> Unit,
  onOpenHelpClick: () -> Unit,
  onBiometricToggle: (Boolean) -> Unit,
  onAfterScanActionChange: (AfterScanAction) -> Unit,
  onOpenOnCameraToggle: (Boolean) -> Unit,
  onInspectionModeToggle: (Boolean) -> Unit,
  onChangeDefaultFolderClick: () -> Unit,
  onAutoNamingModeChange: (AutoNamingMode) -> Unit,
  onAutoNamingDefaultTypeChange: (String) -> Unit,
  onDefaultFilterChange: (ScanFilter?) -> Unit,
  onDefaultExportResolutionChange: (ExportResolution) -> Unit,
  onDefaultExportFormatChange: (DefaultExportFormat) -> Unit,
  onDefaultCompressBytesChange: (Long?) -> Unit,
  onDefaultPageOrientationChange: (PageOrientation) -> Unit,
  onResetSavedDefaults: () -> Unit,
  onSaveApiKey: (String) -> Unit,
  onDeleteApiKeyRequest: () -> Unit,
  onOpenAiStudioLink: () -> Unit,
  onClearExportsRequest: () -> Unit,
) {
  val context = LocalContext.current
  var apiKeyInput by remember { mutableStateOf("") }
  var showKeyText by remember { mutableStateOf(false) }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).testTag("me_tab_list"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Offline identity card
      item {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(56.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.DocumentScanner,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.size(28.dp),
                )
              }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Text(
                text = stringResource(R.string.about_version, versionName),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Shield,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = stringResource(R.string.me_offline_badge),
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.primary,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
          }
        }
      }

      // Inspection Dictionary («قاموس التفتيش») navigation card
      item {
        Surface(
          onClick = onOpenDictionaryClick,
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
          modifier = Modifier.fillMaxWidth().testTag("me_inspection_dictionary_card"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.MenuBook,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Text(
                text = stringResource(R.string.dict_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.dict_card_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text =
                  stringResource(
                    if (dictionaryEnabled) R.string.dict_card_status_on
                    else R.string.dict_card_status_off,
                    dictionaryTermsCount,
                  ),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color =
                  if (dictionaryEnabled) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Encrypted Backup & Restore («نسخة احتياطية») navigation card
      item {
        Surface(
          onClick = onOpenBackupClick,
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
          modifier = Modifier.fillMaxWidth().testTag("me_backup_card"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Backup,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Text(
                text = stringResource(R.string.backup_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.backup_card_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text =
                  if (lastBackupEpochMs > 0L) {
                    stringResource(
                      R.string.backup_last_date_format,
                      ArabicUtils.formatArabicDate(lastBackupEpochMs),
                    )
                  } else {
                    stringResource(R.string.backup_never_created)
                  },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color =
                  if (lastBackupEpochMs > 0L) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Biometric unlock toggle (shown only when device has biometric enrolled)
      if (biometricEnrolled) {
        item {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
            modifier = Modifier.fillMaxWidth().testTag("me_biometric_card"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Fingerprint,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = stringResource(R.string.biometric_setting_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = stringResource(R.string.biometric_setting_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Switch(
                  checked = biometricEnabled,
                  onCheckedChange = onBiometricToggle,
                  modifier = Modifier.testTag("me_biometric_switch"),
                )
              }
              Text(
                text = stringResource(R.string.lock_honest_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // After-scan behavior setting («بعد المسح»)
      item {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
          modifier = Modifier.fillMaxWidth().testTag("me_after_scan_card"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.DocumentScanner,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = stringResource(R.string.after_scan_setting_title),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = stringResource(R.string.after_scan_setting_desc),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              AfterScanAction.entries.forEach { option ->
                val selected = afterScanAction == option
                FilterChip(
                  selected = selected,
                  onClick = { onAfterScanActionChange(option) },
                  label = {
                    Text(
                      text = stringResource(option.labelRes),
                      maxLines = 1,
                    )
                  },
                  modifier =
                    Modifier.weight(1f).height(48.dp).testTag(
                      if (option == AfterScanAction.OPEN_REVIEW) {
                        "me_after_scan_open_review"
                      } else {
                        "me_after_scan_continue"
                      }
                    ),
                )
              }
            }
          }
        }
      }

      // Open straight on camera («افتح التطبيق على الكاميرا»)
      item {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
          modifier = Modifier.fillMaxWidth().testTag("me_open_on_camera_card"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.CameraAlt,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = stringResource(R.string.open_camera_setting_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.open_camera_setting_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = openOnCamera,
              onCheckedChange = onOpenOnCameraToggle,
              modifier = Modifier.testTag("me_open_on_camera_switch"),
            )
          }
        }
      }

      // Inspection Mode («وضع الفحص»)
      item {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border =
            BorderStroke(
              1.dp,
              if (inspectionMode) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
              else MaterialTheme.colorScheme.outline.copy(alpha = 0.42f),
            ),
          modifier = Modifier.fillMaxWidth().testTag("me_inspection_mode_card"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.TouchApp,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = stringResource(R.string.inspection_mode_setting_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.inspection_mode_setting_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = inspectionMode,
              onCheckedChange = onInspectionModeToggle,
              modifier = Modifier.testTag("me_inspection_mode_switch"),
            )
          }
        }
      }

      // Help screen («مساعدة»)
      item {
        Surface(
          onClick = onOpenHelpClick,
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
          modifier = Modifier.fillMaxWidth().testTag("me_help_card"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.HelpOutline,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Text(
                text = stringResource(R.string.help_settings_card_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.help_settings_card_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Default folder setting («المجلد الافتراضي»)
      item {
        val currentDefaultLabel =
          defaultFolder?.let { FolderPathHelper.displayBreadcrumb(it) }
            ?: stringResource(R.string.default_folder_root_label)
        Surface(
          onClick = onChangeDefaultFolderClick,
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
          modifier = Modifier.fillMaxWidth().testTag("me_default_folder_card"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.FolderSpecial,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = stringResource(R.string.default_folder_setting_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.default_folder_setting_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = currentDefaultLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("me_default_folder_value"),
              )
            }
            FilledTonalButton(
              onClick = onChangeDefaultFolderClick,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.height(48.dp).testTag("me_default_folder_change_button"),
            ) {
              Text(stringResource(R.string.default_folder_change_button))
            }
          }
        }
      }

      // Auto naming setting («تسمية الملفات تلقائياً»)
      item {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
          modifier = Modifier.fillMaxWidth().testTag("me_auto_naming_card"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.DriveFileRenameOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = stringResource(R.string.auto_name_setting_title),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = stringResource(R.string.auto_name_setting_desc),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              AutoNamingMode.entries.forEach { mode ->
                val selected = autoNamingMode == mode
                FilterChip(
                  selected = selected,
                  onClick = { onAutoNamingModeChange(mode) },
                  label = { Text(stringResource(mode.labelRes), maxLines = 1) },
                  modifier =
                    Modifier.height(48.dp)
                      .testTag("me_auto_name_mode_${mode.name.lowercase()}"),
                )
              }
            }

            if (autoNamingMode == AutoNamingMode.BY_TYPE_AND_DATE) {
              Text(
                text = stringResource(R.string.auto_name_default_type_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                AutoNamingPreferences.PRESET_TYPES.forEach { preset ->
                  val selected = autoNamingDefaultType == preset
                  FilterChip(
                    selected = selected,
                    onClick = { onAutoNamingDefaultTypeChange(preset) },
                    label = { Text(preset, maxLines = 1) },
                    modifier = Modifier.height(48.dp).testTag("me_auto_name_type_$preset"),
                  )
                }
              }
              val example =
                AutoNamingHelper.buildTypeDateName(
                  autoNamingDefaultType,
                  System.currentTimeMillis(),
                )
              Text(
                text = stringResource(R.string.auto_name_example_format, example),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("me_auto_name_example"),
              )
            } else if (autoNamingMode == AutoNamingMode.BY_FIRST_OCR_LINE) {
              Text(
                text = stringResource(R.string.auto_name_ocr_fallback_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // Saved Defaults («الإعدادات المحفوظة»)
      item {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
          modifier = Modifier.fillMaxWidth().testTag("me_saved_defaults_card"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Tune,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = stringResource(R.string.saved_defaults_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = stringResource(R.string.saved_defaults_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              OutlinedButton(
                onClick = onResetSavedDefaults,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp).testTag("me_saved_defaults_reset_button"),
              ) {
                Text(stringResource(R.string.saved_defaults_reset))
              }
            }

            Text(
              text = stringResource(R.string.saved_defaults_filter_label),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              val filters = listOf(
                null to R.string.filter_original,
                ScanFilter.AUTO to R.string.filter_auto,
                ScanFilter.ENHANCE to R.string.filter_enhance,
                ScanFilter.BLACK_AND_WHITE to R.string.filter_bw,
                ScanFilter.WHITEBOARD to R.string.filter_whiteboard,
              )
              filters.forEach { (filterVal, labelRes) ->
                val selected = defaultFilter == filterVal
                FilterChip(
                  selected = selected,
                  onClick = { onDefaultFilterChange(filterVal) },
                  label = { Text(stringResource(labelRes), maxLines = 1) },
                  modifier = Modifier.height(48.dp).testTag("me_default_filter_${filterVal?.name ?: "none"}"),
                )
              }
            }

            Text(
              text = stringResource(R.string.saved_defaults_resolution_label),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              ExportResolution.entries.forEach { resOption ->
                val selected = defaultExportResolution == resOption
                FilterChip(
                  selected = selected,
                  onClick = { onDefaultExportResolutionChange(resOption) },
                  label = { Text(stringResource(resOption.labelRes), maxLines = 1) },
                  modifier = Modifier.height(48.dp).testTag("me_default_resolution_${resOption.name.lowercase()}"),
                )
              }
            }

            Text(
              text = stringResource(R.string.saved_defaults_format_label),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              DefaultExportFormat.entries.forEach { fmtOption ->
                val selected = defaultExportFormat == fmtOption
                FilterChip(
                  selected = selected,
                  onClick = { onDefaultExportFormatChange(fmtOption) },
                  label = { Text(stringResource(fmtOption.labelRes), maxLines = 1) },
                  modifier = Modifier.height(48.dp).testTag("me_default_format_${fmtOption.name.lowercase()}"),
                )
              }
            }

            Text(
              text = stringResource(R.string.saved_defaults_compress_label),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              val compressOpts = listOf(
                null to R.string.saved_defaults_compress_none,
                1024L * 1024L to R.string.compress_size_preset_1,
                2L * 1024L * 1024L to R.string.compress_size_preset_2,
                5L * 1024L * 1024L to R.string.compress_size_preset_5,
                10L * 1024L * 1024L to R.string.compress_size_preset_10,
              )
              compressOpts.forEach { (bytesVal, labelRes) ->
                val selected = defaultCompressBytes == bytesVal
                FilterChip(
                  selected = selected,
                  onClick = { onDefaultCompressBytesChange(bytesVal) },
                  label = { Text(stringResource(labelRes), maxLines = 1) },
                  modifier = Modifier.height(48.dp).testTag("me_default_compress_${bytesVal ?: 0}"),
                )
              }
            }

            Text(
              text = stringResource(R.string.saved_defaults_orientation_label),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              PageOrientation.entries.forEach { orientOption ->
                val selected = defaultPageOrientation == orientOption
                FilterChip(
                  selected = selected,
                  onClick = { onDefaultPageOrientationChange(orientOption) },
                  label = { Text(stringResource(orientOption.labelRes), maxLines = 1) },
                  modifier = Modifier.height(48.dp).testTag("me_default_orientation_${orientOption.name.lowercase()}"),
                )
              }
            }
          }
        }
      }

      // Online OCR (Gemini API key) settings card
      item {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
          tonalElevation = 1.dp,
          modifier = Modifier.fillMaxWidth().testTag("me_online_ocr_card"),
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
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Outlined.CloudQueue,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = stringResource(R.string.online_ocr_card_title),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
              }
              Surface(
                shape = RoundedCornerShape(999.dp),
                color =
                  if (hasApiKey) MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.surfaceVariant,
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  if (hasApiKey) {
                    Icon(
                      imageVector = Icons.Rounded.CheckCircle,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(14.dp),
                    )
                  }
                  Text(
                    text =
                      stringResource(
                        if (hasApiKey) R.string.online_ocr_status_saved
                        else R.string.online_ocr_status_missing
                      ),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color =
                      if (hasApiKey) MaterialTheme.colorScheme.onPrimaryContainer
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("me_api_key_status"),
                  )
                }
              }
            }

            Text(
              text = stringResource(R.string.online_ocr_card_desc),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
              value = apiKeyInput,
              onValueChange = { apiKeyInput = it },
              label = { Text(stringResource(R.string.online_ocr_key_label)) },
              singleLine = true,
              visualTransformation =
                if (showKeyText) VisualTransformation.None else PasswordVisualTransformation(),
              trailingIcon = {
                IconButton(
                  onClick = { showKeyText = !showKeyText },
                  modifier = Modifier.testTag("me_api_key_visibility_toggle"),
                ) {
                  Icon(
                    imageVector =
                      if (showKeyText) Icons.Outlined.VisibilityOff
                      else Icons.Outlined.Visibility,
                    contentDescription =
                      stringResource(
                        if (showKeyText) R.string.online_ocr_hide_key
                        else R.string.online_ocr_show_key
                      ),
                  )
                }
              },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().testTag("me_api_key_input"),
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Button(
                onClick = {
                  val trimmed = apiKeyInput.trim()
                  if (trimmed.isNotEmpty()) {
                    onSaveApiKey(trimmed)
                    apiKeyInput = ""
                    showKeyText = false
                  }
                },
                enabled = apiKeyInput.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("me_save_api_key_button"),
              ) {
                Text(stringResource(R.string.online_ocr_save_key), maxLines = 1)
              }
              OutlinedButton(
                onClick = onDeleteApiKeyRequest,
                enabled = hasApiKey,
                colors =
                  ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                  ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("me_delete_api_key_button"),
              ) {
                Text(stringResource(R.string.online_ocr_delete_key), maxLines = 1)
              }
            }

            TextButton(
              onClick = onOpenAiStudioLink,
              contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
              modifier = Modifier.testTag("me_ai_studio_link_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = stringResource(R.string.online_ocr_get_key_link),
                style = MaterialTheme.typography.labelLarge,
              )
            }
          }
        }
      }

      // Storage info card
      item {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
          tonalElevation = 1.dp,
          modifier = Modifier.fillMaxWidth().testTag("me_storage_card"),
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
                imageVector = Icons.Outlined.Storage,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = stringResource(R.string.storage_info),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            MeStatRow(stringResource(R.string.storage_documents_label), stats.documentCount.toString())
            MeStatRow(stringResource(R.string.storage_pages_label), stats.totalPages.toString())
            MeStatRow(
              stringResource(R.string.storage_library_size_label),
              ArabicUtils.formatFileSize(context, stats.libraryBytes),
            )
            MeStatRow(
              stringResource(R.string.storage_signatures_size_label),
              ArabicUtils.formatFileSize(context, stats.signaturesBytes),
            )
            MeStatRow(
              stringResource(R.string.storage_exports_size_label),
              ArabicUtils.formatFileSize(context, stats.exportsBytes),
            )
            MeStatRow(
              stringResource(R.string.storage_trash_size_label),
              if (stats.trashCount > 0) {
                "${ArabicUtils.formatFileSize(context, stats.trashBytes)} (${stats.trashCount})"
              } else {
                ArabicUtils.formatFileSize(context, stats.trashBytes)
              },
            )
            if (stats.archivedCount > 0) {
              MeStatRow(
                stringResource(R.string.storage_archived_label),
                stats.archivedCount.toString(),
              )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            MeStatRow(
              label = stringResource(R.string.storage_total_label),
              value = ArabicUtils.formatFileSize(context, stats.totalBytes),
              emphasize = true,
            )
            if (stats.exportsBytes > 0L) {
              Spacer(modifier = Modifier.height(4.dp))
              OutlinedButton(
                onClick = onClearExportsRequest,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("me_clear_exports_button"),
              ) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.clear_exports_button))
              }
            }
          }
        }
      }

      // About / privacy card
      item {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
          tonalElevation = 1.dp,
          modifier = Modifier.fillMaxWidth().testTag("me_about_card"),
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
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = stringResource(R.string.about_app),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
            }
            Text(
              text = stringResource(R.string.about_description),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            Text(
              text = stringResource(R.string.about_font_credit),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MeStatRow(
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
