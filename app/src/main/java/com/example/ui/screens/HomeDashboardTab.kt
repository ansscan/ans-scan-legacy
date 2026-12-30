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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Approval
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Search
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
  onQrScannerClick: () -> Unit,
  onWhiteboardClick: () -> Unit,
  onBookModeClick: () -> Unit,
  onIdCardClick: () -> Unit,
  onSignatureClick: () -> Unit,
  onDateStampClick: () -> Unit,
  onPdfToolsClick: () -> Unit,
  onNewFolderClick: () -> Unit,
  onRedactionClick: () -> Unit,
  onCaseBundleClick: () -> Unit,
  onReceiptClick: () -> Unit,
  onStampLibraryClick: () -> Unit,
  onCompareVersionsClick: () -> Unit,
  onCorrespondenceClick: () -> Unit,
  onInspectionTemplatesClick: () -> Unit,
  onViewAllClick: () -> Unit,
  onDocumentClick: (ScannedDocument) -> Unit,
  onRenameDocumentClick: (ScannedDocument) -> Unit,
  onMoveDocumentClick: (ScannedDocument) -> Unit,
  onTagsDocumentClick: (ScannedDocument) -> Unit,
  onArchiveDocumentClick: (ScannedDocument) -> Unit,
  onShareDocumentClick: (ScannedDocument) -> Unit,
  onLockToggleDocumentClick: (ScannedDocument) -> Unit,
  onDeleteDocumentClick: (ScannedDocument) -> Unit,
) {
  val recent = state.recentDocuments

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).testTag("home_dashboard_list"),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Search field
      item(key = "home_search") {
        OutlinedTextField(
          value = state.searchQuery,
          onValueChange = onSearchChange,
          placeholder = {
            Text(
              text = stringResource(R.string.search_placeholder),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          },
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
          shape = RoundedCornerShape(20.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedContainerColor = MaterialTheme.colorScheme.surface,
              unfocusedContainerColor = MaterialTheme.colorScheme.surface,
              unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
              focusedBorderColor = MaterialTheme.colorScheme.primary,
            ),
          modifier = Modifier.fillMaxWidth().testTag("home_search_input"),
        )
      }

      // Quick-action grid: individual rounded 20.dp cards, icon inside rounded 12.dp tinted square, label below
      item(key = "home_tools_grid") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            HomeToolCard(
              icon = Icons.Rounded.DocumentScanner,
              label = stringResource(R.string.tool_scan_document),
              tint = MaterialTheme.colorScheme.primary,
              bgColor = Color(0x2819C396),
              onClick = onScanClick,
              tag = "home_tool_scan",
              modifier = Modifier.weight(1f),
            )
            HomeToolCard(
              icon = Icons.Outlined.PhotoLibrary,
              label = stringResource(R.string.tool_import_images),
              tint = Color(0xFF60A5FA),
              bgColor = Color(0x2460A5FA),
              onClick = onImportImagesClick,
              tag = "home_tool_import",
              modifier = Modifier.weight(1f),
            )
            HomeToolCard(
              icon = Icons.Outlined.QrCodeScanner,
              label = stringResource(R.string.tool_qr_scanner),
              tint = Color(0xFF34D399),
              bgColor = Color(0x2434D399),
              onClick = onQrScannerClick,
              tag = "home_tool_qr",
              modifier = Modifier.weight(1f),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            HomeToolCard(
              icon = Icons.Outlined.Tv,
              label = stringResource(R.string.tool_whiteboard),
              tint = Color(0xFF5EEAD4),
              bgColor = Color(0x245EEAD4),
              onClick = onWhiteboardClick,
              tag = "home_tool_whiteboard",
              modifier = Modifier.weight(1f),
            )
            HomeToolCard(
              icon = Icons.Outlined.MenuBook,
              label = stringResource(R.string.tool_book_mode),
              tint = Color(0xFFC084FC),
              bgColor = Color(0x24C084FC),
              onClick = onBookModeClick,
              tag = "home_tool_book_mode",
              modifier = Modifier.weight(1f),
            )
            HomeToolCard(
              icon = Icons.Outlined.Badge,
              label = stringResource(R.string.tool_id_card),
              tint = Color(0xFFA78BFA),
              bgColor = Color(0x24A78BFA),
              onClick = onIdCardClick,
              tag = "home_tool_id_card",
              modifier = Modifier.weight(1f),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            HomeToolCard(
              icon = Icons.Outlined.Draw,
              label = stringResource(R.string.tool_signature),
              tint = Color(0xFF38BDF8),
              bgColor = Color(0x2438BDF8),
              onClick = onSignatureClick,
              tag = "home_tool_signature",
              modifier = Modifier.weight(1f),
            )
            HomeToolCard(
              icon = Icons.Outlined.Schedule,
              label = stringResource(R.string.tool_date_stamp),
              tint = Color(0xFFFBBF24),
              bgColor = Color(0x24FBBF24),
              onClick = onDateStampClick,
              tag = "home_tool_date_stamp",
              modifier = Modifier.weight(1f),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            HomeToolCard(
              icon = Icons.Outlined.PictureAsPdf,
              label = stringResource(R.string.tool_pdf_tools),
              tint = Color(0xFFF87171),
              bgColor = Color(0x24F87171),
              onClick = onPdfToolsClick,
              tag = "home_tool_pdf",
              modifier = Modifier.weight(1f),
            )
            HomeToolCard(
              icon = Icons.Outlined.CreateNewFolder,
              label = stringResource(R.string.tool_new_folder),
              tint = Color(0xFF2DD4BF),
              bgColor = Color(0x242DD4BF),
              onClick = onNewFolderClick,
              tag = "home_tool_folder",
              modifier = Modifier.weight(1f),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            HomeToolCard(
              icon = Icons.Outlined.VisibilityOff,
              label = stringResource(R.string.tool_redaction),
              tint = Color(0xFF94A3B8),
              bgColor = Color(0x2494A3B8),
              onClick = onRedactionClick,
              tag = "home_tool_redaction",
              modifier = Modifier.weight(1f),
            )
            HomeToolCard(
              icon = Icons.Outlined.LibraryBooks,
              label = stringResource(R.string.tool_case_bundle),
              tint = Color(0xFF19C396),
              bgColor = Color(0x2419C396),
              onClick = onCaseBundleClick,
              tag = "home_tool_case_bundle",
              modifier = Modifier.weight(1f),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            HomeToolCard(
              icon = Icons.Outlined.ReceiptLong,
              label = stringResource(R.string.tool_receipt),
              tint = Color(0xFFFB923C),
              bgColor = Color(0x24FB923C),
              onClick = onReceiptClick,
              tag = "home_tool_receipt",
              modifier = Modifier.weight(1f),
            )
            HomeToolCard(
              icon = Icons.Outlined.Approval,
              label = stringResource(R.string.tool_stamp_library),
              tint = Color(0xFFF472B6),
              bgColor = Color(0x24F472B6),
              onClick = onStampLibraryClick,
              tag = "home_tool_stamp_library",
              modifier = Modifier.weight(1f),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            HomeToolCard(
              icon = Icons.Outlined.Compare,
              label = stringResource(R.string.tool_compare_versions),
              tint = Color(0xFF38BDF8),
              bgColor = Color(0x2438BDF8),
              onClick = onCompareVersionsClick,
              tag = "home_tool_compare",
              modifier = Modifier.weight(1f),
            )
            HomeToolCard(
              icon = Icons.Outlined.MailOutline,
              label = stringResource(R.string.tool_correspondence),
              tint = Color(0xFFFBBF24),
              bgColor = Color(0x24FBBF24),
              onClick = onCorrespondenceClick,
              tag = "home_tool_correspondence",
              modifier = Modifier.weight(1f),
            )
            HomeToolCard(
              icon = Icons.Outlined.Assignment,
              label = stringResource(R.string.tool_inspection_templates),
              tint = Color(0xFF34D399),
              bgColor = Color(0x2434D399),
              onClick = onInspectionTemplatesClick,
              tag = "home_tool_templates",
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

      // Recent header
      item(key = "home_recent_header") {
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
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
            modifier = Modifier.height(48.dp).testTag("home_view_all_button"),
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
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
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
                color = MaterialTheme.colorScheme.onSurface,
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
            onTagsClick = { onTagsDocumentClick(doc) },
            onArchiveClick = { onArchiveDocumentClick(doc) },
            onShareClick = { onShareDocumentClick(doc) },
            onLockToggleClick = { onLockToggleDocumentClick(doc) },
            onDeleteClick = { onDeleteDocumentClick(doc) },
          )
        }
      }
    }
  }
}

@Composable
private fun HomeToolCard(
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
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    modifier = modifier.height(104.dp).testTag(tag),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Box(
        modifier = Modifier.size(44.dp).background(bgColor, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = label,
          tint = tint,
          modifier = Modifier.size(23.dp),
        )
      }
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
