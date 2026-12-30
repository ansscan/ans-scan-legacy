package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FolderPathHelper
import com.example.model.FolderTemplate
import com.example.ui.components.ApplyFolderTemplateDialog
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.TextInputDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderTemplatesScreen(
  templates: List<FolderTemplate>,
  currentFolders: List<String>,
  onBackClick: () -> Unit,
  onSaveCurrentStructure: (name: String) -> String?,
  onCreateManualTemplate: (name: String, multilinePaths: String) -> String?,
  onApplyTemplate: (template: FolderTemplate, newRootName: String?, existingParent: String?) -> Unit,
  onDeleteTemplate: (String) -> Unit,
) {
  BackHandler { onBackClick() }

  var showSaveCurrentDialog by remember { mutableStateOf(false) }
  var saveCurrentError by remember { mutableStateOf<String?>(null) }
  var showManualDialog by remember { mutableStateOf(false) }
  var manualError by remember { mutableStateOf<String?>(null) }
  var applyTarget by remember { mutableStateOf<FolderTemplate?>(null) }
  var deleteTarget by remember { mutableStateOf<FolderTemplate?>(null) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(stringResource(R.string.folder_templates_title)) },
        navigationIcon = {
          IconButton(
            onClick = onBackClick,
            modifier = Modifier.testTag("folder_templates_back_button"),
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
      Column(modifier = Modifier.fillMaxSize().widthIn(max = 760.dp)) {
        Text(
          text = stringResource(R.string.folder_templates_desc),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )

        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = {
              saveCurrentError = null
              showSaveCurrentDialog = true
            },
            shape = RoundedCornerShape(14.dp),
            modifier =
              Modifier.weight(1f).height(48.dp).testTag("folder_tmpl_save_current_button"),
          ) {
            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.folder_tmpl_save_current), maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          OutlinedButton(
            onClick = {
              manualError = null
              showManualDialog = true
            },
            shape = RoundedCornerShape(14.dp),
            modifier =
              Modifier.weight(1f).height(48.dp).testTag("folder_tmpl_create_manual_button"),
          ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.folder_tmpl_create_manual), maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }

        if (templates.isEmpty()) {
          Column(
            modifier =
              Modifier.fillMaxSize().padding(horizontal = 32.dp).testTag("folder_tmpl_empty_state"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            Box(
              modifier =
                Modifier.size(80.dp)
                  .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Outlined.FolderCopy,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(38.dp),
              )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
              text = stringResource(R.string.folder_tmpl_empty_title),
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onBackground,
              textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = stringResource(R.string.folder_tmpl_empty_subtitle),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("folder_tmpl_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            items(items = templates, key = { it.id }) { tmpl ->
              Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
                modifier = Modifier.fillMaxWidth().testTag("folder_tmpl_card_${tmpl.id}"),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Box(
                      modifier =
                        Modifier.size(44.dp)
                          .background(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            RoundedCornerShape(12.dp),
                          ),
                      contentAlignment = Alignment.Center,
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.FolderCopy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                      )
                    }
                    Column(
                      modifier = Modifier.weight(1f),
                      verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                      Text(
                        text = tmpl.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = stringResource(R.string.folder_tmpl_count_format, tmpl.paths.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    IconButton(
                      onClick = { deleteTarget = tmpl },
                      modifier = Modifier.testTag("folder_tmpl_delete_${tmpl.id}"),
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.delete),
                        tint = MaterialTheme.colorScheme.error,
                      )
                    }
                  }

                  Text(
                    text = tmpl.paths.joinToString(" • ") { FolderPathHelper.displayBreadcrumb(it) },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                  )

                  FilledTonalButton(
                    onClick = { applyTarget = tmpl },
                    shape = RoundedCornerShape(12.dp),
                    modifier =
                      Modifier.fillMaxWidth().height(48.dp).testTag("folder_tmpl_apply_${tmpl.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.CreateNewFolder,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.folder_tmpl_apply_button))
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showSaveCurrentDialog) {
    TextInputDialog(
      title = stringResource(R.string.folder_tmpl_save_current),
      label = stringResource(R.string.folder_tmpl_name_label),
      initialValue = "",
      confirmLabel = stringResource(R.string.save),
      errorText = saveCurrentError,
      onDismiss = {
        showSaveCurrentDialog = false
        saveCurrentError = null
      },
      onConfirm = { name ->
        val err = onSaveCurrentStructure(name)
        if (err == null) {
          showSaveCurrentDialog = false
          saveCurrentError = null
        } else {
          saveCurrentError = err
        }
      },
    )
  }

  if (showManualDialog) {
    var name by remember { mutableStateOf("") }
    var pathsText by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showManualDialog = false },
      title = { Text(stringResource(R.string.folder_tmpl_create_manual)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = name,
            onValueChange = {
              name = it
              manualError = null
            },
            label = { Text(stringResource(R.string.folder_tmpl_name_label)) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("folder_tmpl_manual_name_input"),
          )
          OutlinedTextField(
            value = pathsText,
            onValueChange = {
              pathsText = it
              manualError = null
            },
            label = { Text(stringResource(R.string.folder_tmpl_paths_label)) },
            placeholder = { Text(stringResource(R.string.folder_tmpl_paths_hint)) },
            minLines = 4,
            maxLines = 8,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("folder_tmpl_manual_paths_input"),
          )
          manualError?.let { err ->
            Text(
              text = err,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val err = onCreateManualTemplate(name, pathsText)
            if (err == null) {
              showManualDialog = false
              manualError = null
            } else {
              manualError = err
            }
          },
          modifier = Modifier.testTag("folder_tmpl_manual_save_button"),
        ) {
          Text(stringResource(R.string.save))
        }
      },
      dismissButton = {
        TextButton(onClick = { showManualDialog = false }) {
          Text(stringResource(R.string.cancel))
        }
      },
      modifier = Modifier.testTag("folder_tmpl_manual_dialog"),
    )
  }

  applyTarget?.let { tmpl ->
    ApplyFolderTemplateDialog(
      template = tmpl,
      existingFolders = currentFolders,
      onDismiss = { applyTarget = null },
      onApply = { newRoot, existingParent ->
        onApplyTemplate(tmpl, newRoot, existingParent)
        applyTarget = null
      },
    )
  }

  deleteTarget?.let { tmpl ->
    ConfirmActionDialog(
      title = stringResource(R.string.folder_tmpl_delete_title),
      message = stringResource(R.string.folder_tmpl_delete_message, tmpl.name),
      confirmLabel = stringResource(R.string.delete),
      onDismiss = { deleteTarget = null },
      onConfirm = {
        onDeleteTemplate(tmpl.id)
        deleteTarget = null
      },
    )
  }
}
