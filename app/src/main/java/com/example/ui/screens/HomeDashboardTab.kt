package com.example.ui.screens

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
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ScannedDocument
import com.example.ui.ScannerAppState
import java.io.File

@Composable
fun HomeDashboardTab(
  state: ScannerAppState,
  pageFileProvider: (docId: String, fileName: String) -> File,
  onSearchChange: (String) -> Unit,
  onScanClick: () -> Unit,
  onImportImagesClick: () -> Unit,
  onIdCardClick: () -> Unit,
  onSignatureClick: () -> Unit,
  onPdfToolsClick: () -> Unit,
  onNewFolderClick: () -> Unit,
  onViewAllClick: () -> Unit,
  onDocumentClick: (ScannedDocument) -> Unit,
  onRenameDocumentClick: (ScannedDocument) -> Unit,
  onMoveDocumentClick: (ScannedDocument) -> Unit,
  onShareDocumentClick: (ScannedDocument) -> Unit,
  onLockToggleDocumentClick: (ScannedDocument) -> Unit,
  onDeleteDocumentClick: (ScannedDocument) -> Unit,
) {
  val recent = state.recentDocuments

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).testTag("home_dashboard_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Search field
      item(key = "home_search") {
        OutlinedTextField(
          value = state.searchQuery,
          onValueChange = onSearchChange,
          placeholder = { Text(stringResource(R.string.search_placeholder)) },
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          },
          trailingIcon = {
            if (state.searchQuery.isNotEmpty()) {
              IconButton(
                onClick = { onSearchChange("") },
                modifier = Modifier.testTag("home_clear_search_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = stringResource(R.string.clear_search),
                )
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedContainerColor = MaterialTheme.colorScheme.surface,
              unfocusedContainerColor = MaterialTheme.colorScheme.surface,
              unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
            ),
          modifier = Modifier.fillMaxWidth().testTag("home_search_input"),
        )
      }

      // Prominent Scan button
      item(key = "home_scan_cta") {
        Button(
          onClick = onScanClick,
          shape = RoundedCornerShape(18.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
          modifier = Modifier.fillMaxWidth().height(60.dp).testTag("home_scan_cta_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.DocumentScanner,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = stringResource(R.string.scan_document),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        }
      }

      // Tool grid (only real tools: 5 tools arranged cleanly in 2 rows: 3 + 2)
      item(key = "home_tools_grid") {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
          tonalElevation = 1.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(modifier = Modifier.fillMaxWidth()) {
              HomeToolItem(
                icon = Icons.Rounded.DocumentScanner,
                label = stringResource(R.string.tool_scan_document),
                tint = MaterialTheme.colorScheme.primary,
                bgColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                onClick = onScanClick,
                tag = "home_tool_scan",
                modifier = Modifier.weight(1f),
              )
              HomeToolItem(
                icon = Icons.Outlined.PhotoLibrary,
                label = stringResource(R.string.tool_import_images),
                tint = MaterialTheme.colorScheme.secondary,
                bgColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                onClick = onImportImagesClick,
                tag = "home_tool_import",
                modifier = Modifier.weight(1f),
              )
              HomeToolItem(
                icon = Icons.Outlined.Badge,
                label = stringResource(R.string.tool_id_card),
                tint = Color(0xFF6D28D9),
                bgColor = Color(0xFFEDE9FE),
                onClick = onIdCardClick,
                tag = "home_tool_id_card",
                modifier = Modifier.weight(1f),
              )
            }
            Row(modifier = Modifier.fillMaxWidth()) {
              HomeToolItem(
                icon = Icons.Outlined.PictureAsPdf,
                label = stringResource(R.string.tool_pdf_tools),
                tint = Color(0xFFB91C1C),
                bgColor = Color(0xFFFEE2E2),
                onClick = onPdfToolsClick,
                tag = "home_tool_pdf",
                modifier = Modifier.weight(1f),
              )
              HomeToolItem(
                icon = Icons.Outlined.CreateNewFolder,
                label = stringResource(R.string.tool_new_folder),
                tint = Color(0xFF0F766E),
                bgColor = Color(0xFFCCFBF1),
                onClick = onNewFolderClick,
                tag = "home_tool_folder",
                modifier = Modifier.weight(1f),
              )
              HomeToolItem(
                icon = Icons.Outlined.Draw,
                label = stringResource(R.string.tool_signature),
                tint = Color(0xFF1D4ED8),
                bgColor = Color(0xFFDBEAFE),
                onClick = onSignatureClick,
                tag = "home_tool_signature",
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }

      // Recent header
      item(key = "home_recent_header") {
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.recent_documents),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
          TextButton(
            onClick = onViewAllClick,
            modifier = Modifier.testTag("home_view_all_button"),
          ) {
            Text(
              text = stringResource(R.string.view_all),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }

      if (!state.isLoadingLibrary && recent.isEmpty()) {
        item(key = "home_recent_empty") {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text =
                  stringResource(
                    if (state.searchQuery.isNotBlank()) R.string.empty_search_title
                    else R.string.empty_library_title
                  ),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
              )
              Text(
                text =
                  stringResource(
                    if (state.searchQuery.isNotBlank()) R.string.empty_search_subtitle
                    else R.string.empty_library_subtitle
                  ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      } else {
        items(items = recent, key = { it.id }) { doc ->
          DocumentListCard(
            document = doc,
            selectionMode = false,
            isSelected = false,
            pageFileProvider = pageFileProvider,
            onClick = { onDocumentClick(doc) },
            onLongClick = { onDocumentClick(doc) },
            onRenameClick = { onRenameDocumentClick(doc) },
            onMoveClick = { onMoveDocumentClick(doc) },
            onShareClick = { onShareDocumentClick(doc) },
            onLockToggleClick = { onLockToggleDocumentClick(doc) },
            onDeleteClick = { onDeleteDocumentClick(doc) },
          )
        }
      }

      item(key = "home_bottom_spacer") {
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }
}

@Composable
private fun HomeToolItem(
  icon: ImageVector,
  label: String,
  tint: Color,
  bgColor: Color,
  onClick: () -> Unit,
  tag: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = Color.Transparent,
    modifier = modifier.testTag(tag),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 4.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier = Modifier.size(50.dp).background(bgColor, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = label,
          tint = tint,
          modifier = Modifier.size(24.dp),
        )
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
