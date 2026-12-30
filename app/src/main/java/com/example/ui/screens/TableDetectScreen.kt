package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.GridOff
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TextSnippet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import com.example.data.TableDetectionEngine
import com.example.ui.TableDetectUiState

private data class EditingCellTarget(
  val row: Int,
  val col: Int,
  val initialText: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TableDetectScreen(
  documentName: String,
  pageNumber: Int,
  uiState: TableDetectUiState,
  snackbarHostState: SnackbarHostState,
  onBackClick: () -> Unit,
  onRetryClick: () -> Unit,
  onUpdateCell: (row: Int, col: Int, value: String) -> Unit,
  onExportXlsxClick: () -> Unit,
  onExportPdfClick: () -> Unit,
) {
  BackHandler(onBack = onBackClick)

  var editingCell by remember { mutableStateOf<EditingCellTarget?>(null) }
  var editDraft by remember { mutableStateOf("") }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background,
        ),
        navigationIcon = {
          IconButton(
            onClick = onBackClick,
            modifier = Modifier.testTag("table_detect_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.navigate_back),
            )
          }
        },
        title = {
          Column {
            Text(
              text = stringResource(R.string.tool_table_detect_title),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "$documentName • ${stringResource(R.string.page_number_label, pageNumber)}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        },
        actions = {
          if (!uiState.isScanning) {
            IconButton(
              onClick = onRetryClick,
              modifier = Modifier.testTag("table_detect_topbar_retry_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Refresh,
                contentDescription = stringResource(R.string.table_detect_retry_button),
              )
            }
          }
        },
      )
    },
    bottomBar = {
      val table = uiState.editedTable
      if (table != null && !uiState.isScanning) {
        Surface(
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 4.dp,
          shadowElevation = 6.dp,
        ) {
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (uiState.isExporting) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = stringResource(R.string.table_detect_exporting),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Button(
                onClick = onExportXlsxClick,
                enabled = !uiState.isExporting,
                shape = RoundedCornerShape(14.dp),
                modifier =
                  Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("table_export_xlsx_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.TableChart,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.table_detect_export_xlsx),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              FilledTonalButton(
                onClick = onExportPdfClick,
                enabled = !uiState.isExporting,
                shape = RoundedCornerShape(14.dp),
                modifier =
                  Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("table_export_pdf_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.PictureAsPdf,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.table_detect_export_pdf),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
      when {
        uiState.isScanning -> {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier =
              Modifier
                .fillMaxWidth()
                .align(Alignment.Center)
                .testTag("table_detect_loading_card"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              CircularProgressIndicator(modifier = Modifier.size(40.dp))
              Text(
                text = uiState.statusText.ifBlank { stringResource(R.string.table_detect_scanning) },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
              )
            }
          }
        }

        uiState.errorMessage != null -> {
          EmptyTableStateCard(
            icon = Icons.Outlined.GridOff,
            title = stringResource(R.string.table_detect_not_found_title),
            description = uiState.errorMessage,
            onRetryClick = onRetryClick,
            tag = "table_detect_error_card",
            modifier = Modifier.align(Alignment.Center),
          )
        }

        uiState.editedTable != null -> {
          val table = uiState.editedTable
          Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            // Meta pill
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
              modifier = Modifier.fillMaxWidth().testTag("table_detect_meta_banner"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.TableChart,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text =
                      stringResource(
                        R.string.table_detect_meta_format,
                        table.rowCount,
                        table.columnCount,
                      ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = stringResource(R.string.table_detect_edit_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }

            // Editable 2D RTL Table Grid
            EditableDetectedTableGrid(
              table = table,
              onCellClick = { r, c, text ->
                editDraft = text
                editingCell = EditingCellTarget(row = r, col = c, initialText = text)
              },
              modifier = Modifier.weight(1f).fillMaxWidth(),
            )
          }
        }

        uiState.result is TableDetectionEngine.TableDetectionResult.NoTextFound -> {
          EmptyTableStateCard(
            icon = Icons.Outlined.TextSnippet,
            title = stringResource(R.string.table_detect_no_text_title),
            description = stringResource(R.string.table_detect_no_text_desc),
            onRetryClick = onRetryClick,
            tag = "table_detect_no_text_card",
            modifier = Modifier.align(Alignment.Center),
          )
        }

        else -> {
          EmptyTableStateCard(
            icon = Icons.Outlined.GridOff,
            title = stringResource(R.string.table_detect_not_found_title),
            description = stringResource(R.string.table_detect_not_found_desc),
            onRetryClick = onRetryClick,
            tag = "table_detect_not_found_card",
            modifier = Modifier.align(Alignment.Center),
          )
        }
      }
    }
  }

  editingCell?.let { target ->
    AlertDialog(
      onDismissRequest = { editingCell = null },
      title = {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = stringResource(R.string.table_detect_edit_cell_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          if (target.row == 0) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
            ) {
              Text(
                text = stringResource(R.string.table_detect_cell_header_badge),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
              )
            }
          }
        }
      },
      text = {
        OutlinedTextField(
          value = editDraft,
          onValueChange = { editDraft = it },
          modifier = Modifier.fillMaxWidth().testTag("table_cell_edit_input"),
          maxLines = 5,
          shape = RoundedCornerShape(12.dp),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdateCell(target.row, target.col, editDraft.trim())
            editingCell = null
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("table_cell_edit_save_button"),
        ) {
          Text(stringResource(R.string.save))
        }
      },
      dismissButton = {
        TextButton(
          onClick = { editingCell = null },
          modifier = Modifier.heightIn(min = 48.dp).testTag("table_cell_edit_cancel_button"),
        ) {
          Text(stringResource(R.string.cancel))
        }
      },
    )
  }
}

@Composable
private fun EditableDetectedTableGrid(
  table: TableDetectionEngine.DetectedTable,
  onCellClick: (row: Int, col: Int, currentText: String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val hScroll = rememberScrollState()
  val vScroll = rememberScrollState()
  val colWidth = 148.dp
  val borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)
  val headerBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
  val evenBg = MaterialTheme.colorScheme.surface
  val oddBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, borderColor),
    modifier = modifier.testTag("table_detect_grid_container"),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .horizontalScroll(hScroll)
          .verticalScroll(vScroll),
    ) {
      Column {
        table.rows.forEachIndexed { rIdx, rowCells ->
          val isHeader = rIdx == 0
          val bg =
            when {
              isHeader -> headerBg
              rIdx % 2 == 0 -> evenBg
              else -> oddBg
            }
          Row(modifier = Modifier.background(bg)) {
            for (cIdx in 0 until table.columnCount) {
              val value = rowCells.getOrNull(cIdx).orEmpty()
              Box(
                modifier =
                  Modifier
                    .width(colWidth)
                    .heightIn(min = 48.dp)
                    .border(0.5.dp, borderColor)
                    .clickable { onCellClick(rIdx, cIdx, value) }
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .testTag("table_cell_${rIdx}_${cIdx}"),
                contentAlignment = Alignment.CenterStart,
              ) {
                Text(
                  text = value.ifBlank { "—" },
                  style =
                    if (isHeader) MaterialTheme.typography.labelLarge
                    else MaterialTheme.typography.bodyMedium,
                  fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                  color =
                    when {
                      isHeader -> MaterialTheme.colorScheme.onPrimaryContainer
                      value.isBlank() -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                      else -> MaterialTheme.colorScheme.onSurface
                    },
                  textAlign = TextAlign.Start,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun EmptyTableStateCard(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  description: String,
  onRetryClick: () -> Unit,
  tag: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    modifier = modifier.fillMaxWidth().testTag(tag),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(48.dp),
      )
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      Text(
        text = description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(4.dp))
      OutlinedButton(
        onClick = onRetryClick,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.heightIn(min = 48.dp).testTag("table_detect_retry_button"),
      ) {
        Icon(
          imageVector = Icons.Outlined.Refresh,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(stringResource(R.string.table_detect_retry_button))
      }
    }
  }
}
