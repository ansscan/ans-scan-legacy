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
import androidx.compose.material.icons.outlined.CallSplit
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FolderSpecial
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FolderPathHelper
import com.example.model.LastWorkAction
import com.example.model.LastWorkRecord
import com.example.model.ScannedDocument
import com.example.ui.ScannerAppState
import com.example.util.ArabicUtils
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
  onDuplicatesClick: () -> Unit,
  onMergeSplitClick: () -> Unit,
  onHelpClick: () -> Unit,
  onQuickScanContinueClick: () -> Unit,
  onOpenDocumentByIdClick: (String) -> Unit,
  onChangeDefaultFolderClick: () -> Unit,
  onOpenAppSettingsClick: () -> Unit,
  onDismissCameraDeniedBanner: () -> Unit,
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
      // Camera permission denied banner (when open-on-camera failed due to denied permission)
      state.cameraDeniedReason?.let { reason ->
        item(key = "home_camera_denied_banner") {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF3A2807),
            border = BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth().testTag("home_camera_denied_banner"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.WarningAmber,
                  contentDescription = null,
                  tint = Color(0xFFFBBF24),
                  modifier = Modifier.size(22.dp),
                )
                Text(
                  text = reason,
                  style = MaterialTheme.typography.bodyMedium,
                  color = Color(0xFFFEF3C7),
                  modifier = Modifier.weight(1f),
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
              ) {
                TextButton(
                  onClick = onDismissCameraDeniedBanner,
                  modifier = Modifier.height(48.dp).testTag("home_camera_denied_dismiss_button"),
                ) {
                  Text(stringResource(R.string.close), color = Color(0xFFFDE68A))
                }
                Button(
                  onClick = onOpenAppSettingsClick,
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = Color(0xFFFBBF24),
                      contentColor = Color(0xFF1F1600),
                    ),
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.height(48.dp).testTag("home_camera_denied_settings_button"),
                ) {
                  Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text(stringResource(R.string.open_camera_open_settings_button))
                }
              }
            }
          }
        }
      }

      // Quick one-handed «صوّر وكمّل» bar when Inspection Mode is on
      if (state.inspectionMode) {
        item(key = "home_inspection_quick_scan") {
          Button(
            onClick = onQuickScanContinueClick,
            shape = RoundedCornerShape(18.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
            modifier =
              Modifier.fillMaxWidth()
                .height(60.dp)
                .testTag("home_inspection_quick_scan_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.CameraAlt,
              contentDescription = null,
              modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = stringResource(R.string.inspection_quick_scan_continue),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }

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

      // Current Default Folder pill (tap anywhere to change)
      item(key = "home_default_folder") {
        val folderDisplay =
          state.defaultFolder?.let { FolderPathHelper.displayBreadcrumb(it) }
            ?: stringResource(R.string.default_folder_root_label)
        Surface(
          onClick = onChangeDefaultFolderClick,
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("home_default_folder_card"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.FolderSpecial,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = stringResource(R.string.default_folder_home_label, folderDisplay),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f).testTag("home_default_folder_text"),
            )
            Text(
              text = stringResource(R.string.default_folder_change_button),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.testTag("home_default_folder_change_label"),
            )
          }
        }
      }

      // Last Work («آخر شغل») + Recent Documents strip
      item(key = "home_last_work") {
        LastWorkHomeCard(
          latestWork = state.latestWorkRecord,
          recentWorkList = state.recentWorkList,
          onOpenDocumentById = onOpenDocumentByIdClick,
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

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            HomeToolCard(
              icon = Icons.Outlined.ContentCopy,
              label = stringResource(R.string.tool_duplicates_title),
              tint = Color(0xFFF87171),
              bgColor = Color(0x24F87171),
              onClick = onDuplicatesClick,
              tag = "home_tool_duplicates",
              modifier = Modifier.weight(1f),
            )
            HomeToolCard(
              icon = Icons.Outlined.CallSplit,
              label = stringResource(R.string.tool_merge_split),
              tint = Color(0xFF60A5FA),
              bgColor = Color(0x2460A5FA),
              onClick = onMergeSplitClick,
              tag = "home_tool_merge_split",
              inspectionMode = state.inspectionMode,
              modifier = Modifier.weight(1f),
            )
            HomeToolCard(
              icon = Icons.Outlined.HelpOutline,
              label = stringResource(R.string.help_home_entry_label),
              tint = Color(0xFF2DD4BF),
              bgColor = Color(0x242DD4BF),
              onClick = onHelpClick,
              tag = "home_tool_help",
              inspectionMode = state.inspectionMode,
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
  inspectionMode: Boolean = false,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    modifier = modifier.height(if (inspectionMode) 118.dp else 104.dp).testTag(tag),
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

@Composable
private fun LastWorkHomeCard(
  latestWork: LastWorkRecord?,
  recentWorkList: List<LastWorkRecord>,
  onOpenDocumentById: (String) -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border =
      BorderStroke(
        1.dp,
        if (latestWork != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
        else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
      ),
    modifier = Modifier.fillMaxWidth().testTag("home_last_work_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Box(
          modifier =
            Modifier.size(30.dp)
              .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f), CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.History,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
        }
        Text(
          text = stringResource(R.string.last_work_title),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      if (latestWork == null) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("home_last_work_empty"),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = stringResource(R.string.last_work_empty_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = stringResource(R.string.last_work_empty_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = latestWork.docName,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("last_work_doc_name"),
            )
            val actionLabel = stringResource(latestWork.action.labelRes)
            val timeLabel = ArabicUtils.formatRelativeTime(latestWork.timestampEpochMs)
            Text(
              text = "$actionLabel • $timeLabel",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("last_work_meta"),
            )
          }

          Button(
            onClick = { onOpenDocumentById(latestWork.docId) },
            shape = RoundedCornerShape(14.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
            modifier = Modifier.height(48.dp).testTag("last_work_continue_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.PlayArrow,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = stringResource(R.string.last_work_continue_button),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
          }
        }

        val otherRecent = recentWorkList.drop(1).take(5)
        if (otherRecent.isNotEmpty()) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).testTag("home_recent_work_section"),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = stringResource(R.string.last_work_recent_docs_section),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              otherRecent.forEach { rec ->
                Surface(
                  onClick = { onOpenDocumentById(rec.docId) },
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                  modifier = Modifier.height(48.dp).testTag("last_work_recent_item_${rec.docId}"),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Text(
                      text = rec.docName,
                      style = MaterialTheme.typography.labelLarge,
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.widthIn(max = 160.dp),
                    )
                    Text(
                      text = "• ${stringResource(rec.action.labelRes)}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                      maxLines = 1,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
