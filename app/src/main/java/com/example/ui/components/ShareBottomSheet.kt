package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ScannedDocument
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareExportSheet(
  document: ScannedDocument,
  pageFileProvider: (docId: String, fileName: String) -> File,
  onDismiss: () -> Unit,
  onShareAsPdf: () -> Unit,
  onOpenOverlaySheet: () -> Unit,
  onPrintClick: () -> Unit,
  onShareAsImages: () -> Unit,
  onExportSeparatePdfs: () -> Unit,
  onSaveToDownloads: () -> Unit,
  onExportLongImage: () -> Unit,
  onExportToWord: () -> Unit,
  onExportToExcel: () -> Unit,
  onCompressToSize: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(bottom = 16.dp)
          .testTag("share_export_sheet"),
    ) {
      // Header
      Column(modifier = Modifier.padding(horizontal = 20.dp)) {
        Text(
          text = document.name,
          style = MaterialTheme.typography.titleLarge,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = pluralStringResource(R.plurals.pages_count, document.pageCount, document.pageCount),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Preview thumbnails at the top
      LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth().testTag("share_preview_thumbnails"),
      ) {
        itemsIndexed(
          items = document.pages,
          key = { _, p -> p.id },
        ) { index, page ->
          Surface(
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
            modifier = Modifier.width(64.dp).aspectRatio(0.75f),
          ) {
            Box(modifier = Modifier.fillMaxSize()) {
              AsyncPageThumbnail(
                file = pageFileProvider(document.id, page.fileName),
                rotationDegrees = page.rotationDegrees,
                filter = page.effectiveFilter(document.filter),
                contentDescription = stringResource(R.string.page_thumbnail_desc, index + 1),
                maxDimension = 280,
                contentScale = ContentScale.Crop,
                noteAnnotation = page.noteAnnotation,
                modifier = Modifier.fillMaxSize(),
              )
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                modifier = Modifier.align(Alignment.BottomStart).padding(4.dp).size(18.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = (index + 1).toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                  )
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      // Quick system share row for PDF and JPG
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        QuickShareTile(
          icon = Icons.Outlined.PictureAsPdf,
          label = stringResource(R.string.share_quick_pdf),
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.primary,
          onClick = onShareAsPdf,
          modifier = Modifier.weight(1f).testTag("share_quick_pdf_button"),
        )
        QuickShareTile(
          icon = Icons.Outlined.Image,
          label = stringResource(R.string.share_quick_jpg),
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
          contentColor = MaterialTheme.colorScheme.secondary,
          onClick = onShareAsImages,
          modifier = Modifier.weight(1f).testTag("share_quick_jpg_button"),
        )
      }

      Spacer(modifier = Modifier.height(14.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

      // Action list
      ShareOptionRow(
        icon = Icons.Outlined.PictureAsPdf,
        title = stringResource(R.string.share_as_pdf),
        onClick = onShareAsPdf,
        tag = "share_option_pdf",
      )
      ShareOptionRow(
        icon = Icons.Outlined.FormatListNumbered,
        title = stringResource(R.string.overlay_action_title),
        onClick = onOpenOverlaySheet,
        tag = "share_option_overlay",
      )
      ShareOptionRow(
        icon = Icons.Outlined.Print,
        title = stringResource(R.string.print_action),
        onClick = onPrintClick,
        tag = "share_option_print",
      )
      ShareOptionRow(
        icon = Icons.Outlined.Image,
        title = stringResource(R.string.share_as_images),
        onClick = onShareAsImages,
        tag = "share_option_images",
      )
      ShareOptionRow(
        icon = Icons.Outlined.Description,
        title = stringResource(R.string.export_separate_pdfs),
        onClick = onExportSeparatePdfs,
        tag = "share_option_separate_pdfs",
      )
      ShareOptionRow(
        icon = Icons.Outlined.Download,
        title = stringResource(R.string.save_to_downloads),
        onClick = onSaveToDownloads,
        tag = "share_option_downloads",
      )
      ShareOptionRow(
        icon = Icons.Outlined.ViewAgenda,
        title = stringResource(R.string.long_image_action),
        onClick = onExportLongImage,
        tag = "share_option_long_image",
      )
      ShareOptionRow(
        icon = Icons.Outlined.Description,
        title = stringResource(R.string.export_to_word),
        onClick = onExportToWord,
        tag = "share_option_word",
      )
      ShareOptionRow(
        icon = Icons.Outlined.Compress,
        title = stringResource(R.string.compress_size_action),
        onClick = onCompressToSize,
        tag = "share_option_compress_size",
      )
      ShareOptionRow(
        icon = Icons.Outlined.TableChart,
        title = stringResource(R.string.export_to_excel),
        onClick = onExportToExcel,
        tag = "share_option_excel",
      )
    }
  }
}

@Composable
private fun QuickShareTile(
  icon: ImageVector,
  label: String,
  containerColor: Color,
  contentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    color = containerColor.copy(alpha = 0.65f),
    modifier = modifier.height(60.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = contentColor,
        modifier = Modifier.size(22.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = contentColor,
      )
      Spacer(modifier = Modifier.width(6.dp))
      Icon(
        imageVector = Icons.Rounded.Share,
        contentDescription = null,
        tint = contentColor.copy(alpha = 0.75f),
        modifier = Modifier.size(16.dp),
      )
    }
  }
}

@Composable
private fun ShareOptionRow(
  icon: ImageVector,
  title: String,
  onClick: () -> Unit,
  tag: String,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .height(56.dp)
        .clickable(onClick = onClick)
        .padding(horizontal = 20.dp)
        .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Box(
      modifier = Modifier.size(38.dp).clip(CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(22.dp),
      )
    }
    Text(
      text = title,
      style = MaterialTheme.typography.bodyLarge,
      fontWeight = FontWeight.Medium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f),
    )
  }
}
