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
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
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
  onScanClick: () -> Unit,
  onImportImagesClick: () -> Unit,
  onIdCardClick: () -> Unit,
  onSignatureClick: () -> Unit,
  onPdfToolsClick: () -> Unit,
  onNewFolderClick: () -> Unit,
) {
  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).testTag("tools_tab_list"),
      contentPadding = PaddingValues(16.dp),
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
          bgColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
          onClick = onScanClick,
          tag = "tools_scan_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.PhotoLibrary,
          title = stringResource(R.string.tool_import_images),
          description = stringResource(R.string.tool_import_images_desc),
          tint = MaterialTheme.colorScheme.secondary,
          bgColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
          onClick = onImportImagesClick,
          tag = "tools_import_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.Badge,
          title = stringResource(R.string.tool_id_card),
          description = stringResource(R.string.tool_id_card_desc),
          tint = Color(0xFF6D28D9),
          bgColor = Color(0xFFEDE9FE),
          onClick = onIdCardClick,
          tag = "tools_id_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.Draw,
          title = stringResource(R.string.tool_signature),
          description = stringResource(R.string.tool_signature_desc),
          tint = Color(0xFF1D4ED8),
          bgColor = Color(0xFFDBEAFE),
          onClick = onSignatureClick,
          tag = "tools_signature_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.PictureAsPdf,
          title = stringResource(R.string.tool_pdf_tools),
          description = stringResource(R.string.tool_pdf_tools_desc),
          tint = Color(0xFFB91C1C),
          bgColor = Color(0xFFFEE2E2),
          onClick = onPdfToolsClick,
          tag = "tools_pdf_card",
        )
      }
      item {
        ToolRowCard(
          icon = Icons.Outlined.CreateNewFolder,
          title = stringResource(R.string.tool_new_folder),
          description = stringResource(R.string.tool_new_folder_desc),
          tint = Color(0xFF0F766E),
          bgColor = Color(0xFFCCFBF1),
          onClick = onNewFolderClick,
          tag = "tools_folder_card",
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
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
    tonalElevation = 1.dp,
    modifier = Modifier.fillMaxWidth().testTag(tag),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(
        modifier = Modifier.size(52.dp).background(bgColor, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = tint,
          modifier = Modifier.size(26.dp),
        )
      }
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
