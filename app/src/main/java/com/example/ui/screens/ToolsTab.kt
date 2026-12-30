package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Approval
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R

@Composable
fun ToolsTab(
  hasGeminiApiKey: Boolean,
  onScanClick: () -> Unit,
  onImportImagesClick: () -> Unit,
  onImportPdfPagesClick: () -> Unit,
  onFullTextSearchClick: () -> Unit,
  onQrScannerClick: () -> Unit,
  onWhiteboardClick: () -> Unit,
  onBookModeClick: () -> Unit,
  onIdCardClick: () -> Unit,
  onFlattenIlluminationClick: () -> Unit,
  onRestoreEnhanceClick: () -> Unit,
  onTranslateClick: () -> Unit,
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
  onTagsClick: () -> Unit,
  onFolderTemplatesClick: () -> Unit,
  onDuplicatesClick: () -> Unit,
  onMergeSplitClick: () -> Unit,
  onPageNoteClick: () -> Unit,
  onArchiveClick: () -> Unit,
  onDewarpClick: () -> Unit = {},
  onTableDetectClick: () -> Unit = {},
) {
  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).testTag("tools_tab_list"),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Text(
          text = stringResource(R.string.tools_section_title),
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onBackground,
          modifier = Modifier.padding(bottom = 4.dp),
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Rounded.DocumentScanner,
          title = stringResource(R.string.tool_scan_document),
          description = stringResource(R.string.tool_scan_document_desc),
          tint = MaterialTheme.colorScheme.primary,
          bgColor = Color(0x2819C396),
          onClick = onScanClick,
          tag = "tools_scan_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.PhotoLibrary,
          title = stringResource(R.string.tool_import_images),
          description = stringResource(R.string.tool_import_images_desc),
          tint = Color(0xFF60A5FA),
          bgColor = Color(0x2460A5FA),
          onClick = onImportImagesClick,
          tag = "tools_import_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.UploadFile,
          title = stringResource(R.string.tool_import_pdf_pages),
          description = stringResource(R.string.tool_import_pdf_pages_desc),
          tint = Color(0xFF38BDF8),
          bgColor = Color(0x2438BDF8),
          onClick = onImportPdfPagesClick,
          tag = "tools_import_pdf_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.FindInPage,
          title = stringResource(R.string.tool_full_text_search),
          description = stringResource(R.string.tool_full_text_search_desc),
          tint = Color(0xFF19C396),
          bgColor = Color(0x2419C396),
          onClick = onFullTextSearchClick,
          tag = "tools_full_text_search_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.QrCodeScanner,
          title = stringResource(R.string.tool_qr_scanner),
          description = stringResource(R.string.tool_qr_scanner_desc),
          tint = Color(0xFF34D399),
          bgColor = Color(0x2434D399),
          onClick = onQrScannerClick,
          tag = "tools_qr_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.Tv,
          title = stringResource(R.string.tool_whiteboard),
          description = stringResource(R.string.tool_whiteboard_desc),
          tint = Color(0xFF5EEAD4),
          bgColor = Color(0x245EEAD4),
          onClick = onWhiteboardClick,
          tag = "tools_whiteboard_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.MenuBook,
          title = stringResource(R.string.tool_book_mode),
          description = stringResource(R.string.tool_book_mode_desc),
          tint = Color(0xFFC084FC),
          bgColor = Color(0x24C084FC),
          onClick = onBookModeClick,
          tag = "tools_book_mode_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.Badge,
          title = stringResource(R.string.tool_id_card),
          description = stringResource(R.string.tool_id_card_desc),
          tint = Color(0xFFA78BFA),
          bgColor = Color(0x24A78BFA),
          onClick = onIdCardClick,
          tag = "tools_id_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.WbSunny,
          title = stringResource(R.string.tool_flatten_illumination),
          description = stringResource(R.string.tool_flatten_illumination_desc),
          tint = Color(0xFFFDE047),
          bgColor = Color(0x24FDE047),
          onClick = onFlattenIlluminationClick,
          tag = "tools_flatten_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.AutoFixHigh,
          title = stringResource(R.string.tool_restore_enhance),
          description = stringResource(R.string.tool_restore_enhance_desc),
          tint = Color(0xFF22D3EE),
          bgColor = Color(0x2422D3EE),
          onClick = onRestoreEnhanceClick,
          tag = "tools_restore_enhance_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.Straighten,
          title = stringResource(R.string.tool_dewarp_title),
          description = stringResource(R.string.tool_dewarp_desc),
          tint = Color(0xFF38BDF8),
          bgColor = Color(0x2438BDF8),
          onClick = onDewarpClick,
          tag = "tools_dewarp_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.TableChart,
          title = stringResource(R.string.tool_table_detect_title),
          description = stringResource(R.string.tool_table_detect_desc),
          tint = Color(0xFF34D399),
          bgColor = Color(0x2434D399),
          onClick = onTableDetectClick,
          tag = "tools_table_detect_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.Translate,
          title = stringResource(R.string.tool_translate),
          description = stringResource(R.string.tool_translate_desc),
          tint = Color(0xFFFB923C),
          bgColor = Color(0x24FB923C),
          onClick = onTranslateClick,
          tag = "tools_translate_card",
          badgeText =
            if (!hasGeminiApiKey) stringResource(R.string.translate_needs_key_badge) else null,
          badgeTag = "tools_translate_needs_key_badge",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.Draw,
          title = stringResource(R.string.tool_signature),
          description = stringResource(R.string.tool_signature_desc),
          tint = Color(0xFF38BDF8),
          bgColor = Color(0x2438BDF8),
          onClick = onSignatureClick,
          tag = "tools_signature_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.Schedule,
          title = stringResource(R.string.tool_date_stamp),
          description = stringResource(R.string.tool_date_stamp_desc),
          tint = Color(0xFFFBBF24),
          bgColor = Color(0x24FBBF24),
          onClick = onDateStampClick,
          tag = "tools_date_stamp_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.PictureAsPdf,
          title = stringResource(R.string.tool_pdf_tools),
          description = stringResource(R.string.tool_pdf_tools_desc),
          tint = Color(0xFFF87171),
          bgColor = Color(0x24F87171),
          onClick = onPdfToolsClick,
          tag = "tools_pdf_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.CreateNewFolder,
          title = stringResource(R.string.tool_new_folder),
          description = stringResource(R.string.tool_new_folder_desc),
          tint = Color(0xFF2DD4BF),
          bgColor = Color(0x242DD4BF),
          onClick = onNewFolderClick,
          tag = "tools_folder_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.VisibilityOff,
          title = stringResource(R.string.tool_redaction),
          description = stringResource(R.string.tool_redaction_desc),
          tint = Color(0xFF94A3B8),
          bgColor = Color(0x2494A3B8),
          onClick = onRedactionClick,
          tag = "tools_redaction_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.LibraryBooks,
          title = stringResource(R.string.tool_case_bundle),
          description = stringResource(R.string.tool_case_bundle_desc),
          tint = Color(0xFF19C396),
          bgColor = Color(0x2419C396),
          onClick = onCaseBundleClick,
          tag = "tools_case_bundle_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.ReceiptLong,
          title = stringResource(R.string.tool_receipt),
          description = stringResource(R.string.tool_receipt_desc),
          tint = Color(0xFFFB923C),
          bgColor = Color(0x24FB923C),
          onClick = onReceiptClick,
          tag = "tools_receipt_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.Approval,
          title = stringResource(R.string.tool_stamp_library),
          description = stringResource(R.string.tool_stamp_library_desc),
          tint = Color(0xFFF472B6),
          bgColor = Color(0x24F472B6),
          onClick = onStampLibraryClick,
          tag = "tools_stamp_library_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.Compare,
          title = stringResource(R.string.tool_compare_versions),
          description = stringResource(R.string.tool_compare_versions_desc),
          tint = Color(0xFF38BDF8),
          bgColor = Color(0x2438BDF8),
          onClick = onCompareVersionsClick,
          tag = "tools_compare_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.MailOutline,
          title = stringResource(R.string.tool_correspondence),
          description = stringResource(R.string.tool_correspondence_desc),
          tint = Color(0xFFFBBF24),
          bgColor = Color(0x24FBBF24),
          onClick = onCorrespondenceClick,
          tag = "tools_correspondence_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.Assignment,
          title = stringResource(R.string.tool_inspection_templates),
          description = stringResource(R.string.tool_inspection_templates_desc),
          tint = Color(0xFF34D399),
          bgColor = Color(0x2434D399),
          onClick = onInspectionTemplatesClick,
          tag = "tools_templates_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.LocalOffer,
          title = stringResource(R.string.tags_manage_title),
          description = stringResource(R.string.tags_manage_desc),
          tint = Color(0xFF19C396),
          bgColor = Color(0x2419C396),
          onClick = onTagsClick,
          tag = "tools_tags_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.FolderCopy,
          title = stringResource(R.string.folder_templates_title),
          description = stringResource(R.string.folder_templates_desc),
          tint = Color(0xFF2DD4BF),
          bgColor = Color(0x242DD4BF),
          onClick = onFolderTemplatesClick,
          tag = "tools_folder_templates_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.CallSplit,
          title = stringResource(R.string.tool_merge_split),
          description = stringResource(R.string.tool_merge_split_desc),
          tint = Color(0xFF60A5FA),
          bgColor = Color(0x2460A5FA),
          onClick = onMergeSplitClick,
          tag = "tools_merge_split_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.StickyNote2,
          title = stringResource(R.string.page_note_action),
          description = stringResource(R.string.page_note_hint),
          tint = Color(0xFFFDE047),
          bgColor = Color(0x24FDE047),
          onClick = onPageNoteClick,
          tag = "tools_page_note_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.ContentCopy,
          title = stringResource(R.string.tool_duplicates_title),
          description = stringResource(R.string.tool_duplicates_desc),
          tint = Color(0xFFF87171),
          bgColor = Color(0x24F87171),
          onClick = onDuplicatesClick,
          tag = "tools_duplicates_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.Archive,
          title = stringResource(R.string.archive_title),
          description = stringResource(R.string.archive_entry_subtitle),
          tint = Color(0xFF94A3B8),
          bgColor = Color(0x2494A3B8),
          onClick = onArchiveClick,
          tag = "tools_archive_card",
        )
      }
    }
  }
}

@Composable
private fun ToolRowCard(
  icon: ImageVector,
  title: String,
  description: String,
  tint: Color,
  bgColor: Color,
  onClick: () -> Unit,
  tag: String,
  badgeText: String? = null,
  badgeTag: String? = null,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    modifier = Modifier.fillMaxWidth().testTag(tag),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(
        modifier = Modifier.size(50.dp).background(bgColor, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = tint,
          modifier = Modifier.size(25.dp),
        )
      }
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (!badgeText.isNullOrBlank()) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = Color(0x28FBBF24),
              border = BorderStroke(0.5.dp, Color(0x66FBBF24)),
              modifier = if (badgeTag != null) Modifier.testTag(badgeTag) else Modifier,
            ) {
              Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFFBBF24),
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
              )
            }
          }
        }
        Text(
          text = description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
