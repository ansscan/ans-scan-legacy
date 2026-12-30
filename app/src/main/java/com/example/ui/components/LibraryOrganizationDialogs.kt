package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FolderPathHelper
import com.example.model.FolderTemplate
import com.example.util.ArabicUtils

@Composable
fun EntityNumberNameDialog(
  previewFallback: String,
  onDismiss: () -> Unit,
  onConfirm: (entity: String, number: String) -> Unit,
) {
  var entity by remember { mutableStateOf("") }
  var number by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.auto_name_entity_dialog_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = entity,
          onValueChange = { entity = it },
          label = { Text(stringResource(R.string.auto_name_entity_label)) },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("auto_name_entity_input"),
        )
        OutlinedTextField(
          value = number,
          onValueChange = { number = it },
          label = { Text(stringResource(R.string.auto_name_number_label)) },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("auto_name_number_input"),
        )
        val preview =
          when {
            entity.trim().isNotEmpty() && number.trim().isNotEmpty() ->
              "${entity.trim()} - ${number.trim()}"
            entity.trim().isNotEmpty() -> entity.trim()
            number.trim().isNotEmpty() -> number.trim()
            else -> previewFallback
          }
        Text(
          text = stringResource(R.string.auto_name_example_format, preview),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.testTag("auto_name_entity_preview"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(entity.trim(), number.trim()) },
        modifier = Modifier.testTag("auto_name_entity_confirm_button"),
      ) {
        Text(stringResource(R.string.auto_name_save_button))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("auto_name_entity_cancel_button"),
      ) {
        Text(stringResource(R.string.cancel))
      }
    },
    modifier = Modifier.testTag("auto_name_entity_dialog"),
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentTagsDialog(
  documentName: String,
  initialTags: List<String>,
  allExistingTags: List<String>,
  onDismiss: () -> Unit,
  onSave: (List<String>) -> Unit,
) {
  val selectedTags = remember(initialTags) { mutableStateListOf(*initialTags.toTypedArray()) }
  var newTagText by remember { mutableStateOf("") }

  fun addTag(raw: String) {
    val clean = raw.trim()
    if (clean.isEmpty()) return
    val norm = ArabicUtils.normalizeArabic(clean)
    if (selectedTags.none { ArabicUtils.normalizeArabic(it) == norm }) {
      selectedTags.add(clean)
    }
    newTagText = ""
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(R.string.tags_action), style = MaterialTheme.typography.titleLarge)
        Text(
          text = documentName,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Add new tag row
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = newTagText,
            onValueChange = { newTagText = it },
            label = { Text(stringResource(R.string.tags_add_label)) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).testTag("doc_tags_new_input"),
          )
          IconButton(
            onClick = { addTag(newTagText) },
            enabled = newTagText.isNotBlank(),
            modifier = Modifier.testTag("doc_tags_add_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Add,
              contentDescription = stringResource(R.string.tags_add_button),
              tint =
                if (newTagText.isNotBlank()) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // Current tags on doc
        Text(
          text = stringResource(R.string.tags_current_on_doc),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (selectedTags.isEmpty()) {
          Text(
            text = stringResource(R.string.tags_none_on_doc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().testTag("doc_tags_selected_flow"),
          ) {
            selectedTags.forEach { tag ->
              InputChip(
                selected = true,
                onClick = { selectedTags.remove(tag) },
                label = { Text(tag, maxLines = 1) },
                trailingIcon = {
                  Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.delete),
                    modifier = Modifier.size(16.dp),
                  )
                },
                modifier = Modifier.height(48.dp).testTag("doc_tag_remove_$tag"),
              )
            }
          }
        }

        // Existing library tags for quick toggle
        val suggestions =
          allExistingTags.filter { existing ->
            val norm = ArabicUtils.normalizeArabic(existing)
            selectedTags.none { ArabicUtils.normalizeArabic(it) == norm }
          }
        if (suggestions.isNotEmpty()) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
          Text(
            text = stringResource(R.string.tags_existing_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().testTag("doc_tags_suggestions_flow"),
          ) {
            suggestions.forEach { tag ->
              FilterChip(
                selected = false,
                onClick = { addTag(tag) },
                label = { Text(tag, maxLines = 1) },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                },
                modifier = Modifier.height(48.dp).testTag("doc_tag_suggest_$tag"),
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (newTagText.isNotBlank()) addTag(newTagText)
          onSave(selectedTags.toList())
        },
        modifier = Modifier.testTag("doc_tags_save_button"),
      ) {
        Text(stringResource(R.string.save))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("doc_tags_cancel_button"),
      ) {
        Text(stringResource(R.string.cancel))
      }
    },
    modifier = Modifier.testTag("doc_tags_dialog"),
  )
}

@Composable
fun ApplyFolderTemplateDialog(
  template: FolderTemplate,
  existingFolders: List<String>,
  initialParentFolder: String? = null,
  onDismiss: () -> Unit,
  onApply: (newRootName: String?, existingParent: String?) -> Unit,
) {
  var insideExisting by remember(initialParentFolder) {
    mutableStateOf(initialParentFolder != null && existingFolders.contains(initialParentFolder))
  }
  var rootName by remember(template.id) { mutableStateOf(template.name) }
  var selectedParent by remember(initialParentFolder, existingFolders) {
    mutableStateOf(initialParentFolder ?: existingFolders.firstOrNull())
  }
  val emptyError = stringResource(R.string.name_cannot_be_empty)
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = stringResource(R.string.folder_tmpl_apply_dialog_title, template.name),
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
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterChip(
            selected = !insideExisting,
            onClick = {
              insideExisting = false
              errorText = null
            },
            label = { Text(stringResource(R.string.folder_tmpl_apply_mode_new), maxLines = 1) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
            modifier = Modifier.weight(1f).height(48.dp).testTag("apply_tmpl_mode_new"),
          )
          FilterChip(
            selected = insideExisting,
            onClick = {
              insideExisting = true
              errorText = null
            },
            enabled = existingFolders.isNotEmpty(),
            label = { Text(stringResource(R.string.folder_tmpl_apply_mode_inside), maxLines = 1) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
            modifier = Modifier.weight(1f).height(48.dp).testTag("apply_tmpl_mode_inside"),
          )
        }

        if (!insideExisting) {
          OutlinedTextField(
            value = rootName,
            onValueChange = {
              rootName = it
              errorText = null
            },
            label = { Text(stringResource(R.string.folder_tmpl_root_name_label)) },
            singleLine = true,
            isError = errorText != null,
            supportingText = errorText?.let { { Text(it) } },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("apply_tmpl_root_name_input"),
          )
        } else {
          Text(
            text = stringResource(R.string.folder_tmpl_pick_parent_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            existingFolders.forEach { folderPath ->
              val isSelected = selectedParent == folderPath
              Surface(
                shape = RoundedCornerShape(12.dp),
                color =
                  if (isSelected) MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border =
                  BorderStroke(
                    1.dp,
                    if (isSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                  ),
                modifier =
                  Modifier.fillMaxWidth()
                    .clickable { selectedParent = folderPath }
                    .testTag("apply_tmpl_parent_$folderPath"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Folder,
                    contentDescription = null,
                    tint =
                      if (isSelected) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = FolderPathHelper.displayBreadcrumb(folderPath),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  if (isSelected) {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (!insideExisting) {
            if (rootName.trim().isEmpty()) {
              errorText = emptyError
            } else {
              onApply(rootName.trim(), null)
            }
          } else {
            val parent = selectedParent
            if (parent != null) {
              onApply(null, parent)
            }
          }
        },
        modifier = Modifier.testTag("apply_tmpl_confirm_button"),
      ) {
        Text(stringResource(R.string.folder_tmpl_apply_button))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("apply_tmpl_cancel_button"),
      ) {
        Text(stringResource(R.string.cancel))
      }
    },
    modifier = Modifier.testTag("apply_tmpl_dialog"),
  )
}
